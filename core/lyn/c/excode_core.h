/*
 * Transport shim for the Excode core engine.
 *
 * Lyn reaches the kernel through `extern "C"`, but a unix socket needs a
 * sockaddr structure and the terminal needs winsize/termios records that the
 * language does not model. Those syscall shapes live here; every decision
 * (which path is allowed, what a frame means) stays in the Lyn modules.
 */
#ifndef EXCODE_CORE_SHIM
#define EXCODE_CORE_SHIM

#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <limits.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <poll.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <sys/types.h>
#include <sys/un.h>
#include <termios.h>
#include <time.h>
#include <unistd.h>

#define XC_LINE_CAP (256 * 1024)

static char xc_line[XC_LINE_CAP];

int xc_self_uid(void) { return (int)getuid(); }

int xc_self_pid(void) { return (int)getpid(); }

long xc_now_ms(void) {
  struct timespec ts;
  clock_gettime(CLOCK_MONOTONIC, &ts);
  return (long)ts.tv_sec * 1000L + ts.tv_nsec / 1000000L;
}

/* Creates the run directory with owner-only access. */
int xc_run_dir_ready(const char *dir) {
  if (!dir || !*dir) return -1;
  if (mkdir(dir, 0700) != 0 && errno != EEXIST) return -1;
  chmod(dir, 0700);
  struct stat st;
  if (lstat(dir, &st) != 0 || !S_ISDIR(st.st_mode)) return -1;
  return 0;
}

/* Writes a file that only this uid can read: O_CREAT|O_TRUNC, mode 0600. */
int xc_write_private(const char *path, const char *text) {
  if (!path || !text) return -1;
  int fd = open(path, O_WRONLY | O_CREAT | O_TRUNC | O_NOFOLLOW, 0600);
  if (fd < 0) return -1;
  fchmod(fd, 0600);
  size_t len = strlen(text);
  size_t done = 0;
  while (done < len) {
    ssize_t n = write(fd, text + done, len - done);
    if (n <= 0) {
      if (n < 0 && errno == EINTR) continue;
      close(fd);
      return -1;
    }
    done += (size_t)n;
  }
  if (fsync(fd) != 0) { /* best effort: a tmpfs keeps the file in memory */ }
  close(fd);
  return 0;
}

int xc_unlink_quiet(const char *path) {
  if (!path) return -1;
  if (unlink(path) != 0 && errno != ENOENT) return -1;
  return 0;
}

/* Binds the private channel. A stale socket from a previous run is removed
 * first, but only when the entry is not a symlink. */
int xc_listen_unix(const char *path, int backlog) {
  if (!path) return -1;
  struct sockaddr_un addr;
  memset(&addr, 0, sizeof(addr));
  addr.sun_family = AF_UNIX;
  if (strlen(path) >= sizeof(addr.sun_path)) return -1;
  strncpy(addr.sun_path, path, sizeof(addr.sun_path) - 1);

  struct stat st;
  if (lstat(path, &st) == 0) {
    if (!S_ISSOCK(st.st_mode)) return -1;
    unlink(path);
  }

  int fd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
  if (fd < 0) return -1;
  if (bind(fd, (struct sockaddr *)&addr, sizeof(addr)) != 0) {
    close(fd);
    return -1;
  }
  chmod(path, 0600);
  if (listen(fd, backlog) != 0) {
    close(fd);
    return -1;
  }
  return fd;
}

/* Accepts one peer and refuses it unless the kernel reports the same uid. */
int xc_accept_same_uid(int fd, int expect_uid) {
  struct sockaddr_un peer;
  socklen_t len = sizeof(peer);
  int conn = accept4(fd, (struct sockaddr *)&peer, &len, SOCK_CLOEXEC);
  if (conn < 0) return -1;
  struct ucred cred;
  socklen_t cred_len = sizeof(cred);
  if (getsockopt(conn, SOL_SOCKET, SO_PEERCRED, &cred, &cred_len) != 0 ||
      cred.uid != (uid_t)expect_uid) {
    close(conn);
    return -1;
  }
  struct timeval tv;
  tv.tv_sec = 120;
  tv.tv_usec = 0;
  setsockopt(conn, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
  return conn;
}

/* Reads one newline-terminated frame into a static buffer. Returns the byte
 * count, -1 on EOF/error, -2 when the frame exceeds the cap. */
int xc_read_line(int fd, int cap) {
  if (cap <= 0 || cap > XC_LINE_CAP) cap = XC_LINE_CAP;
  size_t used = 0;
  while (used < (size_t)cap) {
    char c;
    ssize_t n = read(fd, &c, 1);
    if (n == 0) return -1;
    if (n < 0) {
      if (errno == EINTR) continue;
      return -1;
    }
    if (c == '\n') {
      xc_line[used] = '\0';
      return (int)used;
    }
    if (c == '\r') continue;
    xc_line[used++] = c;
  }
  return -2;
}

const char *xc_line_buffer(void) { return xc_line; }

int xc_write_all(int fd, const char *buf, int len) {
  if (fd < 0 || !buf || len < 0) return -1;
  int done = 0;
  while (done < len) {
    ssize_t n = write(fd, buf + done, (size_t)(len - done));
    if (n <= 0) {
      if (n < 0 && errno == EINTR) continue;
      return -1;
    }
    done += (int)n;
  }
  return done;
}

void xc_close_fd(int fd) {
  if (fd >= 0) close(fd);
}

int xc_set_nonblock(int fd) {
  int flags = fcntl(fd, F_GETFL, 0);
  if (flags < 0) return -1;
  return fcntl(fd, F_SETFL, flags | O_NONBLOCK);
}

/* ---- process ----------------------------------------------------------- */

/* ---- terminal ---------------------------------------------------------- */

#define XC_IO_CAP 65536

static char xc_io[XC_IO_CAP];

int xc_pty_open(void) {
  int master = posix_openpt(O_RDWR | O_NOCTTY | O_CLOEXEC);
  if (master < 0) return -1;
  if (grantpt(master) != 0 || unlockpt(master) != 0) {
    close(master);
    return -1;
  }
  return master;
}

static int xc_env_keep(const char *entry) {
  static const char *keep[] = {"PATH", "HOME", "TMPDIR", "LANG", "TZ",
                               "LD_LIBRARY_PATH", "EXCODE_RUN_DIR",
                               "EXCODE_WORKSPACE", NULL};
  const char *eq = strchr(entry, '=');
  if (!eq) return 0;
  size_t name_len = (size_t)(eq - entry);
  for (int i = 0; keep[i]; i++) {
    if (strlen(keep[i]) == name_len && strncmp(keep[i], entry, name_len) == 0)
      return 1;
  }
  return 0;
}

extern char **environ;

/* Forks a shell on the slave side of `master`. The child gets a new session,
 * the terminal as its controlling tty, the given window size, the workspace as
 * its working directory, and only allowlisted environment entries. */
int xc_pty_spawn(int master, const char *shell, const char *cwd, int rows,
                 int cols) {
  char slave[128];
  if (ptsname_r(master, slave, sizeof(slave)) != 0) return -1;

  pid_t pid = fork();
  if (pid < 0) return -1;
  if (pid == 0) {
    setsid();
    int fd = open(slave, O_RDWR);
    if (fd < 0) _exit(127);
    ioctl(fd, TIOCSCTTY, 0);
    dup2(fd, 0);
    dup2(fd, 1);
    dup2(fd, 2);
    if (fd > 2) close(fd);

    struct winsize ws;
    ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
    ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
    ws.ws_xpixel = 0;
    ws.ws_ypixel = 0;
    ioctl(0, TIOCSWINSZ, &ws);

    if (cwd && *cwd && chdir(cwd) != 0) _exit(126);

    char *env[32];
    int used = 0;
    for (char **entry = environ; entry && *entry && used < 31; entry++) {
      if (xc_env_keep(*entry)) env[used++] = *entry;
    }
    env[used] = NULL;

    char *argv[3];
    argv[0] = (char *)shell;
    argv[1] = "-i";
    argv[2] = NULL;
    execve(shell, argv, env);
    _exit(127);
  }
  return (int)pid;
}

int xc_pty_resize(int master, int rows, int cols) {
  struct winsize ws;
  ws.ws_row = (unsigned short)(rows > 0 ? rows : 24);
  ws.ws_col = (unsigned short)(cols > 0 ? cols : 80);
  ws.ws_xpixel = 0;
  ws.ws_ypixel = 0;
  return ioctl(master, TIOCSWINSZ, &ws);
}

/* Non-blocking read of whatever the terminal has produced. Returns the byte
 * count, 0 at end of file, -1 when the call would block or fails. */
int xc_read_ready(int fd) {
  if (fd < 0) return -1;
  ssize_t n = read(fd, xc_io, sizeof(xc_io) - 1);
  if (n <= 0) return (int)n;
  xc_io[n] = '\0';
  return (int)n;
}

const char *xc_read_text(void) { return xc_io; }

/* One byte as C text, so the engine can build control sequences without
 * relying on string escapes the language does not define. */
static char xc_one[2];

const char *xc_one_byte(int value) {
  xc_one[0] = (char)(value & 0xFF);
  xc_one[1] = '\0';
  return xc_one;
}

int xc_byte_at(const char *text, int index) {
  if (!text || index < 0) return -1;
  return (int)(unsigned char)text[index];
}

int xc_write_text(int fd, const char *text, int len) {
  if (fd < 0 || !text) return -1;
  int done = 0;
  while (done < len) {
    ssize_t n = write(fd, text + done, (size_t)(len - done));
    if (n <= 0) {
      if (n < 0 && errno == EINTR) continue;
      return -1;
    }
    done += (int)n;
  }
  return done;
}

/* Exit code once the child has left, -1 while it is still running. */
int xc_wait_exit(int pid, int block) {
  if (pid <= 0) return -1;
  int status = 0;
  pid_t r = waitpid((pid_t)pid, &status, block ? 0 : WNOHANG);
  if (r != (pid_t)pid) return -1;
  if (WIFEXITED(status)) return WEXITSTATUS(status);
  if (WIFSIGNALED(status)) return 128 + WTERMSIG(status);
  return 0;
}

void xc_kill_group(int pid) {
  if (pid > 0) {
    kill(-(pid_t)pid, SIGHUP);
    kill((pid_t)pid, SIGKILL);
  }
}

/* Readiness of up to three descriptors as a bitmask: 1, 2 and 4. */
int xc_poll3(int a, int b, int c, int timeout_ms) {
  struct pollfd fds[3];
  int n = 0;
  if (a >= 0) { fds[n].fd = a; fds[n].events = POLLIN; fds[n].revents = 0; n++; }
  if (b >= 0) { fds[n].fd = b; fds[n].events = POLLIN; fds[n].revents = 0; n++; }
  if (c >= 0) { fds[n].fd = c; fds[n].events = POLLIN; fds[n].revents = 0; n++; }
  if (n == 0) { usleep((useconds_t)timeout_ms * 1000); return 0; }
  int ready = poll(fds, (nfds_t)n, timeout_ms);
  if (ready <= 0) return ready;
  int mask = 0;
  int idx = 0;
  if (a >= 0) { if (fds[idx++].revents) mask |= 1; }
  if (b >= 0) { if (fds[idx++].revents) mask |= 2; }
  if (c >= 0) { if (fds[idx++].revents) mask |= 4; }
  return mask;
}

#endif /* EXCODE_CORE_SHIM */

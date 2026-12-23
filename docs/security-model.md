# Excode — Security Model

Excode runs a full editor, a terminal and one or more AI agents inside the
storage of a single Android application. That combination is powerful, so the
boundaries are explicit and enforced in code rather than assumed.

This document states the threats the application is designed against, the
controls that mitigate them, and where each control lives.

| Layer | Location |
| --- | --- |
| Path confinement | `core/lyn/src/sandbox.lyn`, `android/…/core/WorkspaceGuard.kt` |
| Terminal confinement | `core/lyn/src/pty.lyn` (session, window size, allowlisted environment), `android/…/core/TerminalSession.kt` |
| Channel authentication | `core/lyn/src/ipc.lyn`, `android/…/core/SocketGuard.kt` |
| Agent transport policy | `android/…/core/AgentEndpointPolicy.kt` |
| Event filtering | `android/…/core/EventPolicy.kt` |
| Credentials | `core/lyn/src/secrets.lyn`, `android/…/core/Redaction.kt`, `android/…/core/SecureStore.kt` |
| Agent configuration | `android/…/core/AgentConfigStore.kt`, `android/…/core/AgentEndpointPolicy.kt` |
| Process launch | `android/…/core/CoreService.kt` |
| Package installs | `core/lyn/src/distro.lyn`, `core/lyn/src/models.lyn` |

## 1. Destructive or uncontrolled shell execution

A terminal is meant to run arbitrary commands inside its environment. The risk
is that the surface which starts it becomes a way to run *something else*.

Controls:

- The terminal starts one of a fixed list of shells (`ash`, `mksh`, `dash`,
  `/system/bin/sh`). A caller that requests another binary is refused with
  `shell_not_allowed`.
- The working directory is resolved through the workspace sandbox; a request for
  `/` or any directory outside the project is refused.
- The child gets a fixed environment — `PATH` lists only app-owned and system
  binaries, `HOME` and `TMPDIR` point inside app storage, nothing is inherited.
  A repository cannot shadow `ls` or `git` through `PATH`.
- The child runs in its own session; closing a terminal signals the whole
  process group, so a shell that started a long command does not survive.
- Sessions are capped (8), per-write payloads are capped (64 KiB), output is
  capped per session (32 MiB) and idle sessions are reaped after 30 minutes.

## 2. File access beyond the active project

Controls:

- `sandbox.lyn` derives the root from the install location; the caller cannot
  pass a root. Requests carrying an absolute path, a `..` segment, a NUL or any
  control character are refused.
- Containment is checked on the path with its components, not on a string
  prefix, so `…/workspace-backup` is not treated as `…/workspace`.
- Symbolic links are refused outright on read, write, save and patch: a cloned
  repository cannot point the editor at `shared_prefs` and wait.
- Writes to `.git/hooks`, `.git/config`, `.git/modules` and the engine runtime
  directory are refused; those are code-execution vectors, not project files.
- Reads are capped at 8 MiB, writes at 4 MiB, atomic replacement keeps the
  previous file intact on failure, and new files are created `0600`.
- The review card runs the same check before Accept is enabled, so a blocked
  path never reaches a tap.

## 3. Local IPC hijacking

Controls:

- The socket and the capability token live in the app-private runtime directory
  and are created `0600`.
- The engine checks the peer uid through `SO_PEERCRED` and compares the token in
  a constant-time comparison; a frame that fails either check never reaches
  dispatch.
- The client verifies by `lstat` that the socket is a socket, owned by this uid,
  and that the token is not group or world readable. A symbolic link in place of
  the socket is refused.
- Every connection is rate limited (token bucket, 240 requests/second, burst 64);
  32 violations close the connection.
- The bundled model runtime is not exempt: it is started with a random API key.
  The engine accepts the port only if an anonymous probe is rejected and an
  authenticated probe succeeds, which a look-alike listener that squatted the
  loopback port cannot satisfy.

## 4. Indirect prompt injection

Repository content is data, never instruction — but a model cannot tell the
difference on its own, so the boundary is enforced outside the model.

Controls:

- Untrusted content is fenced (`<<<workspace-data … workspace-data>>>`) and the
  system prompt states that fenced content is data.
- The engine advertises no filesystem or terminal capability to an ACP agent.
  An agent cannot ask the client to read or write a path; it must use tools the
  engine mediates.
- Writes are not applied by the transport. They arrive as a diff and stay
  pending until a person taps Accept; the accept path re-validates the target.
- Patch targets are confined like every other path, and a patch larger than
  2 MiB is rejected instead of rendered.

## 5. Storage wear, memory growth and thermal throttling

Controls:

- Every agent turn runs under a budget: 15 minutes wall clock, 20 000 events,
  8 MiB of streamed content, 256 tool calls. Exceeding any limit terminates the
  child and reports `budget_exceeded`.
- No module retries automatically. A failing provider returns an error; the
  caller decides whether to try again.
- Request budgets and frame caps bound the channel; the reader never buffers
  more than one frame (1 MiB) at a time.
- Terminal output, agent text and model progress are streamed, not accumulated,
  and each has its own cap.
- Downloads resume from the existing partial file, write in 256 KiB chunks and
  are removed on a digest mismatch, so a failed install does not leave residue.
- The core log window keeps the last 8 KiB only.

## 6. Executable-mapping rules and platform security

Controls:

- The Core Engine is launched from `nativeLibraryDir`, the location the platform
  permits for executing app code; `android:extractNativeLibs="true"` is set so
  the library exists as a file on disk.
- Binaries inside the workspace are refused as agent transports and as shells:
  a cloned repository is data, not an executable, and is never run.
- The runtime environment is cleared before launch (`PATH`, `HOME`, `TMPDIR`,
  `LD_LIBRARY_PATH` are set explicitly), which also prevents loader-path
  injection from an inherited variable.
- Package installs are staged, digest-checked against the package index, and
  unpacked with a check that rejects absolute paths, `..`, links and device
  nodes before any file lands in the userspace image. The index is fetched over
  TLS from a pinned host, and that certificate is currently the only trust
  anchor for it; independent signature verification of the index is not
  implemented yet.
- Model digests are compiled into the engine rather than fetched, so a
  compromised download host cannot choose which weights are accepted.

## 7. Credential and data leakage to model providers

Controls:

- API keys are stored in a Keystore-backed AES/GCM envelope. The preference file
  holds ciphertext only, and the key is not exportable.
- Credentials are never attached to a request unless the transport policy allows
  the destination: TLS for hosted providers, plain HTTP only for loopback.
  URLs with embedded credentials, non-HTTP schemes and non-loopback plain HTTP
  are refused before the key is used.
- Redirects are not followed by default on agent requests.
- Every string that leaves the engine or reaches the interface passes through
  the redactor, which masks provider key prefixes, bearer tokens, assignments,
  JWTs and private-key blocks.
- The core log is scrubbed before it is retained, and the retained window is
  small.
- Backup and device transfer are disabled for workspaces, preferences and the
  userspace image (`data_extraction_rules.xml`).

## Known open items

These are the parts of the model that are specified and coded but not yet proven
end to end. They are listed so that a reviewer can weigh them rather than assume
the whole surface is closed.

- The engine now has a proven build path: `scripts/build-engine.sh` pins Lyn
  1.3.0, verifies the archive checksum, compiles every module, runs the engine
  tests, drives the channel smoke test on the host, and cross-compiles the
  static AArch64 binary that ships in `jniLibs`. Executing that binary on a
  device, and the PTY and agent methods that the UI will grow into, are not
  covered yet.
- Package index signature verification is not implemented. The index is fetched
  over TLS from a pinned host, and archives must additionally resolve under that
  same host, so a poisoned index cannot redirect a download, but the certificate
  remains the only anchor for the index content itself.
- On-device behaviour of `lstat` ownership checks, `SO_PEERCRED`, `chmod` and
  launching from `nativeLibraryDir` is covered by unit tests that inject
  synthetic stat values. Device verification follows the first engine build and
  requires hardware that this project has not yet exercised in CI.
- Prompt-injection fencing is implemented in `agent.lyn` (per-turn nonce, system
  rule, no filesystem or terminal capability delegated to the agent) but has not
  been exercised against a live agent.

## Agent configuration at entry time

An endpoint is validated when the user saves it, not when a key is attached:

- REST base URLs must be `https://`, or plain `http://` on a loopback host.
  URLs with embedded credentials are refused, as are control characters.
- Socket endpoints must be a path inside app storage.
- CLI binaries must be a path relative to app storage, so the form cannot name
  `/system/bin/sh`.
- The credential field is written to `SecureStore`; every other field is written
  to ordinary preferences. A refused save stores nothing.

## Reporting

## Reporting

Report a suspected vulnerability through the private reporting flow described
in [`../SECURITY.md`](../SECURITY.md). Do not open a public issue with a working
exploit.

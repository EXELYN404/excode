#!/usr/bin/env python3
"""End-to-end check of the core engine over its real channel.

Starts the host build of the engine in a throwaway run directory, then drives it
the way the app does: refused handshakes, the authenticated handshake, metadata,
workspace reads and writes, traversal attempts and unknown methods.

    scripts/engine-smoke.py build/engine/excode-core
"""
import json
import os
import shutil
import socket
import subprocess
import sys
import tempfile
import time

FRAME_TIMEOUT = 5.0


class Channel:
    def __init__(self, path):
        self.sock = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
        self.sock.settimeout(FRAME_TIMEOUT)
        self.sock.connect(path)
        self.stream = self.sock.makefile("rwb")
        self.buffered = []

    def send(self, frame):
        self.stream.write((json.dumps(frame) + "\n").encode())
        self.stream.flush()

    def recv(self):
        line = self.stream.readline()
        if not line:
            return None
        return json.loads(line)

    def call(self, ident, method, **params):
        """Sends a request and returns its reply, holding on to events that
        arrive in between: terminal output is not ordered against replies."""
        self.send({"id": ident, "method": method, "params": params})
        deadline = time.time() + FRAME_TIMEOUT
        while time.time() < deadline:
            frame = self.recv()
            if frame is None:
                return None
            if frame.get("id") == ident:
                return frame
            self.buffered.append(frame)
        return None

    def wait_for(self, wanted, timeout):
        for index, frame in enumerate(self.buffered):
            if wanted(frame):
                return self.buffered.pop(index)
        deadline = time.time() + timeout
        while time.time() < deadline:
            try:
                frame = self.recv()
            except OSError:
                return None
            if frame is None:
                return None
            if wanted(frame):
                return frame
            self.buffered.append(frame)
        return None

    def close(self):
        try:
            self.stream.close()
            self.sock.close()
        except OSError:
            pass


def start(binary, run_dir, workspace, home):
    env = {
        "PATH": "/usr/bin:/bin",
        "HOME": home,
        "EXCODE_RUN_DIR": run_dir,
        "EXCODE_WORKSPACE": workspace,
    }
    proc = subprocess.Popen(
        [binary],
        env=env,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
    )
    deadline = time.time() + 10
    while time.time() < deadline:
        if os.path.exists(os.path.join(run_dir, "core.sock")):
            return proc
        if proc.poll() is not None:
            raise SystemExit(f"engine exited during startup:\n{proc.stdout.read()}")
        time.sleep(0.05)
    proc.kill()
    raise SystemExit("engine did not publish its channel in time")


def check(name, condition, detail=""):
    if condition:
        print(f"  ok   {name}")
        return 0
    print(f"  FAIL {name} {detail}")
    return 1


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    binary = os.path.abspath(sys.argv[1])
    base = tempfile.mkdtemp(prefix="excode-smoke-")
    run_dir = os.path.join(base, "run")
    workspace = os.path.join(base, "workspace")
    os.makedirs(workspace)
    proc = start(binary, run_dir, workspace, base)
    failures = 0
    try:
        token = open(os.path.join(run_dir, "core.token")).read().strip()
        sock = os.path.join(run_dir, "core.sock")
        mode = os.stat(sock).st_mode & 0o777
        tok_mode = os.stat(os.path.join(run_dir, "core.token")).st_mode & 0o777

        failures += check("channel is owner-only", mode == 0o600, oct(mode))
        failures += check("token is owner-only", tok_mode == 0o600, oct(tok_mode))
        failures += check("token carries entropy", len(token) >= 32, str(len(token)))

        bad = Channel(sock)
        reply = bad.call(0, "hello", token="x" * 32)
        failures += check(
            "wrong token is refused",
            reply and reply.get("ok") is False and reply.get("error") == "handshake_refused",
            reply,
        )
        bad.close()

        early = Channel(sock)
        reply = early.call(1, "core.meta")
        failures += check(
            "request before handshake is refused",
            reply and reply.get("error") == "handshake_required",
            reply,
        )
        early.close()

        chan = Channel(sock)
        ack = chan.call(0, "hello", token=token)
        failures += check(
            "handshake is accepted",
            ack and ack.get("ok") is True and ack.get("engine") == "excode-core",
            ack,
        )

        meta = chan.call(1, "core.meta")
        failures += check(
            "core.meta describes the engine",
            meta and meta.get("ok") and meta.get("workspace") == workspace,
            meta,
        )
        support = chan.call(2, "support.info").get("support", {})
        failures += check(
            "support.info carries the channel",
            support.get("url", "").startswith("https://"),
            support,
        )
        policy = chan.call(3, "security.policy")
        failures += check(
            "security.policy reports confinement",
            policy and policy.get("confinement") == "workspace-relative",
            policy,
        )

        wrote = chan.call(4, "workspace.write", path="notes.txt", text="hello engine")
        failures += check("workspace.write stores bytes", wrote and wrote.get("ok"), wrote)
        read = chan.call(5, "workspace.read", path="notes.txt")
        failures += check("workspace.read returns them", read and read.get("text") == "hello engine", read)
        listed = chan.call(6, "workspace.list", path="")
        failures += check("workspace.list sees the file", listed and listed.get("count") == 1, listed)

        escape = chan.call(7, "workspace.read", path="../../etc/passwd")
        failures += check(
            "traversal is refused",
            escape and escape.get("error") == "path_escape",
            escape,
        )
        denied = chan.call(8, "workspace.write", path=".git/config", text="x")
        failures += check(
            "write to git config is refused",
            denied and denied.get("error") == "path_forbidden",
            denied,
        )
        secret = chan.call(9, "workspace.read", path="run/core.token")
        failures += check(
            "token file is unreadable through the engine",
            secret and secret.get("ok") is False,
            secret,
        )
        early = chan.call(10, "shell.write", text="x")
        failures += check(
            "terminal input before start is refused",
            early and early.get("error") == "no_session",
            early,
        )

        started = chan.call(11, "shell.start", rows=30, cols=100)
        failures += check(
            "terminal starts",
            started and started.get("ok") is True and started.get("pid", 0) > 0,
            started,
        )

        chan.call(12, "shell.write", text="echo excode-pty-ok\r")
        echoed = chan.wait_for(
            lambda f: f.get("event") == "pty.data"
            and "excode-pty-ok" in (f.get("data") or {}).get("text", ""),
            10.0,
        )
        failures += check("terminal returns shell output", echoed is not None, echoed)

        resized = chan.call(13, "shell.resize", rows=40, cols=120)
        failures += check("terminal resizes", resized and resized.get("ok") is True, resized)

        stopped = chan.call(14, "shell.stop")
        failures += check("terminal stops", stopped and stopped.get("ok") is True, stopped)
        exited = chan.wait_for(lambda f: f.get("event") == "pty.exit", 10.0)
        failures += check(
            "terminal reports its exit",
            exited is not None and isinstance((exited.get("data") or {}).get("code"), int),
            exited,
        )

        unknown = chan.call(15, "core.nope")
        failures += check(
            "unknown method is reported",
            unknown and unknown.get("error") == "unknown_method",
            unknown,
        )
        chan.close()
    finally:
        proc.kill()
        proc.wait(timeout=5)
        shutil.rmtree(base, ignore_errors=True)

    print("engine smoke: {} failure(s)".format(failures))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())

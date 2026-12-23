# Security Policy

## Supported versions

Security fixes are issued for the current release and its immediate predecessor.

## Reporting a vulnerability

Use the repository's private vulnerability reporting flow (Security → Report a
vulnerability). Include the affected version, the platform, and the shortest
sequence of steps that reproduces the issue. Do not open a public issue, and do
not include live credentials in the report.

Expect an acknowledgement within five working days. A fix is prepared on a
private branch, released as a patch version, and described in
[`RELEASE_NOTES.md`](RELEASE_NOTES.md) once it is public.

## Scope

In scope:

- the Core Engine (`core/lyn`), including the file sandbox, the PTY bridge, the
  local channel and the agent adapters,
- the Android application (`android/`), including storage, process launch and
  credential handling,
- the packaged runtime and the userspace image.

Out of scope:

- issues that require a modified system image or root access,
- vulnerabilities in third-party model providers,
- the behaviour of an agent the user installed, unless Excode's mediation of
  that agent is what fails.

The design and the controls that implement it are described in
[`docs/security-model.md`](docs/security-model.md).

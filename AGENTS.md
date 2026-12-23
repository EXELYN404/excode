# EXCODE — Repository Rules

Binding rules for every contributor, agent, and automated process working in this
repository. They apply to code, comments, configuration, commit messages, git
identities, documentation, and release artefacts.

## 1. Identity

- Code, comments, commits, and documentation carry the Exelyn Research identity
  only.
- Git author and committer for every commit:

  ```
  git config user.name  "EXELYN404"
  git config user.email "EXELYN404@users.noreply.github.com"
  ```

- No co-author trailers. No tool, vendor, or assistant names in source,
  configuration, commit messages, or contributor lists.
- Package names, application IDs, and namespaces use the `com.exelyn.*` prefix.

## 2. Architecture

EXCODE for Android is a self-contained local application. It has no remote
control surface and no cloud dependency for its core function.

| Layer | Language | Responsibility |
| --- | --- | --- |
| UI | Kotlin, native Views | Rendering, input, navigation. No embedded browser engine. |
| Core Engine | Lyn | File and workspace management, PTY bridge, syntax index, agent adapters. |
| Runtime | Exelyn Userspace | Static shell (`ash`/`mksh`/`dash`) plus coreutils. |
| Agents | Any | Local CLI, OpenAI-compatible HTTP/SSE, or user-defined socket/HTTP services. |

- The UI layer never embeds a browser engine. Editor, terminal, and diff views are
  native components.
- All logic that can live in the Core Engine lives in Lyn. Kotlin holds rendering
  state and thin platform bindings only.
- Core Engine memory is allocated explicitly and bounded per module. No unbounded
  buffers, no per-frame allocations on the input path.

## 3. Performance Language

Performance is described as architecture, never as a device compromise. In UI
copy, code comments, and documentation:

- Write about the native architecture, bounded allocation, zero-copy I/O, and
  predictable frame time.
- Do not describe the product in terms of hardware limits, low-spec hardware, or
  memory savings, and do not use the corresponding phrases.

## 4. Language Support

- `.lyn` is a first-class language: file icon, explorer registration, syntax
  highlighting, completion, and snippets are mandatory in the editor.
- Any editor change that adds a language must ship all five of those pieces.

## 5. Validation Gates

- UI work is validated only by rendering the Compose screens
  (`android/app/src/test/.../ScreenShots.kt` + `scripts/build-gallery.py`,
  documented in `docs/ui-validation.md`). `design/web-mock/` is a reference, never
  a review surface: an HTML/CSS re-implementation of an app screen drifts by
  construction and is rejected in review.
- UI work is validated before any Android build, on the gallery renders, and the
  gate is recorded as above.
- Do not start packaging, signing, or publishing without explicit written
  approval from the maintainer.
- Each gate is recorded in the pull request or commit that closes it.

## 6. Commits

- Conventional, imperative subject lines: `feat:`, `fix:`, `docs:`, `perf:`,
  `refactor:`, `build:`, `chore:`.
- One logical change per commit. No generated build output, no local artefacts.
- Never push directly to `main`; work on a branch and open a pull request.

## 7. Documentation

- Documentation is written in a calm, concise, technical register. No marketing
  superlatives, no comparisons against other products.
- README states what the software is, how to build it, and how it is structured.

## 8. Releases

- A release updates `README.md` in the same change: version, install commands,
  feature surface.
- Keep two releases active: the current one and its immediate predecessor.

## 9. Security invariants

These hold for every change. [`docs/security-model.md`](docs/security-model.md)
explains the reasoning and the code that implements each one.

- The Core Engine derives its root from the install location. No request may
  supply, widen or override the workspace scope.
- Every path that crosses the IPC boundary is resolved by `sandbox` in the engine
  and by `WorkspaceGuard` in the UI. Absolute paths, `..` segments, control
  characters and symbolic links are refused.
- Writes to `.git/hooks`, `.git/config`, `.git/modules` and the engine runtime
  directory are always refused.
- The terminal starts only a shell from the fixed list, only with a workspace
  working directory and only with the restricted environment.
- The local channel requires an owner-only socket, a matching peer uid and the
  per-run token. New methods go through `dispatch`; no side channel is added.
- An agent is never granted filesystem or terminal capability. A write reaches
  the workspace only through the review gate, after the target is re-validated.
- Every agent transport runs under a turn budget and none of them retries
  automatically.
- Credentials are stored in the Keystore envelope, attached only to endpoints
  allowed by `AgentEndpointPolicy`, and scrubbed by the redactor before they
  reach a log, a transcript or the interface.
- Agent endpoints are validated when the user saves them (`AgentConfigStore`),
  not when a key is attached: `https://` or loopback `http://` for REST, app
  storage for a socket, a relative path inside app storage for a CLI binary.
- Workspace content that reaches an agent is fenced with a per-turn nonce, so a
  file cannot close the fence early by containing the marker.
- New tests for a security control are part of the change that adds the control;
  `android/app/src/test/java/com/exelyn/excode/core` holds the current set.
- The engine runs on the host and, before a release, on the device architecture
  under `qemu-aarch64-static`; both run `scripts/engine-smoke.py`. The TLS
  alignment check (`scripts/align-tls.py <so> --check`) is part of the pipeline,
  because bionic rejects a static executable without it.
- Engine changes only pass review with `scripts/build-engine.sh host` reporting
  no problems: it verifies every module with the pinned Lyn toolchain, runs the
  engine tests, and drives the channel smoke test. CI runs it on every pull
  request.

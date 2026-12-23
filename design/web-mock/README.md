# Web mock (reference only)

A browser client from the earlier design phase: onboarding, workspace panes,
settings and the terminal, written in plain HTML/CSS/JS against `server/app.py`.

It is **not** the Android app and **not** a review surface. The Android UI is
reviewed through renders of its own composables — see `docs/ui-validation.md`.
This tree is kept because:

- `assets/fonts/*.woff2` are the design sources for the Geist faces that
  `scripts/sync-fonts.py` instances into `android/app/src/main/res/font`;
- it documents interaction intent that the Compose screens were derived from.

Nothing here is authoritative for how the app looks, and it is not updated when
the app changes. If a screen must change, change the composable.

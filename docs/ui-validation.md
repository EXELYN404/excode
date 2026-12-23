# UI validation

The Android app has one implementation: the Compose screens in
`android/app/src/main/java/com/exelyn/excode/ui/`. Those composables are the
product. Nothing else defines how the app looks.

Review happens on renders of that code, not on a drawing of it. `ScreenShots.kt`
composes the real screens and writes a PNG per surface; `scripts/build-gallery.py`
turns those images into the gallery that is served for approval. A screen that is
approved in the gallery is the screen that ships, because it is the same code and
the same renderer.

## Coverage

Every surface the app can show has a render. The list is the contract: adding a
screen means adding a test to `ScreenShots.kt` and an entry to
`scripts/build-gallery.py`, and the build fails to publish a gallery that misses
one.

| Group | Surface | Render |
| --- | --- | --- |
| First run | Entry | `welcome` |
| First run | Agent template | `connect-template` |
| First run | Provider, model and key | `connect-provider` |
| Workspace | Home | `workspace-home` |
| Workspace | Home with attachments | `home-attachments` |
| Workspace | Explorer | `workspace-explorer` |
| Workspace | Editor | `workspace-editor` |
| Workspace | Editor, completion card | `workspace-editor-completions` |
| Workspace | Exelyn Shell | `workspace-shell` |
| Workspace | Agent thread and diff | `workspace-agent` |
| Sheets | Agent switcher | `sheet-agent` |
| Sheets | Run settings | `sheet-run` |
| Sheets | Model picker | `sheet-model` |
| Sheets | Project folder | `sheet-folder` |
| Sheets | GitHub account | `sheet-github` |
| Sheets | Repository | `sheet-repo` |
| Sheets | Branch | `sheet-repo-branch` |
| Sheets | Agent configuration | `sheet-agent-config` |
| Sheets | Agent sign-in | `sheet-agent-setup` |
| Sheets | New file | `sheet-new-file` |
| Overlays | Sessions drawer | `drawer-sessions` |
| Settings | Index | `settings` |
| Settings | General | `settings-general` |
| Settings | Appearance | `settings-appearance` |
| Settings | Editor | `settings-editor` |
| Settings | Lyn snippets | `settings-snippets` |
| Settings | Exelyn Shell | `settings-shell` |
| Settings | Agent | `settings-agent` |
| Settings | Agent presets | `settings-presets` |
| Settings | Prompts | `settings-prompts` |
| Settings | Userspace | `settings-userspace` |
| Settings | Storage | `settings-storage` |
| Settings | About | `settings-about` |

## Why the gallery exists

Compiling, signing and installing an APK takes minutes. Rendering a composable to
a PNG takes a second, needs no device, and cannot disagree with the app. That is
the only reason the render step exists: feedback speed.

## Rules

1. The gallery carries no interface code. It is a generated page over PNGs.
2. A surface may not be shown for review before it exists as a composable. There
   is no "specified but not built" state to approve.
3. An HTML or CSS re-implementation of an app screen is not an acceptable review
   surface. It always drifts, because it is a second implementation, and the
   effort flows to whichever surface is faster to edit.
4. Design tokens live in `ui/theme/Tokens.kt`. Values may be copied from the
   desktop theme, but the app does not read a stylesheet at runtime.
5. Fonts are generated into `res/font` by `scripts/sync-fonts.py` from the design
   sources, and the resources are checked: a woff2 renamed to `.ttf`, or a
   variable face Android cannot load, fails the check instead of rendering with a
   silent fallback.

## Running it

```bash
cd android && gradle testDebugUnitTest --tests com.exelyn.excode.ScreenShots
cd .. && python3 scripts/build-gallery.py
python3 -m http.server 12000 --directory build/gallery
```

The manifest beside the images records the device profile, the app version and a
sha256 per render, so a review can name exactly what it approved.

## Device profile

| Property | Value |
| --- | --- |
| Resolution | 412 × 915 dp |
| Density | xhdpi (2.0), 824 × 1718 px |
| Orientation | portrait |
| Renderer | Robolectric, native graphics (Skia) |

Differences that remain between a render and a phone are properties of the
device, not of the design: status bar insets, OEM font scaling, and the way Skia
hints glyphs on the target screen. They are verified once on hardware, not on
every review.

## The live preview

The gallery answers "does this screen look right". The live preview answers "does
this screen behave right", because it runs the same composables in the browser.

```bash
python3 scripts/preview-web.py --build --port 12001
```

The `preview` module compiles `android/app/src/main/java/com/exelyn/excode/ui/`
to wasmJs and supplies the platform bindings the app normally gets from Android:
preferences on `localStorage`, bundled fonts, image resources, and a shell that
answers the commands the terminal pane demonstrates. No screen is re-implemented
for the browser, so the preview cannot drift from the app. It is a review surface
for interaction, not a substitute for the recorded renders; approvals are still
recorded against the gallery.

`?pane=explorer|editor|shell|agent` opens the workspace on a panel, and
`?reset=1` clears the stored onboarding flag.

## The web mock

`design/web-mock/` is a browser client from the earlier design phase. It is kept
as a visual and asset reference only — it supplies the Geist woff2 sources that
`scripts/sync-fonts.py` instances for Android. It is not served for review, not
updated as part of app work, and not authoritative for any screen.

# Phantom Launcher

Android launcher project for Vivo Y35 / Android 14.

## Current implementation
- Android HOME activity and app drawer.
- Search installed launcher activities.
- Dark interface.
- Basic compatible icon-pack discovery using common launcher theme intents.
- Reads standard `res/xml/appfilter.xml` drawable mappings and applies mapped icons when available.
- Falls back to original app icons.

## Known limitations
- Icon-pack compatibility varies. This first engine supports common ADW/Nova-style theme discovery and standard appfilter XML; some packs use custom formats or different activity declarations.
- Icon-pack selection is currently session-only; persistent settings and per-app overrides are planned.
- Phantom Recents is not yet implemented. Android 14/Funtouch OS controls the real system Recents UI; a normal launcher cannot replace privileged task switching or obtain unrestricted task snapshots.
- This is an early development build, not a finished release APK.

## Build
GitHub Actions runs on pushes to `main` and manual dispatch. Download the debug APK from the successful workflow run's Artifacts section.

# AOV Realtime ESP

Standalone Android application project for real-time Arena of Valor screen capture and AI overlay.

## Current milestone
- Android MediaProjection foreground service.
- Transparent, non-touchable overlay.
- Screen frame acquisition via ImageReader.
- Training-image selection entry point.

## AI status
No enemy detector model is bundled yet. The app intentionally does not draw guessed enemy boxes. User-provided gameplay screenshots must be labeled and used to train a dedicated detector before real enemy recognition can be enabled.

## Build
From repository root:

```bash
gradle -p ArenaOfValorESP assembleDebug
```

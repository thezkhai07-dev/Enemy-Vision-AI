# Enemy Vision AI
Android prototype for screen-image analysis and floating visual markers.

- Select Liên Quân Mobile or Free Fire (selection is informational in this prototype).
- MediaProjection capture after explicit Android consent.
- ML Kit pose detection and overlay boxes for sufficiently visible human poses.
- No game-memory access, injection, or hidden-target inference.

## Limitations
This prototype detects human-like poses, not enemies. It cannot reliably distinguish opponents from teammates, NPCs, or spectators. Game-specific labeled data and a trained classifier are required. Fully occluded characters are not inferred. Real-device, landscape, and performance testing remain necessary.

GitHub Actions builds a debug APK on pushes to main or manual dispatch.
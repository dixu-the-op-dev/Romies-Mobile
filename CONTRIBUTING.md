# Contributing to Roamies Mobile

Thanks for helping improve **Roamies Mobile**! Every contribution keeps the floating companion crisp, responsive, and faithful to its obsidian-mint LED & 2.5D comic design system.

## Development Workflow

1. **Fork & Clone** `github.com/dixu-the-op-dev/romies-mobile`.
2. **Environment Setup**:
   ```bash
   cp .env.example .env
   ```
   Do **not** commit `.env` or real `GEMINI_API_KEY` / `GROQ_API_KEY` tokens.
3. **Run Tests Before Opening a PR**:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:assembleDebug
   ```

## Engineering Conventions

- **UI & Theme**: Use Jetpack Compose Material 3 with `MaterialTheme.colorScheme` tokens (`Type.kt` bundled fonts: `Space Grotesk`, `Outfit`, `Inter`, `JetBrains Mono`).
- **Floating Buddy**: Keep the floating buddy background-free with its dynamic bottom drop shadow; preserve gesture-only overlay controls (`1x Tap`, `2x Tap`, `3s Hold`, `Drag to Snooze`, `Fling`, `2x Shake`).
- **Accessibility Isolation**: Keep `RoamiesAccessibilityService` and `RoamiesA11yBridgeProvider` bound to `:accessibility` (`stopWithTask="false"`), and route cross-process calls through `RoamiesA11yBridge`.
- **Testing**: Add unit tests in `ExampleUnitTest.kt` and Compose UI / Room coverage in `ExampleRobolectricTest.kt` (`@Config(sdk = [35])`).

## ✨ Summary
<!-- Briefly describe what this PR adds, fixes, or improves in Roamies Mobile -->

## 🧪 Verification Checklist
- [ ] Respects **iOS Liquid Glass** tokens (`LocalIosGlassTokens`), bundled local fonts, and `>= 48.dp` touch targets
- [ ] Preserves background-free `Roamie LED` buddy & keeps the minimal `"Listening"` pill exclusive to **ChatGPT Skydive**
- [ ] Keeps `:accessibility` process isolation & `RoamiesA11yBridge` intact
- [ ] Zero idle cloud API uploads for wake-word detection & zero hardcoded API keys (`gsk_*`, `AQ.*`, `AIza*`)
- [ ] `./gradlew :app:testDebugUnitTest --console=plain` passes cleanly
- [ ] `./gradlew :app:assembleDebug` succeeds

## 📸 Screenshots / Recordings
<!-- Attach before/after screenshots or screen recordings if UI, overlays, or animations changed -->

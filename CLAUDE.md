# Project Rules: Signal Proximity Meter

- Always use Kotlin, Jetpack Compose (Material 3), and Jetpack Glance for widgets.
- Never hardcode exact meter distances from RSSI; always display dBm and relative proximity % with an EMA smoothing filter.
- Ensure every UI screen works cleanly in Dark Mode with high contrast for outdoor visibility.
- Before finishing any change, verify there are no missing imports, unhandled runtime permissions, or broken Gradle dependencies.
- Whenever changes are ready, commit and push to `main` so GitHub Actions builds a fresh `app-debug.apk` for phone installation.
- Keep one job per file, and put values Minus may want to change in `Tweaks.kt`. Update the "Where things are" table in README.md when files move.

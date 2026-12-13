# Quidgy — Quick Widgets by Umesh Labs

An AI-powered, offline-executing Android shortcut & widget compiler built with **Kotlin**, **Jetpack Compose**, and **Jetpack Glance**.

Describe any shortcut in plain English (or voice), and Quidgy compiles it into a native Android home-screen widget that runs **100% offline** with zero background battery drain.

---

## Features
- **Instant Offline Quick Widgets:** 1-tap pinned widgets for 4G/5G switching, Torch, Sleep Mode, Silent Mode, Battery & Temp, and Day Progress—zero AI quota required.
- **Voice-First AI Widget Compiler:** Powered by Gemini (`gemini-3.5-flash-lite` with reasoning) to generate multi-step workflows, WhatsApp direct messages, media playback, and Android system tweaks.
- **Custom Widget Designer:** Personalize any widget with your own gallery photos, custom names, font styles (`Serif`, `Sans`, `Mono`, `Script`), and matte presets—editable anytime by long-pressing the widget on your home screen.
- **Zero-Profit & Open Source:** Bring your own free Google AI Studio key. Quidgy never collects payments or routes your data through third-party servers.

---

## Download
Grab the latest signed APK directly from **[Releases](https://github.com/umeshchess/Quidgy/releases/latest)**.

### Optional: Auto-Toggle System Tweaks (Night Light, Clock Seconds)
Android restricts standalone apps from modifying `Settings.Secure`. To enable silent auto-toggles without root, run this once via ADB:
```bash
adb shell pm grant com.umesh.quidgy android.permission.WRITE_SECURE_SETTINGS

# SimpleNoPen

> **Simple. — *Simple is beautiful.***
>
> *Part of the **Simple.** collection (together with **[SimplReed](https://github.com/Luciogit26/SimplReed)** and **[SimpleAvc](https://github.com/Luciogit26/SimpleAvc)**): single-purpose, offline, ad-free tools inspired by the classic Unix philosophy — do one thing and do it well.*

**SimpleNoPen** is a lightweight, 100% offline, ad-free **Android smartphone app for on-call / standby phone calls** (*chiamate di reperibilità*). When an on-call phone call comes in, a quick floating overlay lets you record caller details, phone number, location, and issue **without needing pen and paper** — saved locally on your phone for later review or export.

---

## Features / Funzionalità

- **Built for On-Call Smartphone Duty (*Reperibilità*):** automatic floating overlay button (`CallOverlayService`) triggered during incoming calls so you can jot down notes in seconds even in the middle of the night.
- **Structured Local Log (Room SQLite):** saves date/time, caller name, phone number, location, and problem description 100% offline on device.
- **Fast Search & Export:** review past on-call logs and share/export reports easily.
- **Zero Ads, Zero Cloud, Zero Trackers:** everything stays strictly on your phone.

---

## Installation / Installazione su Android

1. Download `SimpleNoPen-v1.0.0.apk` from the [Latest Release](https://github.com/Luciogit26/SimpleNoPen/releases/latest).
2. **Android / Google Play Protect warning (normal for GitHub APKs):**
   - Because this app is distributed directly via GitHub (outside the Google Play Store), Android may warn that it cannot verify the developer or looks unsafe.
   - Tap **"More details" → "Install anyway"** *(in italiano: **"Altri dettagli" → "Installa comunque"**)*.
3. **Grant permissions on first launch:**
   - **Phone State** (to detect incoming on-call phone calls), **Display over other apps** (for the floating quick-note overlay), and **Notifications**.
   - *(Android 13–15 note: if "Display over other apps" is grayed out as a "Restricted setting", open **Settings → Apps → SimpleNoPen → ⋮ (top right) → Allow restricted settings**.)*

## Build from Source

```bash
gradle :app:assembleDebug
```

---

## License

MIT License — see [LICENSE](LICENSE).

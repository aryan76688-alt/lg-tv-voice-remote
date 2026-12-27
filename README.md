# LG TV Voice Remote (Android)

An Android TV remote app for **LG webOS Smart TVs** (2014–2026) that connects **directly over local Wi-Fi** using LG's SSAP WebSocket protocol—**no server required** and **no Google Voice Assistant needed on the TV**.

## Features
- **Direct Wi-Fi Control (No Server):** Auto-discovers LG TVs via SSDP (`239.255.255.250:1900`) or manual IP, supports both `ws://:3000` and `wss://:3001`, and saves pairing keys locally.
- **Built-in On-Device Voice Assistant:** Uses Android `SpeechRecognizer` + optional `TextToSpeech` feedback to control power, volume (`"Volume 25"`, `"Mute"`), channels, HDMI inputs, media playback, navigation, installed apps, and TV search/text input.
- **Full Remote UI:** Circular D-pad, Back/Home/Settings/Info, toggleable `0–9` numpad, Volume/Channel rockers & slider, media transport, and color buttons.
- **Magic Cursor Touchpad & Keyboard:** Trackpad pointer control (`move`, `click`, `scroll`) and direct TV on-screen keyboard text input.
- **Apps & Inputs:** Loads installed LG TV apps and HDMI inputs directly from the TV.
- **Wake-on-LAN:** Power ON the TV from standby using UDP magic packets.

## Download APK
Pre-built signed APK: [`releases/LG-TV-Voice-Remote-v1.0.0.apk`](releases/LG-TV-Voice-Remote-v1.0.0.apk)

## TV Setup
1. Keep your phone and LG Smart TV on the same Wi-Fi network.
2. On the LG TV, enable **Settings → General → Devices → External Devices → LG Connect Apps**.
3. For Wake-on-LAN Power On, enable **Mobile TV On / Turn On via Wi-Fi** in Network settings.
4. Open the app, scan or enter the TV IP in the **Devices** tab, and accept the pairing prompt on the TV screen once.

## Build from Source
```bash
gradle testDebugUnitTest assembleDebug
```

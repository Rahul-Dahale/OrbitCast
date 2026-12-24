<div align="center">

<img src="docs/banner.svg" alt="OrbitCast: offline streaming and file sharing" width="100%"/>

**Offline media streaming and file sharing over Wi-Fi or a hotspot.**

![Platform](https://img.shields.io/badge/platform-Android%208%2B%20%7C%20TV%20%7C%20Auto-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)

[![Releases](https://img.shields.io/badge/Download-Releases-3DDC84?style=for-the-badge)](https://github.com/Rahul-Dahale/OrbitCast/releases)

<img src="docs/demo.gif" alt="Animated download progress preview" width="260"/>

</div>

<img src="docs/divider.svg" alt="" width="100%"/>

## ✨ About
One app, two roles: the **Host** shares chosen folders and files, and the **Client** browses, streams and downloads them. No internet needed.

## 🌟 Features
- 📡 Find the Host by radar list, address or QR code, with PIN protection.
- 🎬 Stream video and music, and view photos and documents.
- 📥 Download with pause and resume, a progress bar and notifications.
- 📺 Android TV client, and music browsing in Android Auto.

<img src="docs/divider.svg" alt="" width="100%"/>

## 📱 Screenshots
<table align="center"><tr><td align="center"><img src="docs/screenshots/home.png" width="240" alt="home"/><br/><sub>Home</sub></td><td align="center"><img src="docs/screenshots/library.png" width="240" alt="library"/><br/><sub>Library</sub></td><td align="center"><img src="docs/screenshots/about.png" width="240" alt="about"/><br/><sub>About</sub></td></tr></table>

<sub>Simplified interface previews with sample data, not device captures.</sub>

<img src="docs/divider.svg" alt="" width="100%"/>

## 🚀 How to use
1. Connect both devices to one Wi-Fi network or hotspot.
2. On the first device, choose **Host**, add a folder and start the server.
3. On the second, choose **Client**, pick the Host or scan its QR code, and enter the PIN if asked.

For Android Auto with a sideloaded app, enable **Unknown sources** in Android Auto’s developer settings, then connect to the Host on the phone once.


**Tech stack:** Kotlin, Jetpack Compose, Media3, Ktor, Hilt, Coil, ZXing. See [ARCHITECTURE.md](ARCHITECTURE.md).

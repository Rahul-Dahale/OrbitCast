<div align="center">

<img src="docs/banner.svg" alt="OrbitCast: offline streaming and file sharing" width="100%"/>

**Stream and share files with nearby devices over Wi-Fi or a hotspot. No internet needed.**

![Platform](https://img.shields.io/badge/platform-Android%208%2B%20%7C%20TV%20%7C%20Auto-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![Theme](https://img.shields.io/badge/theme-light%20%2B%20dark-6C5CE7)

[![Releases](https://img.shields.io/badge/Download-Releases-3DDC84?style=for-the-badge)](https://github.com/Rahul-Dahale/OrbitCast/releases)

<img src="docs/hero.png" alt="OrbitCast home, host, library and connect screens in light and dark mode" width="100%"/>

</div>

<img src="docs/divider.svg" alt="" width="100%"/>

## ✨ Two roles, one app

<table>
<tr>
<td align="center" width="50%"><img src="design/icons/host.svg" width="96" alt="Host icon: a ringed planet sending out waves"/><br/><b>Host</b><br/>Shares the folders and files you choose.</td>
<td align="center" width="50%"><img src="design/icons/client.svg" width="96" alt="Client icon: a satellite receiving a signal"/><br/><b>Client</b><br/>Browses, streams and downloads them.</td>
</tr>
</table>

## 🌟 Features

- 📡 Find a Host from the radar list, by address or by QR code, with PIN protection.
- 🎬 Stream video and music, and view photos, PDFs and text files.
- 📥 Download with pause and resume, progress and notifications.
- 🧭 Floating frosted-glass navigation bar with a sliding selection pill.
- 🌗 Light and dark mode, or follow the system setting.
- 🛰️ Custom line icons and animated orbit artwork, drawn in code.
- 📺 Android TV client, and music browsing in Android Auto.

<img src="docs/divider.svg" alt="" width="100%"/>

## 🎞️ Demo

<div align="center"><img src="docs/demo.gif" width="300" alt="Animated walkthrough of OrbitCast"/></div>

## 📱 Screenshots

### Dark mode

| Home | Host | Find a Host |
|:---:|:---:|:---:|
| <img src="docs/screenshots/home-dark.png" width="250" alt="Home, dark"/> | <img src="docs/screenshots/host-dark.png" width="250" alt="Host sharing, dark"/> | <img src="docs/screenshots/connect-dark.png" width="250" alt="Find a Host, dark"/> |

| Library | Downloads | About |
|:---:|:---:|:---:|
| <img src="docs/screenshots/library-dark.png" width="250" alt="Library, dark"/> | <img src="docs/screenshots/downloads-dark.png" width="250" alt="Downloads, dark"/> | <img src="docs/screenshots/about-dark.png" width="250" alt="About, dark"/> |

### Light mode

| Home | Host | Find a Host |
|:---:|:---:|:---:|
| <img src="docs/screenshots/home-light.png" width="250" alt="Home, light"/> | <img src="docs/screenshots/host-light.png" width="250" alt="Host sharing, light"/> | <img src="docs/screenshots/connect-light.png" width="250" alt="Find a Host, light"/> |

| Library | Downloads | QR code |
|:---:|:---:|:---:|
| <img src="docs/screenshots/library-light.png" width="250" alt="Library, light"/> | <img src="docs/screenshots/downloads-light.png" width="250" alt="Downloads, light"/> | <img src="docs/screenshots/host-qr-light.png" width="250" alt="Host QR code, light"/> |

<sub>Design previews with sample data, rendered from the app's colours and icons. They are not device captures.</sub>

<img src="docs/divider.svg" alt="" width="100%"/>

## 🚀 How to use

1. Connect both devices to one Wi-Fi network or hotspot.
2. On the first device, open **Host**, add a folder or files, and tap **Start sharing**.
3. On the second, open **Client**, pick the Host or scan its QR code, and enter the PIN if asked.

To change the theme, tap the sun or moon on Home, or choose **System**, **Light** or **Dark** under **About**. TV and the full-screen players are always dark.

For Android Auto with a sideloaded app, enable **Unknown sources** in Android Auto’s developer settings, then connect to the Host on the phone once.

## 🛠️ Build

Open the project in Android Studio (JDK 17 or newer, Android SDK 35), let Gradle sync, and run the `app` configuration.

The frosted blur needs Android 12 or newer. On Android 8 to 11 the navigation bar uses a more solid tint.

## 🎨 Design

| | Dark | Light |
|---|---|---|
| Background | `#0B0D18` | `#F4F5FB` |
| Text | `#F3F4FF` | `#14162B` |
| Accent | `#9B8CFF` | `#5443CF` |
| Signal | `#2EE6D6` | `#007874` |

Brand indigo `#6C5CE7` and cyan `#00CEC9` are shared by both. Headings use [Outfit](design/OFL-Outfit.txt) (SIL Open Font License).

To regenerate the previews, GIF and animated icons:

```bash
pip install playwright pillow qrcode
playwright install chromium
python3 design/screenshots/render.py
```

**Releasing:** see the [F-Droid guide](docs/FDROID.md).

**Tech stack:** Kotlin, Jetpack Compose, Media3, Ktor, Hilt, Coil, ZXing. See [ARCHITECTURE.md](ARCHITECTURE.md).

## 📄 License

Copyright © 2026 Rahul Dahale.

OrbitCast is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License, version 3 or (at your option) any later version. It comes with no warranty. See [LICENSE](LICENSE).

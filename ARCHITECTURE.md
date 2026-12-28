# OrbitCast: foundation architecture

## Folder structure

```
OrbitCast/
├── settings.gradle.kts            modules: :app, :core
├── build.gradle.kts               plugin aliases only
├── gradle/libs.versions.toml      every version lives here
├── design/                        logo source: SVGs, generator script, original PNG
├── core/                          Android library, no UI, no Hilt
│   └── src/main/kotlin/com/orbitcast/core/
│       ├── model/                 SharedFile, Category, ServerInfo, ClientInfo
│       ├── library/               FileRepository, SafFileRepository (SAF index), LibraryStore
│       ├── server/                OrbitServer (Ktor CIO), RangeParser, ClientTracker
│       ├── net/                   NetworkUtils (hotspot-aware LAN IP)
│       ├── qr/                    QrGenerator (ZXing)
│       └── discovery/             (next: NSD advertiser + browser)
└── app/
    └── src/main/kotlin/com/orbitcast/app/
        ├── di/                    Hilt wiring
        ├── service/               ServerService (foreground, locks, notification)
        └── ui/
            ├── theme/             palette + Material 3 scheme
            ├── host/              Host dashboard
            ├── client/            Connect, Library, Downloads
            ├── player/            Video / music player
            ├── viewer/            Image viewer
            ├── tv/                Android TV screens
            └── art/               Canvas illustrations + OrbitBackdrop
```

Planned for later modules, all reusing `:core`:

| Module | Contents |
|---|---|
| `:client` (next) | Ktor/OkHttp client, NSD browser, manual IP + QR join, file browser, download manager |
| `:app` mobile UI | Material 3 screens, Media3 video/music/image/PDF viewers |
| `:app` TV UI | `androidx.tv.material3` screens, D-pad focus (manifest and banner already wired) |
| `:app` auto | Media3 `MediaLibraryService` browsing the Host's `AUDIO` category (manifest metadata already wired) |

## Client module (added)

| Piece | Where | Notes |
|---|---|---|
| NSD advertise | `core/discovery/NsdAdvertiser` | Started by `ServerService` after the server binds; type `_orbitcast._tcp.` |
| NSD browse | `core/discovery/NsdBrowser` | Flow of resolved hosts; holds a multicast lock while collected; resolves one service at a time |
| Manual / QR join | `core/client/JoinAddress` | Accepts `ip`, `ip:port`, full URL (the Host's QR encodes the URL); unit tested |
| API client | `core/client/OrbitClient` | `info`, `files`, `ping`, `streamUrl`, `downloadUrl` |
| Downloads | `core/client/Downloader` | MediaStore on Android 10+, public Downloads on 8-9; pause = cancel + keep partial, resume = `Range` request; progress and speed per item |
| Session | `app/client/ClientSession` | The connected Host, shared across screens |
| Screens | `app/ui/` | Role picker, Connect (radar, list, address, QR scan), Library (tabs: Videos, Music, Photos, Documents, All Files), Downloads |
| Art | `app/ui/art/` | Animated Canvas art (home orbit, radar, Host, Client, empty state) and custom line icons in `OrbitIcons` |

Screen flow: Role picker → Host dashboard, or Connect → Library ⇄ Downloads.

Known gaps in this module:
- Downloads run inside the app process, so Android can stop them when the app is killed in the background.
  A foreground download service is a reasonable follow-up.
- When you raise `targetSdk` past 35, check whether newer Android versions require a local-network
  permission for NSD / LAN HTTP.

## Player, viewers, backgrounds and TV (added)

| Piece | Where | Notes |
|---|---|---|
| Video / music player | `app/ui/player/PlayerScreen` | Media3 ExoPlayer streaming over HTTP Range. Tap toggles controls, double-tap left/right = -10s/+10s, swipe left half = brightness, right half = volume, seek bar with buffered layer, speed 0.5x-2x, fit/fill, rotate, previous/next through the folder's playlist, auto-hide, forced landscape for video |
| Player plumbing | `app/ui/player/PlayerSupport` | `rememberExoPlayer`, `PlayerUiState`, `SeekBar`, spinning-record `AudioArt` |
| Image viewer | `app/ui/viewer/ImageViewerScreen` | Coil, swipe between photos, pinch and double-tap zoom, pan |
| Backdrop | `app/ui/art/OrbitBackdrop` | Still gradient, glows and one orbit ring, with stars in dark mode |
| Theme | `app/ui/theme/Theme.kt` | Light and dark palettes, Outfit headings; the System/Light/Dark choice is saved by `ThemeStore`. TV is always dark |
| Navigation bar | `app/ui/components/GlassNavBar.kt` | Floating capsule over a blurred copy of the screen (Android 12+; solid tint below). Hidden on players and viewers |
| TV UI | `app/ui/tv/` | Chosen at launch when the device is a TV. Connect, Library (focus-driven category menu + card grid), remote-driven player (OK = play/pause, Left/Right = seek, hold to accelerate, Next/Previous) |

The TV app is a Client. Hosting is done from a phone or tablet because TVs have no usable folder picker.

## Security, documents, background music, downloads (added)

| Piece | Where | Notes |
|---|---|---|
| Host PIN | `core/server/PinGate`, `HostSettings`, `OrbitServer.requirePin` | On by default, 6 digits, regenerate any time. Sent as `X-Orbit-Pin` header or `?pin=` (players and image loaders can't set headers). `/api/info` stays open so a client can learn `pinRequired`. 8 wrong tries per minute locks that address (`429`). The QR encodes `http://ip:port/?pin=...` |
| PIN prompt | `app/ui/client/PinDialog` | Phone and TV. Last Host + PIN are remembered for Android Auto |
| Document viewer | `app/ui/viewer/DocumentViewerScreen` | File is copied to the app cache only, then PDFs render page by page with `PdfRenderer`, and `text/*` shows as monospace (first 1 MB). Phone only |
| Background music | `app/service/OrbitMediaService` | Media3 `MediaLibraryService`: notification and lock-screen controls, keeps playing after the screen closes. Music in the phone player is routed through it (`ui/player/BackgroundAudio`) |
| Android Auto | same service + `automotive_app_desc.xml` | Browse tree: OrbitCast > Music > songs. Tapping a song queues the whole list |
| Download service | `app/service/DownloadService` | Foreground service while anything is downloading, overall progress notification, stops itself when idle, pauses downloads if Android 15 times it out |

Verified here: the pure-Kotlin logic (`RangeParser`, `PinGate`, `JoinAddress`) compiles and its 32 tests pass.
Not verified here: everything that needs the Android SDK, Ktor or Media3 (no SDK in the build environment).

Known limits:
- TV is Client-only and has no document preview.
- Downloads in progress are lost if the app process is killed (no persistence of the queue).
- Traffic is plain HTTP on the local network; the PIN is not encrypted in transit. Fine for a home network or
  your own hotspot, not for a shared public Wi-Fi.
- A new PIN disconnects clients that were using the old one until they re-enter it.

## Server API (protocol version 1)

| Route | Purpose |
|---|---|
| `GET /api/info` | `{name, protocol, fileCount}` |
| `GET /api/ping` | `204`; heartbeat so clients stay counted as connected |
| `GET /api/files?category=VIDEO` | `{files: [{id, name, mime, size, category, modified}]}` |
| `GET /api/stream/{id}` | Inline bytes, `Accept-Ranges: bytes`, `206` on `Range` |
| `GET /api/download/{id}` | Same bytes with `Content-Disposition: attachment` |

`HEAD` works on both file routes. Quick test from any device on the network:

```
curl -i -H "Range: bytes=0-99" http://<host-ip>:8765/api/stream/<id>     # expect 206 + Content-Range
curl -i -H "Range: bytes=999999999999-" http://<host-ip>:8765/api/stream/<id>   # expect 416
```

## Range handling

`RangeParser` is pure Kotlin with unit tests (`core/src/test`). It supports `a-b`, `a-` and `-n`.
Multi-range, other units and malformed headers are ignored and answered with `200` (allowed by RFC 9110).
`OrbitServer.serveFile` opens the SAF file descriptor, seeks via `FileChannel.position()` (O(1), no
read-and-discard) and streams 64 KB chunks with a known `Content-Length`.

## Things to know before building on this

1. **Not compiled yet.** This was written without an Android SDK available. Expect to fix a few import
   or API-signature issues on first sync, most likely around Ktor 3's `ByteWriteChannel.writeFully`.
2. **Versions are conservative.** The catalog pins versions I know are mutually compatible (AGP 8.7, Kotlin 2.1,
   Ktor 3.0.2, Media3 1.5, Compose BOM 2024.12). Let Android Studio's upgrade hints bump them.
3. **`dataSync` foreground services are capped on Android 15** (about 6 hours per 24 hours); the service
   shuts down cleanly in `onTimeout`. `mediaPlayback` avoids the cap but is only legitimate while media is
   actually playing, so it isn't used for the idle server.
4. **Access control** is a PIN (see above); traffic itself is unencrypted HTTP.
5. **Hotspot IP** depends on vendor interface names (`ap0`, `swlan0`, `wlan1`); `NetworkUtils` prefers those
   over `wlan0`. Test on a few devices.
6. `local.properties` (SDK path) is created by Android Studio. The Gradle wrapper jar is not included;
   Android Studio downloads Gradle 8.10.2 from `gradle-wrapper.properties`.

## Logo

`design/generate_logo.py <project-root>` regenerates every logo asset (adaptive icon foreground, monochrome
themed-icon layer, notification icon, TV banner, SVGs). Your original blue artwork is kept as
`design/orbitcast_icon_original_blue.svg`; to ship the blue version, swap `BRAND` for `BLUE` in `main()`.

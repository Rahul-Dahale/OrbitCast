# Publishing OrbitCast on F-Droid

F-Droid builds the app itself from your public source code and signs it. You submit a small recipe file, not an APK.

## Already prepared in this project

| Item | Where |
|---|---|
| GPL-3.0-or-later license | `LICENSE` |
| App ID `io.github.rahul_dahale.orbitcast` | `app/build.gradle.kts` |
| Google dependency metadata turned off | `dependenciesInfo` in the same file |
| Unused location and nearby-devices permissions removed | `AndroidManifest.xml` |
| Gradle wrapper | `gradlew`, `gradle/wrapper/` |
| Store listing, icon, feature graphic, screenshots | `fastlane/metadata/android/en-US/` |
| F-Droid build recipe | `fdroid/io.github.rahul_dahale.orbitcast.yml` |
| Build check on GitHub | `.github/workflows/build.yml` |

## 1. Build the release version

```bash
./gradlew test assembleRelease     # Windows: gradlew.bat test assembleRelease
```

A release build is shrunk by R8, so it can fail or crash where the debug build worked. Sign it (see the end of this page) or set the build variant to `release` in Android Studio, then check on a real phone:

- Start sharing, connect from a second device, and browse the files.
- Stream a video and a song, open a photo and a PDF.
- Download a file, then scan the QR code.

The new app ID installs as a separate app, so uninstall the old one to avoid confusion.

## 2. Use real screenshots

The screenshots in `fastlane/.../phoneScreenshots/` are design previews. Replace them with captures from your phone, keeping the names `1.png`, `2.png` and so on:

```bash
adb shell screencap -p /sdcard/1.png
adb pull /sdcard/1.png fastlane/metadata/android/en-US/images/phoneScreenshots/1.png
```

## 3. Push and tag

Push everything to `https://github.com/Rahul-Dahale/OrbitCast`, wait for the **Build** action to pass, then:

```bash
git tag -a v1.2.0 -m "OrbitCast 1.2.0"
git push origin v1.2.0
git rev-parse v1.2.0^{commit}      # prints the full commit hash
```

Paste that hash into `commit:` in `fdroid/io.github.rahul_dahale.orbitcast.yml`.

## 4. Submit to F-Droid

1. Create a GitLab account and fork <https://gitlab.com/fdroid/fdroiddata>.
2. In your fork, create a branch named `io.github.rahul_dahale.orbitcast`.
3. Add the recipe file as `metadata/io.github.rahul_dahale.orbitcast.yml`.
4. Commit with the message `New App: io.github.rahul_dahale.orbitcast`.
5. Open a merge request to `fdroid/fdroiddata` and fill in its checklist. Say that you are the author.
6. Watch the pipeline. It builds your app; if it fails, open the log, fix the cause and push again. A code fix needs a new commit hash in the recipe.
7. Answer reviewers' comments. Once merged, the app appears after F-Droid's next build and signing cycle.

To test the recipe on your own computer first (optional, needs `fdroidserver`):

```bash
fdroid lint io.github.rahul_dahale.orbitcast
fdroid build -v -l io.github.rahul_dahale.orbitcast
```

## 5. Releasing updates

1. Raise `versionCode` (2, 3, ...) and `versionName` in `app/build.gradle.kts`.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (500 characters at most).
3. Commit, then tag `v<versionName>` and push the tag.

The recipe watches your tags, so you don't need another merge request for ordinary updates.

## Optional: IzzyOnDroid

[IzzyOnDroid](https://izzyondroid.org/docs/general/AppInclusionPolicy/) is a separate F-Droid repository that distributes your own signed APK from GitHub Releases, usually up to 30 MB.

```bash
keytool -genkeypair -v -keystore orbitcast.jks -alias orbitcast -keyalg RSA -keysize 4096 -validity 10000
# apksigner is in the Android SDK under build-tools/<version>/
apksigner sign --ks orbitcast.jks --out OrbitCast-1.2.0.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

Keep `orbitcast.jks` and its password backed up and out of Git: without them you can't ship updates. F-Droid signs with its own key, so someone who installed one version must uninstall before switching to the other.

## Things a reviewer may ask about

- **Unencrypted HTTP:** Host and Client talk over plain HTTP on the local network. The store description says so.
- **Android Auto:** the `com.google.android.gms.car.application` entry in the manifest is only a label Android Auto reads. It adds no Google library.
- **Categories:** reviewers may change them.

## Official references

- [Quick start guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/)
- [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/)
- [Descriptions, graphics and screenshots](https://f-droid.org/en/docs/All_About_Descriptions_Graphics_and_Screenshots/)

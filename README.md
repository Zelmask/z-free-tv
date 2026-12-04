# ZFreeTv

A free Android remote for compatible Samsung Smart TVs. Control your TV, browse installed apps, and discover devices over local Wi-Fi.

![ZFreeTv app preview](docs/screenshots/app-preview.gif)

Available in English and French. The app follows the system language by default and uses English when a translation is unavailable. Change this in **Settings → App language**.

## Features

- Discover TVs on Wi-Fi or add one by IP; pair and save it for later.
- Control your TV with D-pad, touchpad, or keypad controls.
- Browse, search, and launch apps reported by the TV.
- Wake a supported TV over the network with Wake-on-LAN.
- Check GitHub for app updates manually or once per day, then download and install them with Android's confirmation.
- Choose English, French, or the system language, plus appearance, haptics, and auto-reconnect settings.

On supported TVs, the app screen uses the TV's MobileBFF home-screen tiles and their TV-provided launch IDs. This is the launcher list, not a guarantee of every installed package; older TVs can report apps through the remote channel or the strictly verified shortcut fallback. Running indicators use TV status responses, and unknown status is shown as unavailable rather than guessed. Status refreshes on entering the Apps screen and after launches or Home, Back, Source, and OK actions. Launch status is retried for up to about 25 seconds while the app starts; repeated navigation presses are coalesced.

## Requirements

- Android 7.0 (API 24) or later.
- A compatible Samsung Smart TV with network control enabled.
- Phone and TV on the same local network for discovery and control.

## Getting started

1. Install and open ZFreeTv, then grant local network access if requested.
2. Open **Devices** and tap **Scan Wi-Fi**, or choose **Add by IP**.
3. Select your TV and approve the pairing request on the TV if prompted.
4. Open **Remote** to control it or **Apps** to launch TV apps.

## Build from source

Open the project in Android Studio and sync Gradle. From PowerShell in the project directory:

Gradle uses the JDK already provided by the environment through `JAVA_HOME` or `PATH`; it does not download a JDK.

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

## Create a signed release

From PowerShell in the project directory, pass the path to your existing release keystore and its key alias:

```powershell
.\release.ps1 -KeystorePath 'C:\path\to\release-key.jks' -KeyAlias 'your-key-alias'
```

The script builds and signs the release APK, verifies it, and writes `app\release\z-free-tv.apk` with a matching `z-free-tv.apk.sha256` checksum file. It securely prompts for the keystore and key passwords; they are not saved to disk or the repository.

Before creating a release, increment `versionCode` and update `versionName` in `app\build.gradle.kts`. Publish a stable GitHub release whose tag matches `versionName`, and upload the signed APK as `z-free-tv.apk`. The app checks that release's GitHub SHA-256 digest and package identity before opening Android's installer. Android still requires the user to confirm installation, and the APK must use the same signing key as the installed app.

## License

ZFreeTv is licensed under the GNU General Public License, version 3 only (`GPL-3.0-only`). See [LICENSE](LICENSE) for the full license text.

## Privacy

Saved TV details and pairing information stay on the device. ZFreeTv requires local network access to discover and control TVs; no account is required. When daily update checks are enabled, the app contacts the public GitHub releases API. Downloaded APKs are SHA-256 checked before Android's installer is opened.

## App screenshots

See the [app screenshot gallery](docs/screenshots/README.md) for the remote, device discovery, TV apps, and English/French settings screens.

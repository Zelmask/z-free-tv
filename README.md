# ZFreeTv

ZFreeTv is a free Android remote control for compatible Samsung Smart TVs. It connects to your TV over your local Wi-Fi network and puts common remote controls, app shortcuts, and TV discovery in one place.

![ZFreeTv app icon](app/src/main/res/mipmap-xxxhdpi/ic_launcher.png)

> The app is available in English and French. By default, it follows the system language and uses English when that language is not available. Choose **Settings → App language** to select **System default**, **English**, or **Français**.

## Features

- Discover Samsung TVs on your Wi-Fi network, or add one manually by IP address.
- Pair with a TV and save it for future connections.
- Control the TV with a D-pad, touchpad, or numeric keypad.
- Send common remote commands for navigation, volume, channels, playback, and power.
- Browse installed TV apps, search the list, and launch apps. Availability depends on the TV model and its firmware.
- Use optional Wake-on-LAN when a valid MAC address is configured and the TV/network support it.
- Adapt the remote layout to portrait and landscape screens.
- Choose English, French, or the system language for the app interface.
- Choose System, Light, or Dark appearance, configure haptic feedback, and enable automatic reconnection when opening the app.

## Requirements

- Android 7.0 (API 24) or later.
- A compatible Samsung Smart TV with network control enabled.
- The phone and TV on the same local network for discovery and control.
- Local network permission on Android versions that request it.

Some TV features vary by model, region, firmware, and network configuration. The TV may ask you to approve the initial pairing request.

## Getting started

1. Install and open ZFreeTv.
2. Grant local network access when Android asks.
3. Open **Devices** and tap **Scan Wi-Fi**, or choose **Add by IP** to enter the TV's address manually.
4. Select the TV. If prompted, approve the connection on the TV.
5. Open **Remote** to control it, or **Apps** to browse and launch TV apps.

If discovery cannot find the TV, check that both devices are on the same network and try adding the TV by IP. Wake-on-LAN is optional; add the TV's MAC address in its device details if you want to use it.

## Build from source

Open the project in Android Studio and allow Gradle to sync. The project uses the Gradle wrapper, Android Gradle Plugin, Kotlin, and Jetpack Compose. Install the Android SDK platform required by the project (API 37) if Android Studio requests it.

From PowerShell in the project directory:

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

To build a release APK:

```powershell
.\gradlew.bat assembleRelease
```

The debug APK is written to `app\build\outputs\apk\debug\`. The release APK is written to `app\build\outputs\apk\release\`; configure release signing before distributing it.

## Privacy and permissions

ZFreeTv needs network access to discover and control TVs on your local network. Saved TV details and pairing information are kept on the device so the app can reconnect; no ZFreeTv account is required. Android may show a local network permission prompt depending on the OS version.

Haptic feedback also depends on the device's system touch-haptics setting. If system haptics are disabled, enable them in Android settings before turning on feedback in ZFreeTv.

## Screenshots

Captured from the running app on an Android phone. TV name, model, and network addresses are anonymized.

### Remote

[<img src="docs/screenshots/remote.png" width="300" alt="Remote screen with D-pad controls">](docs/screenshots/remote.png)

### TV Apps

[<img src="docs/screenshots/apps.png" width="300" alt="Installed TV apps screen">](docs/screenshots/apps.png)

### Devices

[<img src="docs/screenshots/devices.png" width="300" alt="TV discovery and saved devices screen">](docs/screenshots/devices.png)

### Settings

[<img src="docs/screenshots/settings.png" width="300" alt="Settings screen showing the app language selector, appearance, and behavior options">](docs/screenshots/settings.png)

[<img src="docs/screenshots/settings-language.png" width="300" alt="App language choices: System default, English, and Français">](docs/screenshots/settings-language.png)

[<img src="docs/screenshots/settings-fr.png" width="300" alt="Settings screen in French">](docs/screenshots/settings-fr.png)

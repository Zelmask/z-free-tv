# App screenshots

Captured from the running app on an Android phone. Device names and network details are anonymized.

## App preview

![Animated walkthrough of the remote, TV home-screen apps, and update settings](./app-preview.gif)

Captures are numbered in navigation order from left to right. When there are multiple captures in a section, they are ordered from top to bottom. Regenerate the animated preview from all numbered PNGs with:

```powershell
.\Create-AppPreviewGif.ps1
```

The script sorts the numbered captures and shows each one for one second. It requires Java, including Android Studio JBR.

## 01 - Remote

![Remote screen with D-pad controls](./01-remote.png)

## 02 - Apps

![TV home-screen app tiles with their current running status](./02-apps.png)

## 03 - Devices

![TV discovery and saved devices screen](./03-devices.png)

## 04-06 - Settings

![App language choices: System default, English, and Français](./04-settings-language.png)

![Settings screen showing daily GitHub update checks and the manual update action](./05-settings.png)

![French settings screen showing the daily update check option](./06-settings-fr.png)

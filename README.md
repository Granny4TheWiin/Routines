# Routines

Samsung-style routines for GrapheneOS and other Android 12+ phones. No internet permission, no tracking.

<p>
  <img src="screenshots/routines-list.jpg" width="180" alt="Routines list">
  <img src="screenshots/routine-add.jpg" width="180" alt="Adding a routine">
  <img src="screenshots/routine-if-options.jpg" width="180" alt="If options">
  <img src="screenshots/routines-tile-panel.jpg" width="180" alt="Quick settings tile panel">
  <img src="screenshots/quick-settings.jpg" width="180" alt="Routines quick settings tile">
</p>

## How it works

Each routine has an **If** and a **Then**. When all the If conditions are true, the routine starts. When one stops being true, the routine ends and undoes its changes (optional), then runs any end actions.

**If**
- Time period on chosen days (can cross midnight)
- Charging
- Bluetooth device connected
- Connected to a Wi-Fi network
- Manual: start and stop it yourself from the app or the quick settings tile

**Then**
- Brightness
- Ringer mode (sound, vibrate, mute)
- Volume (ring, notification, media, alarm)
- Do Not Disturb
- Ringtone or notification sound
- Screen timeout
- Night Light and Extra dim
- Turn a [Clock You](https://github.com/Granny4TheWiin/ClockYou) alarm on or off

## Setup

1. Install the APK from [Releases](../../releases).
2. Grant the permissions the app asks for.
3. For Night Light and Extra dim, run once from a computer:
   ```
   adb shell pm grant app.routines android.permission.WRITE_SECURE_SETTINGS
   ```
4. For alarm actions, install the [Clock You fork](https://github.com/Granny4TheWiin/ClockYou) first.

## Build

```
./gradlew assembleRelease
```

## License

[GPL-3.0](LICENSE): you can use, change and share it freely, but changed versions you share must stay open source under the same license.

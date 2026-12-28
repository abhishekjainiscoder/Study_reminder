# Study Reminder

Offline reminder app (Kotlin + Jetpack Compose) for Android 8.0 and newer.
No ads, no login, no internet permission.

## Build status

This code has **not been compiled as an Android app or run on a phone**. It was
written without access to an Android SDK. Only the scheduling logic
(`Schedule.kt` and its 8 unit tests) was compiled and run. Expect that the first
build could show an error. If it does, send the error text to get it fixed.

## Build the APK

### Option A: Android Studio (computer)

1. Install a current Android Studio.
2. Unzip the project, then **File > Open** the `StudyReminder` folder.
3. Wait for Gradle sync (needs internet once). Install SDK 36 if asked.
4. **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.
5. The APK is `app/build/outputs/apk/debug/app-debug.apk`.

### Option B: command line

Needs JDK 17 or 21 and Android SDK 36. Set `ANDROID_HOME`, then:

    ./gradlew testDebugUnitTest assembleDebug      # Windows: gradlew.bat

### Option C: GitHub (no Android tools needed)

1. Create a **private** GitHub repository.
2. Upload the *contents* of the `StudyReminder` folder, including the hidden
   `.github` folder. A computer is easiest. Phone uploaders often skip hidden
   folders; if so, create `.github/workflows/build.yml` with **Add file > Create
   new file** and paste its contents.
3. Open **Actions > Build APK**. When it is green, download `StudyReminder-apk`
   and unzip it.

## Install

Copy the APK to the phone, open it and allow "Install unknown apps". Then open
the app and complete the **Setup** screen.

## How it works

| Part | File |
|---|---|
| Next-time calculation | `Schedule.kt` |
| `setAlarmClock`, restore after changes | `Scheduler.kt` |
| Alarm, boot, update, time and zone receivers | `Receivers.kt` |
| Foreground service: sound, vibration, 60 s limit | `AlarmService.kt` |
| Full-screen intent notification, missed notice | `Notifications.kt` |
| Full-screen alert | `AlarmActivity.kt` |

Behaviour worth knowing:

- "Every N hours" counts from the start time each day and includes the end time
  only if it falls on a step. An end earlier than the start runs past midnight.
  The chosen weekdays apply to the day the window starts.
- Snooze is separate from the normal schedule.
- If two reminders fire together, the second waits for the first.
- Reminders missed while the phone was off are reported once per reminder, not
  once for every skipped hour.
- Data is in device-protected storage so reminders can ring after a reboot
  before you unlock. That storage is encrypted by the device but not by your PIN.
- "Crop" is a centre crop to fill the screen. There is no manual crop editor.

## Limitations

- **Unlocked and in use:** Android normally shows a banner, not the full screen.
  Tap it to open the image.
- **Force stop** cancels all alarms. Some phone makers do this when you swipe the
  app from recents. Open the app once to restore them.
- **Phone switched off:** nothing can ring. You get a "Missed" notice later.
- **Silent mode:** sound uses the alarm volume, so it normally still plays. At
  alarm volume 0 it is silent.
- **Do Not Disturb:** works only if DND allows alarms. "Total silence", or alarms
  turned off in DND, can block sound, vibration and the pop-up. The app does not
  try to override this.
- **Before first unlock after reboot:** a phone ringtone may be unavailable, so
  the default alarm sound is used.
- **Headphones:** Android decides where alarm audio plays.
- **Permissions removed:** without exact alarms nothing is scheduled. Without
  notifications you see no alert or missed notice. Without full-screen permission
  you get only a notification.
- **Play Store:** publishing needs your own signing key and a review of the
  full-screen and battery permissions against Play policy.

## Versions

AGP 8.13.0, Gradle 8.14.9, Kotlin 2.2.20, Compose BOM 2025.09.00,
compile/target SDK 36, min SDK 26. These are not the newest releases. Upgrade
only after the first build works.

Each GitHub build is signed with a new debug key. Uninstall the previous test
build before installing a newer one (this erases its reminders).

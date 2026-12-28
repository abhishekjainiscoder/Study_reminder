# Test checklist

Write the phone model and Android version here: ____________

Before starting: all Setup items show ✓ and alarm volume is above 0.
Use a reminder with your own image, ringtone and vibration on.

## Basics
- [ ] Create, edit, switch off, switch on, delete
- [ ] A switched-off reminder does not ring
- [ ] Gallery image shows in preview; Fit and Crop differ; photo is upright
- [ ] Delete the original photo from the gallery: the reminder still shows it
- [ ] Phone ringtone plays; own audio file plays
- [ ] Vibration off and ringtone off each work
- [ ] Test now works. With the phone unlocked, tapping the banner opens the full image
- [ ] Done stops sound and vibration
- [ ] Snooze 5, 10 and 15 min each ring again on time
- [ ] No touch for 60 s: sound and vibration stop, "Missed" notice appears, tapping it opens the image
- [ ] Two reminders at the same minute: second follows the first
- [ ] Once reminder switches itself off after ringing
- [ ] Daily reminder rings on a chosen day and not on an unchosen day

## Locked screen
- [ ] "Test in 15 s", lock the phone: screen turns on with the image
- [ ] Real reminder after 30+ minutes locked, unplugged: rings on time

## App closed
- [ ] Swipe app from recents, wait for the reminder: rings
- [ ] If not, allow Autostart / Unrestricted battery and repeat
- [ ] Force stop: it does NOT ring (expected). Open the app: next time is restored

## Silent mode
- [ ] Ring mode Silent, alarm volume up: sound plays
- [ ] Ring mode Vibrate: sound plays and vibrates
- [ ] Alarm volume 0: no sound (expected), alert still shows

## Do Not Disturb
- [ ] DND on, alarms allowed: rings and shows
- [ ] DND with alarms blocked, or Total silence: note what happens: ______

## Reboot, update, time
- [ ] Set reminder 5 min ahead, reboot, do NOT unlock: rings
- [ ] Set reminder 2 min ahead, power off 5 min, power on: "Missed" notice
- [ ] Snooze 15 min, reboot: snooze still rings
- [ ] Install a newer build over the app (raise versionCode): reminders remain and ring
- [ ] Change timezone: "Next" shows the same wall-clock time
- [ ] Set the clock manually to 2 min before a reminder: rings. Restore automatic time

## Hourly repeat
- [ ] Every 1 h, start a few minutes from now, end 3 h later: rings at each listed time
- [ ] Nothing rings after the end time; next is tomorrow's start
- [ ] Ignore one occurrence: it becomes "Missed" and the next hour still rings
- [ ] Snooze one occurrence: the next hourly time is unchanged
- [ ] Window across midnight (23:00 to 01:00) rings after midnight
- [ ] Leave overnight, unplugged and locked: first ring next day is on time

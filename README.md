# أذان اللحيدان — Native Android 2.0

100% Kotlin + Android Views / Canvas. No WebView, HTML, JavaScript or WebKit dependency.
Package `com.adan.alahidan`, Android 7.0+ (API 24), target/compile SDK 34, JDK 17, Gradle wrapper 8.7.

## Build and verification

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.
GitHub Actions runs the command above on push to main or manual dispatch, saves APK + verification reports, and creates a GitHub release. Debug APKs are signed with the runner's debug key, which may change across CI builds: uninstall an older differently-signed build before installation (this deletes local settings). This is not a Play Store release build.

## Features

- Four native RTL Arabic tabs, parchment and optional dark palette, bundled provided sheikh photo/audio.
- Selected Moroccan cities + GPS coordinates (nearest city is a label, calculations use actual coordinates), custom locality coordinates.
- Aladhan Morocco method 21, full current and next month cached by location/month in SharedPreferences; daily fallback uses actual date and 19°/17° solar calculation in `Africa/Casablanca`, standard Asr shadow factor 1. Offline dates are approximate. Legal timezone accuracy depends on Android's timezone database.
- Five independent persisted bells; no sunrise bell and no master Adhan switch. Displayed times do not include offset; next countdown and alarms include the configurable default +2-minute offset.
- Seven date-specific days of `setAlarmClock` alarms. Stable IDs cancel muted prayers and old schedules. Reschedule on boot, clock/timezone change, package replacement, permission grant, app open and prayer firing. Daily inexact refresh replenishes the horizon; OEM restrictions can delay it. Reopen periodically.
- Foreground alarm audio, alarm category notification, stop button, full-screen intent when permitted, exclusive transient audio focus, 50% alarm volume then restoration. Other apps must respect Android audio focus. DND is not changed automatically and can block alarms if configured to do so.
- Qibla rotation-vector sensor + circular low-pass filter and geomagnetic declination correction; numerical bearing available on phones without a suitable sensor.
- Persisted tasbih and per-day/per-period dhikr counters, referenced morning/evening selections and hadith. Imam al-Shafi'i is not falsely labeled as a canonical hadith collection.
- Opt-in prayer focus (default OFF), transparent accessibility disclosure, package-name-only events with no screen-content retrieval or upload, three-second cooldown. Separate visible foreground timer session counts screen-off intervals using monotonic elapsed time. After ten minutes, prayer question and requested confirmation dialog. Always-accessible emergency exit; phone, system settings and emergency apps excluded. User can disable accessibility. Back exits the focus session. Boot clears an interrupted focus session.

## First run on a real phone

1. Open Settings in the app, select city/GPS and refresh; ensure times match your local mosque and adjust offset if needed.
2. Grant notification permission and **Alarms & reminders** permission. Enable full-screen alarm notifications on Android 14+ if desired.
3. In system Do Not Disturb settings, **allow alarms**. Silent/vibrate media settings are distinct from alarm volume.
4. Remove manufacturer battery/autostart restrictions as appropriate. Force-stop, revoked permissions, powered-off phone, volume policy, competing calls and OEM task killers can prevent alarms. This app cannot bypass Android safeguards.
5. Tap Test Adhan, then Stop. Test with the screen off and DND configured to allow alarms. Check volume restoration.
6. If wanted, consent to focus mode and enable its optional accessibility service. It is not needed for Adhan playback. A persistent notification offers an emergency exit.

## Accuracy and limitations

Aladhan is a third-party service, not a direct authenticated Habous ministry feed. Method 21 and +2 minutes do **not** guarantee official/local-mosque synchronization to the second. The offline model is a solar approximation, not an official fallback timetable. Hijri dates may differ from Moroccan moon-sighting announcements. Display this honestly.

Compilation/unit tests/lint do not constitute physical-device verification of Doze, OEM battery behavior, DND, accessibility or sensors. These need a real phone and the permission matrix above. Ordinary apps cannot implement an inescapable lock or defeat force-stop. This app intentionally does not attempt that.

## Data and distribution

Location is sent over HTTPS to Aladhan to obtain prayer times. Preferences, cached timetables, tasbih and screen-off timer data remain local. No analytics or ad SDK. Accessibility only receives foreground-window package events; no window text/content retrieval and no transmission. Disable the service in Android settings whenever desired.

Bundled audio and photo are copied from the user-provided repository assets; confirm redistribution rights before wider publishing. No access token or private key is embedded. The Android debug keystore used by Actions is for testing only.

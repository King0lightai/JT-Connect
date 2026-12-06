# Connect Companion

An Android app for attending **JobTread Connect 2027** (Jan 12–15, 2027 · Renaissance Dallas Addison).
Plan your sessions, take notes by typing, talking, or snapping a slide, record sessions, collect
the people you meet, and leave with your action items and CEU hours sorted.

**Everything stays on your phone.** No account, no sign-in, no cloud. The app doesn't even
ask for internet permission. Your notes only leave the phone when you share or back them up.

> Unofficial and community-built. Not affiliated with or endorsed by JobTread.

<p>
<img src="docs/screenshots/1-schedule.png" width="24%">
<img src="docs/screenshots/2-session.png" width="24%">
<img src="docs/screenshots/3-note-editor.png" width="24%">
<img src="docs/screenshots/4-plan.png" width="24%">
</p>

## Install (Android)

1. On your phone, open the [**Releases**](../../releases) page and download the latest `ConnectCompanion-…apk`.
2. Open the downloaded file. If Android asks, allow your browser to **install unknown apps**.
3. Open **Connect Companion**. The full schedule is already inside, so it works without signal in the venue.

iPhone isn't supported (Android only).

## What it does

| | |
|---|---|
| **Schedule** | All 4 days, every session, speaker and track. Filter by track, search speakers and companies, and see what's on **now**. |
| **My plan** | Star sessions to build your agenda. Overlap warnings when you double-book a time slot. A reminder pops up 5, 10 or 15 minutes before each starred session. |
| **Notes** | One note per session (or loose notes). Three ways in: **Speak** (on-device dictation at the cursor: say "new bullet", "new paragraph", "scratch that"), **Scan** (photograph a slide and its text drops into the note, read on the phone, photo not kept), and **Record** (audio keeps recording with the screen off, with pause/stop in the notification). |
| **Action items** | Turn any line in a note into a to-do, or add one on a session. They all collect on My plan. |
| **People** | Scan a business card or badge and the name, company, role, phone, email and website fill themselves. Flag people to follow up with, tap to call/email, or push to your phone's contacts. |
| **CEU hours** | Mark sessions attended and track progress toward NARI's 10 hours. Share an attendance report to submit. |
| **Share & back up** | Share all notes as one document, share people as a CSV for Sheets/Excel/CRM, or back everything up (including recordings) to a single file. Restore it on a new phone. |

## Using it for another conference (template)

This repo is a template. The conference lives in one JSON file, not in the code.

- **Without rebuilding:** make a conference pack ([format](docs/CONFERENCE_FORMAT.md)) and load it in the app
  under **More → Load a conference pack**. Share the `.json` with your group and everyone can load it.
- **As your own app:** fork, replace `app/src/main/assets/conference.json`, change `app_name` in
  `app/src/main/res/values/strings.xml`, colors in `ui/theme/Theme.kt`, and `applicationId` in `app/build.gradle.kts`.
- **Refresh the JobTread schedule:** `tools/scrape_jobtread_schedule.py` rebuilds the pack from the public schedule page.

## How it's built

```
conference.json ──▶ ConferenceStore ──┐
                                      ├──▶ AppViewModel ──▶ Compose screens
Room (your data, keyed by session id) ┘          │
  notes · voice · people · actions · picks       └──▶ Reminders (AlarmManager)
On-device only: ML Kit text recognition · Android SpeechRecognizer · MediaRecorder
```

- Kotlin, Jetpack Compose (Material 3), Room, DataStore. minSdk 26 (Android 8).
- The schedule is read-only data in the pack. Everything you create is in Room, keyed by `conferenceId` + `sessionId`,
  so an updated schedule never wipes your notes.
- Dictation, slide scanning and voice recording are ported from the BibleJourney app.

### Build

```bash
./gradlew testDebugUnitTest          # logic tests
./gradlew testDebugUnitTest -Dscreenshots=true   # also renders screens to app/build/screenshots
./gradlew assembleRelease            # APK in app/build/outputs/apk/release/
```

Every push builds an APK in **Actions**. Pushing a tag like `v1.0.0` publishes a Release.

### Signing releases (maintainers, one time)

Android only installs an update when it's signed with the same key as the installed app.
Run `tools/make-release-key.sh`, then add the four values it prints as repository secrets
(**Settings → Secrets and variables → Actions**): `KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Keep `release.jks` and the password safe and out of git.
Without these secrets, releases still build but are signed with a throwaway key.

## Privacy

No internet permission, no analytics, no accounts. Microphone is used only while you Speak or Record.
Camera photos for scanning go to the app's cache and are deleted right after the text is read.
Uninstalling the app deletes your data, so back up first.

Schedule content comes from the public JobTread Connect schedule page and belongs to its owners.

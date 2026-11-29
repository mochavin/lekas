# Lekas

A minimalist to-do app for Android. Add tasks in semi-natural language (English and Indonesian), see them in a home-screen widget, and get reminders on time.

<p align="center">
  <img src="docs/media/demo.gif" width="300" alt="Demo: adding a task in natural language, checking it off, switching views, changing the accent">
</p>

<p align="center"><a href="docs/media/demo.mp4">Full video (MP4)</a></p>

## Screenshots

Every image below is a real screenshot of the debug build running on an Android 14 emulator (Pixel 6) in GitHub Actions ([`screenshots.yml`](.github/workflows/screenshots.yml), driven by [`scripts/screenshots.py`](scripts/screenshots.py)). Tasks are typed into the quick-add field, just like a user would.

| Today | Upcoming | Quick add |
|:---:|:---:|:---:|
| <img src="docs/media/01-today.png" width="250"> | <img src="docs/media/02-upcoming.png" width="250"> | <img src="docs/media/03-quick-add.png" width="250"> |
| Today's tasks, recurring (⟲) and overdue (red) | Grouped by day | `fri` and `19:00` are highlighted and recognized as you type |

| Edit task | Inbox | Completed |
|:---:|:---:|:---:|
| <img src="docs/media/04-edit.png" width="250"> | <img src="docs/media/05-inbox.png" width="250"> | <img src="docs/media/07-done.png" width="250"> |
| Quick dates, time, repeat, reminder | Tasks without a date | History is never auto-deleted |

| Widget | Edit from widget | Settings | Dark mode |
|:---:|:---:|:---:|:---:|
| <img src="docs/media/09-widget.png" width="190"> | <img src="docs/media/10-widget-edit.png" width="190"> | <img src="docs/media/06-settings.png" width="190"> | <img src="docs/media/08-dark.png" width="190"> |
| Tap the title to switch views | Right on the home screen | Theme, text size, accent, language | Follows the system |

To refresh the images: **Actions → Screenshots → Run workflow**, then download the `media` artifact into `docs/media/`.

## Features

- **Natural-language quick add.** Date and time keywords are highlighted as you type.

  | Type | Result |
  |---|---|
  | `buy milk tom` / `besok` | tomorrow |
  | `meeting tod 15:00` / `hari ini jam 3 sore` | today 15:00 |
  | `pay bill fri` / `jumat 19.00` | the coming Friday |
  | `demo next fri` / `jumat depan` | Friday next week |
  | `report 25/12`, `25 des`, `dec 25` | that date |
  | `check email in 2d`, `call in 2h`, `3 jam lagi` | relative to now |
  | `gym every mon 6:30`, `setiap hari`, `tiap hari kerja` | recurring task |
  | `standup every tue & thu`, `olahraga setiap selasa dan kamis` | multi-day weekly recurring task |
  | `pay rent every 25th`, `bayar kost tiap tgl 5` | monthly recurring task on a specific date |
  | `lusa`, `minggu depan`, `next week` | day after tomorrow / next Monday |

- **Views:** Today (including overdue), Upcoming (by day), Inbox (no date), Completed (history).
- **Swipe** right to move to tomorrow, left to delete. Every action can be **undone**.
- **Home-screen widget:** tap the title to switch views, check tasks off in place, edit a task without opening the app, and the + button opens quick add.
- **Reminders** per task (on time up to 1 day before) with *Done* / *Snooze 10 min* actions, plus a **morning summary**.
- **Completed history** is never deleted automatically (configurable from 7 days to 1 year).
- **Theme** light/dark/system, **text size** (applies to the widget too), and an **accent color** picked in Settings.
- **Languages:** English (default) and Indonesian, selectable in Settings on Android 13+.

## Changing or adding an accent color

All accent colors live in one file: [`AccentColor.kt`](app/src/main/java/app/lekas/ui/theme/AccentColor.kt).
Each color has a value for the light and dark theme. Add one line there and the color shows up in Settings, the app, and the widget.

## Build

Every push to `main` is built by GitHub Actions (unit tests + release APK). Download the APK from **Actions → latest run → Artifacts**. Pushing a `v*` tag (e.g. `v0.1.0`) also creates a **Release** with the APK.

The APK is signed with a key stored in the `KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` secrets, so new versions install over old ones.

Local build (requires JDK 17 and the Android SDK):

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Structure

```
app/src/main/java/app/lekas/
  data/        Room (Task, DAO), repository + undo, settings (DataStore)
  domain/      QuickParser (natural language), recurrence, date formatting, list grouping
  ui/          Compose: main screen, quick add, edit, settings, theme
  reminders/   Reminder alarms, notifications, morning summary
  widget/      Home-screen widget (Glance)
app/src/debug/ Debug-only helper used by the screenshot workflow
scripts/       Emulator screenshot script
design/        Interactive HTML mockup
```

Minimum Android 12 (API 31).

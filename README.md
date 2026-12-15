# LifeOutline

An outline-based task manager in the spirit of MyLifeOrganized: organize goals, projects and tasks
in one tree, and LifeOutline works out a ranked To-Do list of next actions.

This repository holds the **Android app** and the **web version**. Both sync through one account
(Supabase), and both keep working offline.

## Install on Android
1. Open the **Releases** page of this repository on your phone (signed in to GitHub).
2. Download **LifeOutline.apk** from the newest release and open it.
3. If Android asks, allow installing apps from your browser or Files app.
4. Open LifeOutline and sign in (or create an account).

Every push to `main` builds a new APK automatically (see the *Actions* tab). Builds are signed with
the same key, so a new APK installs as an update and keeps your data.

## Phone extras
- **Reminder notifications** — task reminders pop up even when the app is closed.
- **Home-screen widget** — long-press the home screen › Widgets › LifeOutline. Shows your top next
  actions; the **+** button opens the Inbox capture box.
- **Share to Inbox** — share text or a link from any app and pick *LifeOutline* to add it to your Inbox.
- **Quick add** — long-press the app icon › *Add task*.

## Database
Tasks are stored in the `lo_items` table of the **Q4 Habits** Supabase project (`agbvbzsdjwiiekzpovfb`).
Row-level security limits every row to the signed-in user who owns it. The project's sign-in accounts
are shared with Q4 Habits; LifeOutline's data stays in its own table.

## How it's built
- `src/app.html` — the LifeOutline app (one page).
- `src/backend.js` — sign-in, sync with Supabase (table `lo_items`, protected by row-level
  security), offline cache and change queue, and the Android extras.
- `src/config.js` — the Supabase project URL and publishable key.
- `scripts/build-web.mjs` — builds `www/` (the web version) from `src/`.
- `android/` — the Capacitor Android project, plus the widget, share and shortcut code in
  `android/app/src/main/java/com/zuzamedia/lifeoutline/`.

Build locally: `npm ci && npm run sync`, then open `android/` in Android Studio.

## Web version
`npm run build:web` creates `www/`. Upload that folder to any static host (Netlify, Cloudflare
Pages, GitHub Pages, your own site) and open `index.html` — it signs in to the same account.

## Repository secrets used by the build
- `LO_KEYSTORE_BASE64` — the signing key, base64-encoded.
- `LO_KEYSTORE_PASSWORD` — its password.
Keep a safe copy of the key: losing it means future builds can't update the installed app.

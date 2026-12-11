# History in a Glimpse

A JavaFX desktop application for exploring history through timelines and animated scenes. Users can save historical records, print pages and reports, and share historical stories.

## Features

- Explore historical timelines and era scenes.
- Save timeline records to an account and retrieve them later.
- Generate and print historical reports.
- Share stories and view them on a map.
- Sign in as a guest or user.
- Load selected scene images, maps, and audio from private Supabase storage.

## Technology

| Part | Technology |
| --- | --- |
| Desktop application | Java 25, JavaFX |
| Backend | Spring Boot, Java 21 or newer |
| Account and saved-record data | Supabase Postgres |
| Personal-story storage | Local H2 database |
| Global-story storage | `src/main/resources/expanded-events.tsv` |
| Scene media | Supabase Storage |

## Run the application

### 1. Open the project

In IntelliJ, open the **project root**—the folder containing the top-level `pom.xml`, `src`, and `animation-backend` folders. Reload the top-level Maven project. If IntelliJ does not show the backend module, add `animation-backend/pom.xml` as a Maven project.

If you downloaded a source ZIP, extract it and open the extracted project root. If you are updating an existing Git checkout, copy the updated files into that checkout and keep its `.git` folder. Do not open `animation-backend` as the project root.

### 2. Configure Supabase

Run [`sql/app_users.sql`](sql/app_users.sql) once in the Supabase SQL Editor. It creates the account and saved-record tables. Running the script again is safe.

In IntelliJ, open **Run → Edit Configurations…**, select **AnimationBackendApplication**, and add `SUPABASE_SECRET_KEY` under **Environment variables**. Use the secret key for this Supabase project. Keep it in the backend run configuration; never put it in the JavaFX app, README, or Git.

### 3. Start the backend

Open `animation-backend/src/main/java/com/historyinaglimpse/animation_backend/AnimationBackendApplication.java` and run `AnimationBackendApplication`. Wait until the Run window says `Started AnimationBackendApplication`. Keep it running.

### 4. Start the desktop app

Select the `Launcher` run configuration and run it. The backend listens at `http://127.0.0.1:8080` by default.

## Saved history and accounts

Saved records are attached automatically to the account currently signed in; users do not enter a username when saving. Sign in with a user account to save records and generate personalized reports. Guest accounts can explore the timeline but cannot save records.

If saved records are unavailable, check that `sql/app_users.sql` has been run and that the backend has `SUPABASE_SECRET_KEY` configured. The app shows a general message; technical setup details belong in the backend configuration.

Accounts and saved records are stored in Supabase. Choose **Personal** when writing a story to keep it in the backend's local H2 database at `~/history-in-a-glimpse-stories.mv.db`; only its author can see it. Choose **Global timeline** to append it to `src/main/resources/expanded-events.tsv`, where everyone can browse it. Both choices add the dated story to timeline search and the event library. Global story pictures are kept in the backend's H2 database, while the story text and metadata are stored in the TSV. Set `history.global-events-file` to override the TSV path if the backend process does not have write access to the project resources. Restarting the backend signs users out.

## Supabase scene media

Keep the `animation-assets` storage bucket private. These scene folders are stored directly inside the bucket:

| Folder | Files |
| --- | --- |
| `sumerian-urban` | `background.png`, `actors.png`, `ambience.mp3` (or existing `ambience.wav`) |
| `egypt-old-kingdom` | `background.png`, `actors.png`, `map.png`, `ambience.mp3` (or existing `ambience.wav`) |
| `indus-valley` | `background.png`, `actors.png`, `map.png`, `ambience.mp3` (or existing `ambience.wav`) |
| `akkadian-empire` | `background.png`, `actors.png`, `map.png`, `ambience.mp3` (or existing `ambience.wav`) |
| `egypt-middle-kingdom` | `background.png`, `actors.png`, `map.png`, `ambience.mp3` (or existing `ambience.wav`) |

Stone Age and Early Farming use `stone-age/stone-age-birds.mp3` and `early-farming/farming-ambience.mp3`. For migrated scenes, the backend prefers `ambience.mp3` and uses `ambience.wav` as a fallback. Keep filenames and folder names unchanged.

## Optional Google sign-in

Google sign-in is hidden unless the backend is configured. Create a Desktop OAuth client in Google Cloud, then add `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` to the **AnimationBackendApplication** environment variables. Keep both values out of Git.

## Developer reference

The backend provides account, profile, historical-record, saved-selection, story, and scene-media APIs under `/api`. The desktop client uses `ApiClient` for requests and `Session.async(...)` for background work so the JavaFX window remains responsive.

See `docs/` for artwork credits, map sources, dates, and history-editing guidance.

##YouTube video link
https://youtu.be/mCqGlCnvI68

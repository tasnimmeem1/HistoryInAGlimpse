# History in a Glimpse

JavaFX desktop history explorer with a Spring Boot backend and private Supabase media storage.

## Open and run

1. Extract this ZIP into a NEW folder. Open its **HistoryInAGlimpse** folder in IntelliJ. Do not paste this whole project inside the old animation-backend folder.
2. Reload the root pom.xml. Link animation-backend/pom.xml as a Maven project if IntelliJ does not show it.
3. Use your JDK 25 (backend requires Java 21 or newer).
4. Open `animation-backend/src/main/java/com/historyinaglimpse/animation_backend/AnimationBackendApplication`, click the green play button next to the class name, and choose **Run 'AnimationBackendApplication'**. It stops with "SUPABASE_SECRET_KEY is missing" the first time. That is expected.
5. Open **Run > Edit Configurations…**, pick **AnimationBackendApplication**, and in **Environment variables** enter `SUPABASE_SECRET_KEY=` followed by the Supabase secret key. If the box is not shown, click **Modify options > Environment variables**. Do this once. IntelliJ keeps it in the `.idea` folder, which git ignores, so the key never goes to GitHub. Ask the team for the key.
6. Run **AnimationBackendApplication** again. Wait for `Started AnimationBackendApplication` in the Run window, and keep it running.
7. Pick **Launcher** and run it.

The backend listens on http://127.0.0.1:8080. Change the desktop backend address with JVM option `-Dhistory.animation.backend=http://127.0.0.1:8080` only if necessary.

## Cloud scenes

Stone Age, Early Farming, Sumerian urban period, Old Kingdom, Indus Valley, Akkadian Empire, and Middle Kingdom download images through the backend. The four supplied ancient maps load through the backend too. These files are intentionally absent from the Java project. No upload-assets folder is included.

Keep the **animation-assets** bucket private. For the five new era folders, use:

| Folder | Expected files |
| --- | --- |
| sumerian-urban | background.png, actors.png, ambience.mp3 (or original ambience.wav) |
| egypt-old-kingdom | background.png, actors.png, map.png, ambience.mp3 (or original ambience.wav) |
| indus-valley | background.png, actors.png, map.png, ambience.mp3 (or original ambience.wav) |
| akkadian-empire | background.png, actors.png, map.png, ambience.mp3 (or original ambience.wav) |
| egypt-middle-kingdom | background.png, actors.png, map.png, ambience.mp3 (or original ambience.wav) |

The folders sit directly inside the bucket, beside stone-age and early-farming. Keep the exact spelling, including **middle** and **sumerian**.

Early Farming uses early-farming/farming-ambience.mp3. Stone Age keeps stone-age/stone-age-birds.mp3.

The new audio endpoint prefers ambience.mp3 for the original database ambience.wav setting. It falls back to WAV only if the MP3 is missing. Do not rename an MP3 extension to WAV. Sound loops and volume controls remain available; narration is optional through Description.

## Database setup


No private media or historical scene data is deleted from Supabase by this project cleanup. The backend uses metadata in public.animation_scenes and private object paths.

Example backend checks:
- http://localhost:8080/api/era-scenes/sumerian-urban (JSON)
- http://localhost:8080/api/era-scenes/sumerian-urban/background (PNG)
- http://localhost:8080/api/era-scenes/sumerian-urban/audio (your audio)
- http://localhost:8080/api/era-scenes/egypt-old-kingdom/map (PNG)

## What remains local

The timeline layout and history TSV files are still used locally; the separate history-database work has not replaced them. Shared illustration atlases, Phoenician animation layers, Persian/Roman maps, and sounds for other scenes are also still in use. They are kept so those parts continue working. Moving all remaining media to cloud storage would require a separate migration.

## Repair and validation

See docs/CLEANUP.md for changes and checks. See docs for artwork credits, map sources, dates, and history editing guidance.

The ZIP is a clean source export. Repository history, repository backup ZIPs, IDE caches and compiled target folders are omitted. Your original project is not changed by extracting this download; keep it until this copy works on your computer.

## Cloud content and cleanup
Historical media live in the private Supabase animation-assets bucket. Royal Society and Newton background prose is in animation_scenes.settings.history. Their timeline labels remain in the small chart resources. JavaFX classes remain required to render and animate the content.

Setup SQL is retained outside the source project with the update package. The app does not read SQL scripts at runtime. Obsolete local harbor artwork, the old harbor renderer/audio, and superseded Rome/Persia map images have been removed. Other local atlases, sounds and map geography are still used by entries not yet migrated.

## Accounts and navigation

The app opens on the splash screen, then the login screen. People can log in, create an account, or continue as a guest. After that the main menu lists every feature, and each feature is locked to a minimum role:

| Role | Who | Can use |
| --- | --- | --- |
| GUEST | not logged in | timeline |
| USER | anyone who registers | timeline, shared stories, saved history and reports |
| ADMIN | promoted by another admin, or in the database for the first one | everything, plus Manage accounts |

Database setup: run `sql/app_users.sql` in the Supabase SQL editor. Running it again is safe, and it upgrades a table made by an older copy of the script. This creates the account and saved-selections tables. Shared stories use a local H2 database managed by the backend, stored in the user's home folder as `history-in-a-glimpse-stories.mv.db`; Spring initializes its schema automatically. This database is local to the backend machine and is not shared across separate backend installations. To make an admin, register normally, then run `update public.app_users set role = 'ADMIN' where username = '...';`.

Signed-in users can share stories with a title, body, historical date/time, optional comma-separated tags, an optional place and latitude/longitude map pin, and a PNG, JPEG, or GIF image (up to 5 MB) from **Shared stories**. Everyone signed in to the same backend can read the shared list and story map; authors can edit or delete only their own submissions and replace their uploaded images.

The backend exposes the public timeline catalog at `GET /api/historical-records` and `GET /api/historical-records/{id}`. Contributions are available at `/api/contributions` (the `/api/stories` routes remain as aliases), and the signed-in profile can be read or updated at `/api/profiles/me` (the `/api/auth/me` routes remain supported). Saved timeline selections are account-specific at `GET`, `POST`, and `DELETE /api/saved-selections`. The **Saved history & reports** screen searches the server catalog and syncs bookmarks to Supabase.

Backend endpoints (all JSON):
- `POST /api/auth/register` with `{"username", "displayName", "password"}`
- `POST /api/auth/login` with `{"username", "password"}`, returns `{"token", "user"}`
- `POST /api/auth/logout` and `GET /api/auth/me`, both with `Authorization: Bearer <token>`
- `PUT /api/auth/me` with `{"displayName"}`, and `PUT /api/auth/me/password` with `{"currentPassword", "newPassword"}`
- Admins only: `GET /api/admin/users`, and `PUT /api/admin/users/{username}/role` with `{"role": "USER" | "ADMIN"}`. Admins cannot change their own role, so there is always at least one admin.

- `GET /api/auth/google` returns `{"enabled", "clientId"}`, and `POST /api/auth/google` with `{"code", "codeVerifier", "redirectUri"}` returns `{"token", "user"}` (used by the Continue with Google button)

Logins are kept in the backend's memory, so restarting the backend logs everyone out.

If you can't log in or register, read the message on the login form:
- *Cannot reach the server*: start **AnimationBackendApplication** first and wait for "Started AnimationBackendApplication". Each of us runs our own backend.
- *Supabase refused the backend's key*: check `SUPABASE_SECRET_KEY` in the Environment variables of the **AnimationBackendApplication** run configuration.
- *The account table is missing* or *out of date*: run `sql/app_users.sql` in the Supabase SQL editor.
- *Saving or loading saved history fails*: run `sql/app_users.sql` in the Supabase SQL editor, confirm `SUPABASE_SECRET_KEY` is set for **AnimationBackendApplication**, and restart that backend. The updated error message identifies whether Supabase rejected the key, could not find `saved_selections`, or could not be reached. Do not put the key in the JavaFX app or commit it to Git.
- *Wrong username or password*: accounts are shared through Supabase, so register once and use the same login on every computer.

### Google sign-in

People can also log in with their Google account. The first time, the backend makes an account with a username taken from their email (for example `grace_hopper`). They can add a password later in My account to log in with their username too. The Continue with Google button only shows when the backend has a Google client id, so the app works the same without it.

To turn it on (one person does this once for the team):
1. In the [Google Cloud console](https://console.cloud.google.com/), create a project, then open **APIs & Services > OAuth consent screen**, choose **External**, fill in the app name and your email, and add teammates as test users.
2. Open **Credentials > Create credentials > OAuth client ID** and choose **Desktop app**. Copy the client id and client secret.
3. Add `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` to the Environment variables of the **AnimationBackendApplication** run configuration, next to the Supabase key (separate them with `;`). Do not commit them.

The desktop app opens Google's page in the browser and receives the result on a one-off local address, the usual way desktop apps sign in with Google (OAuth with PKCE). The backend trades the result for the user's Google identity and checks it was issued to this app.

### Adding your screen

1. Build your screen as any JavaFX `Node`.
2. In `HistoryInAGlimpseApplication.registerFeatures()`, replace your placeholder:
   `navigator.addScreen("stories", "Shared stories", "Short description", Role.USER, StoryListView::new);`
   Your screen gets the shared toolbar with a Main menu button.
3. Call the backend with `ApiClient.get(...)` and `ApiClient.post(...)`. They add the logged-in user's token for you. Run the calls through `Session.async(...)` so the window doesn't freeze.
4. On the backend, protect an endpoint by taking the `Authorization` header and calling `authService.requireRole(header, Role.USER)`.
5. Style with the classes in `chart.css` (`form-card`, `form-title`, `primary-button`, and others). The colors are defined once at the top of that file.

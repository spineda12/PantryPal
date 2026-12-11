# PantryPal

A pantry tracker app: add the food you have, mark favorites, see what's running low, and get recipe ideas based on what's in stock.

Originally built by Group 15 for CST 438 (Software Engineering) at CSU Monterey Bay. This is a continued personal version.

- `backend/` is a Spring Boot (Java 21) REST API with a MariaDB/MySQL database.
- `frontend/` is an Expo (React Native) app that runs on web, iOS and Android.
- Recipes come from [TheMealDB](https://www.themealdb.com/), a free API with no key needed.

## Running it locally

You need Java 21 (JDK), Node.js 22.23.2 (pinned in `frontend/.nvmrc`), and MariaDB or MySQL installed.

### 1. Create the database

Open your MariaDB/MySQL client and run:

```sql
CREATE DATABASE pantrypal;
```

You don't need to create any tables. The backend creates them automatically the first time it starts.

### 2. Start the backend

The backend reads its database settings from environment variables. Defaults are `localhost:3306/pantrypal`, user `root`, empty password, so if that matches your setup you can skip setting them.

macOS / Linux:

```bash
cd backend
export DB_PASSWORD=your-db-password
./gradlew bootRun
```

Windows (PowerShell):

```powershell
cd backend
$env:DB_PASSWORD="your-db-password"
.\gradlew.bat bootRun
```

It's running when you see `Started PantrypalApplication`. Check by opening http://localhost:8080/hello in a browser.

See `backend/.env.example` for every setting.

### 3. Start the app

```bash
cd frontend
nvm use
npm ci
cp .env.example .env
npx expo start
```

Press `w` to open it in your browser. That's the easiest way to test.

To use a real phone with Expo Go, your phone can't reach `localhost` on your computer. Change `EXPO_PUBLIC_API_URL` in `frontend/.env` to your computer's local IP, like `http://192.168.1.25:8080`, make sure both are on the same Wi-Fi, and restart Expo. For the Android emulator, use `http://10.0.2.2:8080`.

## Running the tests

```bash
cd backend
./gradlew test
```

The tests use their own in-memory database and fake Google settings, so they don't need MySQL, your `.env` file, or the backend to be running, and they never touch your real data. They check sign up and log in, that every request needs a valid token, that users can only see and change their own pantry, that shared foods can't be changed or deleted, that deleting an account removes its pantry, and Google login (without contacting Google). If a test fails, the report is in `backend/build/reports/tests/test/index.html`.

## API overview

Only sign up, log in and `/hello` are public. Every other request needs the token from log in, sent as a header: `Authorization: Bearer <token>`. Tokens last 7 days. The app does this for you in `authFetch` (`frontend/constants/api.js`).

| Endpoint | What it does |
| --- | --- |
| `POST /api/auth/register` | Create an account (`name`, `username`, `password`) |
| `POST /api/auth/login` | Log in; returns `{ token, userId, username }` |
| `GET /api/auth/me` | The logged-in user's profile |
| `GET/POST /items`, `GET /items/{id}` | The shared list of foods (name, category, image URL). Anyone logged in can add and read foods; nobody can change or delete them, since every pantry uses them. |
| `GET /userItems`, `GET /userItems/user/{userId}` | Everything in your pantry (another user's id returns 403) |
| `POST /userItems`, `GET/PATCH/PUT/DELETE /userItems/{id}` | Your copy of an item: `quantity`, `unit`, `expirationDate`, `isFavorite`. Only your own items. |

## Changes from the class version

- Moved all passwords and secrets out of the code and into environment variables.
- Fixed restock +/− not saving (the backend's PATCH ignored `quantity`).
- Fixed favorites: the app sent `is_favorite` but the backend expected `isFavorite`, which caused every toggle to unfavorite.
- The Home screen now shows which items are favorited.
- The Favorites screen sent the wrong id when un-favoriting.
- The add-item form now has a quantity field (default 1), so new items show up in Recipes.
- Login now stores the user id correctly and shows error messages; Sign Up shows errors like "User already exists."
- Replaced the hardcoded Heroku URL with one setting (`EXPO_PUBLIC_API_URL`).
- Switched from Java 23 to Java 21 (the long-term support version).
- Removed Heroku files, leftover Supabase code, and the old Google login that used the class OAuth app.

## Production configuration

Set these variables on the **backend host** before starting the container:

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `FRONTEND_URL` | Your web app origin, e.g. `https://pantry.example.com`, without a trailing slash |
| `DB_URL` | The hosted MariaDB/MySQL JDBC URL, e.g. `jdbc:mariadb://db.example.com:3306/pantrypal` |
| `DB_USERNAME` and `DB_PASSWORD` | Credentials for the app's database user |
| `JWT_SECRET` | A unique secret generated with `openssl rand -base64 48` |

Store the database password and JWT secret in the backend host's secret settings.
The production profile requires an HTTPS frontend origin and allows browser API
requests from that origin. Local Expo development can still use localhost.

Set these variables on the **frontend build host** before running
`npx expo export --platform web`:

| Variable | Value |
| --- | --- |
| `EXPO_PUBLIC_API_URL` | Your public HTTPS backend URL, e.g. `https://api.example.com`, without a trailing slash |
| `EXPO_PUBLIC_GOOGLE_LOGIN_ENABLED` | `true` to show the Google button (needs the backend's `google` profile, see below), otherwise `false` |

Expo embeds these values in the web bundle. Rebuild the frontend if its API
URL or the Google setting changes.

Use `frontend` as the build root and Node 22.23.2 as the build runtime.
Install and build with `npm ci && npx expo export --platform web`.
Publish the generated `dist` directory. The checked-in npm lockfile pins the
dependencies used by `npm ci`.

## Google login

The backend starts with username and password sign-in only. To add Google
sign-in on web:

1. In Google Cloud Console, create a Web application OAuth client and add the
   authorized redirect URI `<backend URL>/login/oauth2/code/google`, e.g.
   `http://localhost:8080/login/oauth2/code/google` locally or your public
   HTTPS backend address in production.
2. On the backend, set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`, and add
   the `google` profile: `SPRING_PROFILES_ACTIVE=google` locally, or
   `prod,google` in production (keep `prod`).
3. On the frontend, set `EXPO_PUBLIC_GOOGLE_LOGIN_ENABLED=true` (in
   `frontend/.env` locally, or `netlify.toml` for the live site) and rebuild.

How it finishes: after Google says yes, the backend sends the browser to the
app's `/oauthcallback` page with a one-time code that expires after a minute.
The page trades the code for a login token with `POST /api/auth/google/exchange`,
so the token never appears in an address (where browser history or logs could
keep it). The codes are kept in the backend's memory, which works for one
backend instance; move them to the database if you ever run several.

In production, the backend trusts the host's `X-Forwarded-*` headers
(`server.forward-headers-strategy=framework`) so the address it gives Google
starts with `https://`, matching the one registered in Google Cloud Console.

## Ideas for what's next

- Use `unit` and `expirationDate` in the app, and warn about food that's about to expire.
- Deploy: the backend has a Dockerfile, so it can run on hosts like Render, Railway or Fly.io, with a hosted MySQL/MariaDB database.

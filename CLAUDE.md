# OML event check-in — backend API + staff app

Registration API and door check-in app for Oradea Music Lab events. See `../CLAUDE.md` for the
whole OML workspace; the public website (which calls this API) is in `~/OML/APP/oradea-music-lab`.

## Layout
| Path | What |
|---|---|
| `backend/` | Spring Boot 4 (Java 21, Maven, Lombok), PostgreSQL via JPA (`ddl-auto=update`, no migrations). Package `com.event.backend`. |
| `frontend/` | React 19 + Vite + axios, `HashRouter`. The same web app is the staff dashboard **and** the Android app (Capacitor 8, `com.event.checkin`, "Event Check-In"). UI is in English. |
| `frontend/android/` | Capacitor Android project (committed). |
| `.github/workflows/android-build.yml` | On every push to `main`: build web app → `cap sync` → `assembleDebug` → artifact **app-debug**. |
| `render.yaml` | Render: Docker web service `event-backend` + free Postgres `event-db`. |
| `docker-compose.yml`, `start.sh` | Local dev: Postgres container + backend + frontend. |

## Backend API (`backend/src/main/java/com/event/backend/`)
- Public: `GET /api/attendees/ping`, `POST /api/attendees` (register; generates `qrToken`, emails a
  QR ticket via `EmailService`; the QR PNG is rendered locally with ZXing in `QrCodeGenerator`),
  `POST /api/consent` (website cookie-consent log, `ConsentController`; strictly validated, no IP
  stored; `GET /api/consent/{consentId}` is admin-only; `ConsentRetentionJob` deletes rows > 3 years),
  `POST /api/stripe/webhook` (Stripe signature-verified;
  `checkout.session.completed` → `hasPaid = true`, matched by `client_reference_id`).
- Admin (header `x-admin-token`, enforced by `AdminAuthInterceptor`): list, `scan/{qrToken}`
  (check-in, 409 if already scanned), edit, mark paid, delete one, delete all.
- `Attendee` fields: fullName, age, email, referralSource, dietaryRestrictions, mediaConsent,
  isOver18, hasParentalConsent, hasPaid, hasCheckedIn, qrToken, timestamp.
- CORS allowlist in `WebConfig.java` (oradeamusiclab.org, www, oml-website.onrender.com).
- Secrets come only from env vars (`ADMIN_TOKEN`, `SPRING_MAIL_*`, `STRIPE_*`, `DB_*`); locally
  from a gitignored root `.env` (see `backend/.env.example`). Old secrets exist in git history.
- Render free tier sleeps: first request can take ~50 s (the app shows "Server is starting").

## Staff app pages (`frontend/src/pages/`)
Dashboard · ScannerView (`html5-qrcode`) · RegisterView (manual registration) · AttendeesListView
(edit/delete, **Export PDF**, Delete All behind a code) · AttendeeDetailsView · LogsView (in-app
network log). The admin token is baked into the build from `VITE_ADMIN_TOKEN` (GitHub secret in CI).

### PDF export — `frontend/src/lib/exportAttendeesPdf.js`
jsPDF + jspdf-autotable, lazy-loaded. Embeds a Noto Sans subset (`src/assets/fonts/`, OFL) because
built-in PDF fonts can't render ă/ș/ț. Exports all attendees in the DB, all fields except `id`
and `qrToken` (the QR token is effectively a ticket). On Android: `@capacitor/filesystem` writes to
cache → `@capacitor/share` opens the share sheet; in a browser it downloads.

## Android build gotchas (both caused real failures)
- `minSdkVersion` must be ≥ 24 (`frontend/android/variables.gradle`) — Capacitor 8 plugins need it.
- `frontend/android/app/build.gradle` force-pins the Kotlin stdlib (to avoid duplicate jdk7/jdk8
  classes). It must be ≥ the Kotlin version plugins are compiled with — currently **2.2.20**.
  With 1.8.22 the app crashed on export (`NoClassDefFoundError: …SpillingKt`).
- After adding a Capacitor plugin: `npx cap sync android` and commit the changed gradle files.
- There is no Android SDK on the dev machine — APKs are only built by GitHub Actions.

## Shipping an update to the phone
1. Push to `main` → watch `gh run watch` (≈2.5 min).
2. `gh run download <run-id> -R tudasha/event-checkin-app -n app-debug` (into `~/Downloads/event-checkin-apk/`).
3. Phone on USB: `adb uninstall com.event.checkin && adb install app-debug.apk`.
   Uninstall is required each time: CI signs with a fresh debug key per run
   (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Data lives on the server, nothing is lost.
   Possible improvement: a fixed signing key stored as a GitHub secret.
4. Crashes: `adb logcat -b crash -d | tail -60`.

## Tests
`backend/` tests need a Postgres: e.g. `docker run -d --rm --name oml-test-db -e POSTGRES_USER=eventuser -e POSTGRES_PASSWORD=eventpassword -e POSTGRES_DB=eventdb -p 5440:5432 postgres:15-alpine`, then
`SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5440/eventdb SPRING_DATASOURCE_USERNAME=eventuser SPRING_DATASOURCE_PASSWORD=eventpassword SPRING_MAIL_USERNAME=x SPRING_MAIL_PASSWORD=x ADMIN_TOKEN=test ./mvnw test`.

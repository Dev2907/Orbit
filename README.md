# Orbit

Orbit is a calendar and task management app for organizing events, deadlines, and the work connected to them. It is being built as a responsive web application with Angular, Spring Boot, and PostgreSQL.

The project is developed in small feature slices. The current foundation includes the frontend and backend projects, a local PostgreSQL setup, and one initial schema definition. Since Orbit has not been released, schema changes are folded into this initial definition rather than maintained as incremental migrations. The task, event, calendar, and reminder workflows are still being built.

## Planned features

- Calendar and daily agenda views for events and task deadlines
- Tasks with descriptions, links, Obsidian note links, deadlines, reminders, priorities, tags, and completion state
- Events with all-day or timed schedules, details, links, reminders, tags, and related tasks
- Deadline notifications
- Later: shared calendars, message capture, and AI assisted task creation and schedule questions

## Technology

- **Frontend:** Angular 22, TypeScript, Tailwind CSS
- **Backend:** Java 25, Spring Boot 4
- **Database:** PostgreSQL 18, with one initial Flyway schema definition and Hibernate schema validation

## Repository layout

```text
Backend/    Spring Boot application and initial database schema
Database/   PostgreSQL Docker Compose configuration
Frontend/   Angular application
```

## Run locally

Prerequisites: Docker Compose, Java 25, Node.js and npm.

### 1. Start PostgreSQL

From the repository root:

```bash
docker compose -f Database/compose.yaml up -d
```

The database is exposed on `127.0.0.1:5432`. The compose file provides local development defaults; set `POSTGRES_DB`, `POSTGRES_USER`, and `POSTGRES_PASSWORD` in the environment to override them.

### 2. Configure authentication and start the backend

In a second terminal, generate a local signing key and start Spring Boot:

```bash
export ORBIT_JWT_SECRET="$(openssl rand -base64 32)"
cd Backend
./mvnw spring-boot:run
```

Keep the generated value in this terminal when restarting the backend; changing it invalidates existing access tokens. Do not commit the key. Production must set `ORBIT_REFRESH_COOKIE_SECURE=true` and set `ORBIT_ALLOWED_ORIGINS` to the exact frontend origin(s).

Flyway applies the initial schema definition when the backend starts. Until the first release, update `Backend/src/main/resources/db/migration/V1__create_core_schema.sql` directly to reflect schema changes. Hibernate validates the schema. The backend's current database connection settings are in `Backend/src/main/resources/application.properties`.

### 3. Start the frontend

In another terminal:

```bash
cd Frontend
npm install
npm start
```

Angular serves the frontend at `http://localhost:4200` by default.

## Tests

Run these commands from the repository root; you do not need to change into either project folder.

Test files are kept with their respective projects:

- **Frontend:** `Frontend/src/test/` (`*.spec.ts`), using Angular's Vitest setup.
- **Backend:** `Backend/src/test/java/`, using JUnit and Spring Boot's test support. Backend tests need PostgreSQL running with the settings in `Backend/src/main/resources/application.properties`.

Run only the frontend tests:

```bash
npm --prefix Frontend test -- --watch=false
```

Run only the backend tests:

```bash
./Backend/mvnw -f Backend/pom.xml test
```

Run both suites in sequence:

```bash
npm --prefix Frontend test -- --watch=false && ./Backend/mvnw -f Backend/pom.xml test
```

## Development status

Orbit is an active learning and development project. Signup, password authentication, JWT access tokens, rotating refresh tokens, and stateless API authorization are implemented in the backend. The Angular sign-in page is not connected to these endpoints yet. Task, event, calendar, and reminder workflows are still being implemented.

## Authentication API

- `POST /api/auth/signup` creates an account.
- `POST /api/auth/login` accepts `{ "identifier": "email-or-username", "password": "..." }`, returns a short-lived access token, and sets a 30-day refresh token in an HttpOnly, SameSite=Strict cookie.
- `POST /api/auth/refresh` rotates the refresh token cookie and returns a new access token.
- `POST /api/auth/logout` requires a valid access token and deletes the current active refresh token.
- `GET /api/auth/me` requires a valid access token and returns the current user's public details.

Send the access token on protected API requests as `Authorization: Bearer <accessToken>`. Spring Security validates the signature, issuer, audience, and expiry for every protected request. Only active refresh tokens are stored, as SHA-256 hashes. Refresh deletes the old token before issuing its replacement; a replayed or expired token is rejected and the user must sign in again. Expired rows are cleaned up hourly. The JWT signing key is read from `ORBIT_JWT_SECRET`, and the browser refresh cookie is Secure only when `ORBIT_REFRESH_COOKIE_SECURE=true`.

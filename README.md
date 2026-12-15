# Orbit

Orbit is a calendar and task management app for organizing events, deadlines, and the work connected to them. It is being built as a responsive web application with Angular, Spring Boot, and PostgreSQL.

The project is developed in small feature slices. The current foundation includes the frontend and backend projects, a local PostgreSQL setup, and a Flyway migration for Orbit's initial relational schema. The task, event, calendar, and reminder workflows are still being built.

## Planned features

- Calendar and daily agenda views for events and task deadlines
- Tasks with descriptions, links, Obsidian note links, deadlines, reminders, priorities, tags, and completion state
- Events with all-day or timed schedules, details, links, reminders, tags, and related tasks
- Deadline notifications
- Later: shared calendars, message capture, and AI assisted task creation and schedule questions

## Technology

- **Frontend:** Angular 22, TypeScript, Tailwind CSS
- **Backend:** Java 25, Spring Boot 4
- **Database:** PostgreSQL 18, with Flyway migrations and Hibernate schema validation

## Repository layout

```text
Backend/    Spring Boot application and database migrations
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

### 2. Start the backend

In a second terminal:

```bash
cd Backend
./mvnw spring-boot:run
```

Flyway applies the database migrations when the backend starts. Hibernate validates the schema. The backend's current database connection settings are in `Backend/src/main/resources/application.properties`.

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

Orbit is an active learning and development project. The initial database schema is in `Backend/src/main/resources/db/migration/`. UI screens, API workflows, authentication, reminders, and the remaining roadmap features will be implemented incrementally.

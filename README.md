# DeadlineX — Intelligent Student Deadline Manager

DeadlineX is a full-stack academic task and study schedule manager built with a **Java 21+ Spring Boot** backend, **MySQL** persistence, and a **Vanilla HTML5 / CSS3 / JavaScript** frontend.

## Key Features

- **Authentication & Authorization**: Student registration and login with BCrypt password hashing and stateless JWT authentication. Each student only accesses their own tasks, schedules, study sessions, and notifications.
- **Intelligent Task Priority Engine (Java)**: Calculates a 0–100 priority score using:
  - `Priority Score = (Urgency × 0.50) + (Difficulty × 0.20) + (Time Requirement × 0.30)`
  - Overdue tasks are automatically classified as `CRITICAL`.
  - Completed tasks are excluded from pending recommendations.
- **Smart Study Planner (Java)**: Distributes pending tasks into daily and weekly study blocks based on priority, deadlines, and configured daily study availability without overlapping sessions. Reports unallocated tasks and insufficient-time warnings, and supports manual rescheduling.
- **Interactive Calendar**: FullCalendar month, week, and day views color-coded by priority/status (Red = Critical, Orange = High, Blue = Medium, Green = Completed, Purple = Study Session).
- **Automated Notifications**: Spring `@Scheduled` reminder engine generating 3-day, 1-day, 1-hour, and overdue alerts without duplicates.
- **Study Session Timer & Analytics**: Start, pause, resume, and stop study sessions linked to tasks, with Chart.js visualizations for weekly productivity, subject distribution, and estimated vs. actual study time.
- **Dark & Light Themes**: Accessible dark navy/purple default theme and high-contrast light mode.

## Technology Stack

- **Backend**: Java 21+, Spring Boot 3.4.3 (Spring Web, Spring Data JPA, Spring Security, Bean Validation, Spring Scheduler), Hibernate, JJWT
- **Database**: MySQL 8.x (H2 in-memory database used for automated JUnit tests)
- **Frontend**: HTML5, CSS3, Vanilla JavaScript, Chart.js, FullCalendar, Lucide Icons
- **Build & Testing**: Apache Maven 3.9+, JUnit 5, Mockito, Spring MockMvc

## Prerequisites

- **Java JDK 21 or later** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **MySQL Server 8.x**

## MySQL Database Setup

1. Start your MySQL Server on port `3306`.
2. Create the database (or let Hibernate create it via `createDatabaseIfNotExist=true`):
   ```sql
   CREATE DATABASE IF NOT EXISTS deadlinex;
   ```
3. Copy `backend/src/main/resources/application.properties.example` to `backend/src/main/resources/application.properties` and set your MySQL username, password, and a strong JWT secret (or pass them as environment variables `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`).

## Running the Application

### Start Backend (and serve Frontend)
Spring Boot is configured to serve the `frontend/` directory directly at `http://localhost:8080`:

```powershell
cd backend
mvn spring-boot:run
```

Then open **http://localhost:8080/index.html** in your browser.

### Optional: Separate Frontend Static Server
If you prefer serving `frontend/` on another port (e.g., VS Code Live Server on port `5500`), CORS is pre-configured for `http://localhost:5500` and `http://127.0.0.1:5500`.

## Running Tests

Run all unit and integration tests (uses H2 in-memory database in MySQL compatibility mode):

```powershell
cd backend
mvn test
```

## REST API Reference

| Module | Method & Endpoint | Description |
| :--- | :--- | :--- |
| Auth | `POST /api/auth/register` | Register a new student account |
| Auth | `POST /api/auth/login` | Authenticate and receive JWT |
| Auth | `GET /api/auth/me`, `PUT /api/auth/me` | Get or update student profile |
| Tasks | `GET /api/tasks` | Search, filter, and sort tasks |
| Tasks | `POST /api/tasks` | Create a task and compute priority |
| Tasks | `PUT /api/tasks/{id}` | Update a task and recalculate priority |
| Tasks | `PATCH /api/tasks/{id}/complete` | Mark task as completed |
| Tasks | `DELETE /api/tasks/{id}` | Delete a task |
| Tasks | `GET /api/tasks/priority` | List pending tasks sorted by priority |
| Dashboard | `GET /api/dashboard` | Aggregated dashboard stats & charts |
| Planner | `POST /api/planner/generate` | Generate today/weekly study timetable |
| Planner | `GET /api/planner` | Fetch current study schedule |
| Planner | `PUT /api/planner/{id}` | Manually reschedule a study session |
| Planner | `GET / PUT /api/planner/availability` | Get or update weekly study windows |
| Calendar | `GET /api/calendar` | Fetch color-coded deadlines & sessions |
| Notifications | `GET /api/notifications` | List notifications |
| Notifications | `PATCH /api/notifications/{id}/read` | Mark notification as read |
| Analytics | `GET /api/analytics` | Productivity & subject analytics |
| Sessions | `POST /api/sessions/start` | Start a study timer session |
| Sessions | `PATCH /api/sessions/{id}/pause` | Pause active session |
| Sessions | `PATCH /api/sessions/{id}/resume` | Resume paused session |
| Sessions | `PATCH /api/sessions/{id}/stop` | Stop and save session duration |

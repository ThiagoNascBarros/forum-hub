# Forum Hub

REST API for a course discussion forum: students open topics and reply to them, instructors and moderators manage the discussion, and administrators manage roles and accounts. Built with Spring Boot 3.3, Spring Security (stateless JWT), Spring Data JPA, Flyway and MySQL.

## Bounded contexts

The code is organised by bounded context under `br.com.forumhub`:

| Context    | Responsibility                                                        |
|------------|-----------------------------------------------------------------------|
| `course`   | Courses and their categories (read-only in the API)                  |
| `forum`    | Topics, replies, topic status (`UNANSWERED`, `ANSWERED`, `SOLVED`) and topic search |
| `identity` | Users, roles, registration, e-mail verification, login (local and GitHub), JWT tokens, permissions |
| `shared`   | Cross-cutting pieces such as `BusinessRuleException` and the global error handler |

## Layers

Each context is split into layers, one package per layer:

- `domain`: entities (JPA annotations included), value types, repository interfaces and domain rules.
- `application`: services that orchestrate use cases, command objects, and interfaces for outside services (e.g. `TokenService`, `VerificationMailer`).
- `infrastructure`: implementations of the application's interfaces and technical concerns (Spring Security configuration, JWT, SMTP, JPA specifications).
- `web`: REST controllers, request and response objects.

### Dependency rule

```
web  ->  application  ->  domain  <-  infrastructure
```

- `domain` does not depend on `application`, `web` or `infrastructure`.
- `application` does not depend on `web` or `infrastructure`.
- `infrastructure` does not depend on `web`.

These rules are enforced by `src/test/java/br/com/forumhub/architecture/ArchitectureTest.java` (ArchUnit) and run with the rest of the test suite.

## Routes and access

Roles form a hierarchy: `ADMIN` > `MODERATOR` > `INSTRUCTOR` and `STUDENT`. A higher role passes every check for a lower one, so for example `MODERATOR` and `ADMIN` can also do what `STUDENT` can.

Protected routes require a valid access token in the `Authorization: Bearer <token>` header.

### Public

| Method | Path                           | Notes                                     |
|--------|--------------------------------|-------------------------------------------|
| POST   | `/register`                    | Creates a user; sends a verification e-mail |
| GET    | `/verify-account?code=`        | Verifies the account using the e-mailed code |
| POST   | `/login`                       | Returns access and refresh tokens         |
| POST   | `/refresh-token`               | Returns new tokens from a refresh token   |
| GET    | `/login/github`                | Redirects to GitHub for OAuth login       |
| GET    | `/courses?category=`           | Paged course list (filter by category)    |
| GET    | `/topics?courseId=&category=&unanswered=&solved=` | Paged topic list with filters |
| GET    | `/topics/{id}`                 | Topic details with its replies            |

### Any authenticated user

| Method | Path                           | Notes                                     |
|--------|--------------------------------|-------------------------------------------|
| GET    | `/{nickname}`                  | Public profile of a user                  |
| PUT    | `/profile`                     | Edit own profile                          |
| PATCH  | `/change-password`             | Change own password                       |
| DELETE | `/deactivate`                  | Deactivate own account                    |
| POST   | `/topics/{topicId}/replies`    | Reply to a topic                          |
| PUT    | `/topics/{topicId}/replies`    | Edit a reply                              |

### Role-restricted

| Method | Path                                  | Required role                 |
|--------|---------------------------------------|-------------------------------|
| POST   | `/topics`                             | `STUDENT`                     |
| PUT    | `/topics`                             | `STUDENT`                     |
| DELETE | `/topics/{id}`                        | `STUDENT`                     |
| DELETE | `/topics/{topicId}/replies/{id}`      | `STUDENT`                     |
| PATCH  | `/topics/{topicId}/replies/{id}`      | `INSTRUCTOR` or `STUDENT` (marks the reply as solution) |
| PATCH  | `/topics/{id}`                        | `MODERATOR` (closes the topic) |
| PATCH  | `/add-role/{id}`                      | `ADMIN`                       |
| PATCH  | `/reactivate-account/{id}`            | `ADMIN`                       |

Some actions also check ownership or permission in the service layer (for example, editing a topic or reply, and acting on another user's account), on top of these route rules.

## Requirements

- Java 21
- MySQL 8 running locally. The database `forum_hub` is created automatically if it does not exist.
- Docker, for the tests: the test suite starts a throwaway MySQL container with Testcontainers and never touches the local database.
- An SMTP account for sending verification e-mails.

## Configuration

Secrets are not stored in the repository. Copy `.env.example` to `.env` (ignored by Git) and fill in your values:

| Variable           | Purpose                                              |
|--------------------|------------------------------------------------------|
| `DB_USERNAME`      | MySQL user                                           |
| `DB_PASSWORD`      | MySQL password                                       |
| `JWT_SECRET`       | Key used to sign JWT tokens (use a long random value, e.g. `openssl rand -base64 48`) |
| `EMAIL_USERNAME`   | SMTP account used to send verification e-mails       |
| `EMAIL_PASSWORD`   | SMTP password                                        |
| `GITHUB_CLIENT_ID` | OAuth client id of your GitHub OAuth app             |

The application loads `.env` from the working directory on startup and fails to start if a variable is missing. The tests do not need a `.env` file.

## Database migrations

Flyway runs the scripts in `src/main/resources/db/migration` on startup.

> **Warning:** back up any existing `forum_hub` database before starting this version. Migrations `V9__rename-tables-and-columns.sql` and `V10__translate-enum-values.sql` rename tables and columns and rewrite enum values. MySQL DDL is not transactional, so a failure part-way cannot be rolled back automatically.

## Running

The Maven wrapper script has no execute permission in the repository, so call it through `sh`:

```bash
sh ./mvnw spring-boot:run
```

The API then listens on `http://localhost:8080`.

## Testing

```bash
sh ./mvnw clean test
```

Requires Docker. The suite covers the HTTP API (MockMvc against a Testcontainers MySQL), the existing-data migration, domain rules and the ArchUnit dependency rules.

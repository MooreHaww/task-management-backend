# Task Management Backend

A REST API for creating, updating and deleting tasks per user, built with Java 21, Spring Boot 4 and Spring Data JPA.

![Swagger UI listing the task and user endpoints](docs/demo.png)

## Why it exists

This is a portfolio project. Its purpose is to show layered Java design in a small but complete service:
controllers, services and repositories with clear responsibilities, input validation, consistent error
responses, tests at each layer, and generated API documentation.

## What it does

- Creates users and fetches them by id.
- Stores tasks for each user: create, list (paged, optional status filter), get, replace, change status, delete.
- Enforces rules such as valid status values and a due date that cannot be in the past (see Business rules).
- Returns every error in one JSON format (RFC 9457 `ProblemDetail`). Validation errors list the failing fields.
- Documents the API with Swagger UI.

## Requirements and running it

- Java 21
- Maven (the repo has no Maven wrapper)

```
mvn spring-boot:run
```

The API starts on `http://localhost:8080` with an in-memory H2 database, created at startup by Flyway.

Run the tests:

```
mvn test
```

## API documentation

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

## Endpoints

| Method | Path | Description | Success |
|---|---|---|---|
| POST | `/api/users` | Create a user | 201 + `Location` |
| GET | `/api/users/{id}` | Get a user | 200 |
| POST | `/api/users/{userId}/tasks` | Create a task | 201 + `Location` |
| GET | `/api/users/{userId}/tasks` | List a user's tasks (`?status=`, `page`, `size`, `sort`) | 200 |
| GET | `/api/users/{userId}/tasks/{taskId}` | Get a task | 200 |
| PUT | `/api/users/{userId}/tasks/{taskId}` | Replace a task | 200 |
| PATCH | `/api/users/{userId}/tasks/{taskId}/status` | Change a task's status | 200 |
| DELETE | `/api/users/{userId}/tasks/{taskId}` | Delete a task | 204 |

## Business rules

- **Status:** a task's status is `TODO`, `IN_PROGRESS` or `DONE`. It defaults to `TODO` on create, and any
  change between statuses is allowed. Any other value is a 400. In a request body, the 400 also names the
  field and lists the allowed values.
- **Fields:** `title` is required (1–200 characters). `description` is optional (up to 2000 characters). PUT
  replaces the whole task, so leaving out an optional field clears it.
- **Due date:** `dueDate` must be today or later, where "today" is the UTC date.
  - It is checked on create, and on PUT only when the date changes.
  - A task that is already overdue can still be edited, and its due date can be cleared.
  - Changing the status never checks the due date.
- **Ownership:** a task that belongs to another user returns **404**, the same as one that does not exist. An
  unknown user id also returns 404.
- **Users:** emails are stored in lowercase and must be unique. A duplicate, in any letter case, returns 409.
- **Paging:**
  - The default page size is 20 and the maximum is 100. Larger `size` values are capped at 100.
  - The default sort is newest first (`id,desc`). Any sort the client chooses ends with `id`, so pages never
    overlap.
  - Sorting by an unknown field returns 400, and so does a page number too large to query.
- **Request size:** request bodies over 64 KB return 413.

## How it works

The code is split into three layers under `src/main/java/io/github/moorehaww/taskmanager`:

- **Controller:** handles HTTP: routes, request validation, status codes and the Swagger annotations.
- **Service:** holds the business rules and transactions, and returns response DTOs (never entities).
- **Repository:** Spring Data JPA interfaces with derived queries, over a schema defined by Flyway SQL migrations.

```mermaid
flowchart LR
    Client -->|HTTP JSON| Controller
    Controller -->|validated request DTO| Service
    Service -->|entities| Repository
    Repository -->|JPA / SQL| DB[(H2 in memory)]
    Service -->|response DTO| Controller
    Controller -.->|thrown exceptions| Handler[GlobalExceptionHandler]
    Service -.->|thrown exceptions| Handler
    Handler -.->|ProblemDetail JSON| Client
```

The reasons behind the main choices are in the decision records in [`docs/adr/`](docs/adr/):

- [0001: Identify the user by an id in the URL, with no login](docs/adr/0001-identify-users-by-id-in-the-url.md)
- [0002: Split the code into controller, service and repository layers](docs/adr/0002-controller-service-repository-layers.md)
- [0003: Define the schema with Flyway SQL migrations, on in-memory H2](docs/adr/0003-flyway-migrations-on-h2.md)
- [0004: Check the due-date rule in the service, against an injected UTC Clock](docs/adr/0004-due-date-rule-in-service-with-utc-clock.md)

## Tests

43 tests, all passing. Measured with one `mvn test` run: Maven reported a total time of 6.7 s, on Windows 11
with Java 21, with the dependencies already downloaded.

- **Service unit tests** (17): JUnit 5 and Mockito with a fixed `Clock`. They cover the due-date cases,
  ownership, the default status, the paging tiebreaker, the page-number limit and email handling.
- **Controller tests** (18): `@WebMvcTest` with a mocked service. They cover status codes, `Location` headers,
  validation errors, bad enum and date values, and the error format.
- **Integration tests** (8): `@SpringBootTest` against H2 with the real Flyway schema. They cover:
  - the full task lifecycle
  - paging and filtering
  - another user getting 404
  - deleting a user removing their tasks
  - the size limits
  - the generated Swagger docs
  - that a database constraint error never writes a user's email to the log

## Limitations

- **No login.** Users are identified by the id in the URL. Anyone who knows or guesses a user id can read,
  change and delete that user's tasks.
- **Emails are readable.** `GET /api/users/{id}` returns the user's name and email to anyone, and user ids are
  sequential.
- **Swagger is public.** The Swagger UI and `/v3/api-docs` are enabled and open.
- **In-memory only.** The database is H2 in memory, so all data is lost when the app stops.

## License

MIT. See [LICENSE](LICENSE).

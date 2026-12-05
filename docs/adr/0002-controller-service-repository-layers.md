# ADR-0002: Split the code into controller, service and repository layers

## Status
Accepted

## Date
2026-12-05

## Context
Practising the layered Java design is one of the project's stated goals. The API has two resources, users and
tasks, and a handful of rules:

- task ownership
- the due-date rule (ADR-0004)
- the default `TODO` status
- email normalisation and uniqueness

These rules need a clear home that can be tested apart from HTTP and the database.

## Decision
- **Packages by layer** under `io.github.moorehaww.taskmanager`: `controller`, `service`, `repository`,
  `entity`, `dto`, `exception` and `config`.
- **Controllers** (`UserController`, `TaskController`) handle HTTP only: routes, `@Valid` on request bodies,
  paging parameters, status codes and `Location` headers, and the Swagger annotations. They hold no business
  rules.
- **Services** (`UserService`, `TaskService`) hold the business rules and own the transactions
  (`@Transactional`). They return response DTOs, not entities.
- **Repositories** are Spring Data JPA interfaces with derived queries (`findByIdAndUserId`, `existsByEmail`,
  and so on). There is no hand-written SQL in Java.
- **DTOs:** requests and responses are Java records in `dto`. Entities never appear in the API. The conversion
  is hand-written (`TaskResponse.from(task)`), with no mapping library.
- **Errors:** services signal failures by throwing `NotFoundException`, `ConflictException` or
  `FieldValidationException`. One `GlobalExceptionHandler` turns every error into an RFC 9457 `ProblemDetail`.

## Consequences
- Each layer has its own kind of test:
  - service unit tests with Mockito and a fixed `Clock`, with no Spring context
  - `@WebMvcTest` controller tests with a mocked service
  - one `@SpringBootTest` that runs the full stack against H2
- The JSON shape is defined by the DTOs, so renaming an entity field does not change the API.
- A small feature touches several files (a DTO, a service method, a controller method, and maybe a repository
  method), and with packages by layer one feature is spread across packages.
- Because services return DTOs built inside the transaction, controllers never touch lazy-loaded entities.
  This lets `spring.jpa.open-in-view` stay off.

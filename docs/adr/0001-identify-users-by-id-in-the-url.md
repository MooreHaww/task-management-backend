# ADR-0001: Identify the user by an id in the URL, with no login

## Status
Accepted

## Date
2026-12-05

## Context
Tasks belong to users, so every task request must say whose tasks it is about. The project is a portfolio and
learning project focused on layered design, validation, tests and API documentation. It is not meant to be
deployed for real users. The options considered were:

- a real login, with Spring Security and a JWT
- a trusted user id sent with each request
- no users at all

## Decision
- **Routes:** every task route is nested under the user: `/api/users/{userId}/tasks` and
  `/api/users/{userId}/tasks/{taskId}`.
- **Users:** users are created with `POST /api/users` and read with `GET /api/users/{id}`. There is no login,
  password or token. The `userId` in the path is trusted as given.
- **Ownership:** a task is looked up by both ids (`TaskRepository.findByIdAndUserId`). A task that belongs to
  another user returns **404**, the same as a task that does not exist, not 403. An unknown `userId` also
  returns 404.

## Consequences
- The ownership check stops one user's id from being used to reach another user's task by its task id alone.
  The API still has no way to check who the caller is: anyone who knows or guesses a `userId` can read, change
  and delete that user's tasks.
- User ids are sequential (database identity columns), so they are easy to guess. `GET /api/users/{id}` returns
  the user's name and email, so all users' emails can be collected by counting up the ids.
- Returning 404 rather than 403 means a caller cannot learn whether another user's task id exists.
- As built, the API is not fit for a public deployment that holds real users' data.
- The service methods take `userId` as a parameter and do not know where it came from. A later login could
  supply that id from the authenticated caller instead of the path, without changing the service or repository
  layers.

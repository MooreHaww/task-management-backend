# ADR-0004: Check the due-date rule in the service, against an injected UTC Clock

## Status
Accepted

## Date
2026-12-05

## Context
A task's `dueDate` must be today or later, but only when it is set or changed. A task whose due date has
already passed must stay editable, for example to mark it `DONE`. The rule behaves like this:

- **Create:** a past `dueDate` is rejected.
- **PUT, same date:** sending the stored date back unchanged is accepted, even if it is in the past.
- **PUT, new date:** a different past date is rejected, and a future date is accepted.
- **PUT, cleared:** setting `dueDate` to `null` is always accepted.
- **Status change:** `PATCH .../status` never checks `dueDate`.

"Today" depends on a time zone, and a rule that reads the system clock is hard to test around midnight.

## Decision
- **Where it lives:** the rule is in `TaskService` (`requireNotPast`), not in a validation annotation on the
  request DTO. On PUT it runs only when the new date differs from the stored one. An annotation on the DTO
  cannot see the stored value.
- **Create too:** create uses the same service check. The first plan was a `@FutureOrPresent` annotation for
  create, but that uses the JVM's default time zone and system clock, not the injected one. Keeping one check
  in one place keeps create and PUT consistent.
- **Clock:** "today" is `LocalDate.now(clock)`, where `clock` is a `java.time.Clock` bean defined in `ClockConfig`
  as `Clock.systemUTC()`.
- **Error shape:** a failure throws `FieldValidationException("dueDate", "must be today or later")`. It
  becomes a 400 with the same `errors: [{field, message}]` list as annotation-based validation.

## Consequences
- Tests pin the date with `Clock.fixed(...)`, so the boundary cases (today, yesterday, unchanged past date) are
  tested exactly and never fail around midnight.
- The `createdAt` and `updatedAt` timestamps come from the same clock. They are truncated to microseconds to
  match what the database stores.
- Because "today" is the UTC date, it can differ from the user's local date. West of UTC in the evening, a user
  cannot set their own local today, because UTC has already moved on to the next day. East of UTC just after
  midnight, a user can still set their local yesterday. This limit is known and accepted.
- The rule can only be tested through the service and API, not by validating a DTO on its own.

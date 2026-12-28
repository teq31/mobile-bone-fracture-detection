# Lab 11 refactoring - Federica: access checks of appointments

**Techniques** (sourcemaking.com/refactoring): **Extract Method** and **Move Method**
**Where:** `booking.AppointmentBookingServiceImpl`, `persistence.AppointmentEntity`

## The problem

- **Duplicated code:** `confirm`, `cancel`, `sendReminder` and `get` all started with the same two steps: find the
  appointment, then check the user. A new method that forgot the second step would let anyone change an appointment.
- **Feature envy:** the checks compared `entity.getDoctor().getId()` and `entity.getPatient().getId()` from outside,
  although the appointment has all the data needed to answer.

## Before

```java
public AppointmentEntity confirm(Long appointmentId, Long userId) {
    AppointmentEntity entity = findAppointment(appointmentId);
    requireDoctor(entity, userId);
    return apply(entity, appointmentService::confirm);
}

private void requireParticipant(AppointmentEntity entity, Long userId) {
    if (!entity.getDoctor().getId().equals(userId) && !entity.getPatient().getId().equals(userId)) {
        throw new NotAllowedException("This appointment belongs to other users");
    }
}
```

## After

```java
public AppointmentEntity confirm(Long appointmentId, Long userId) {
    return apply(findAsDoctor(appointmentId, userId), appointmentService::confirm);
}

private AppointmentEntity findAsParticipant(Long appointmentId, Long userId) {
    AppointmentEntity entity = findAppointment(appointmentId);
    if (!entity.isParticipant(userId)) {
        throw new NotAllowedException("This appointment belongs to other users");
    }
    return entity;
}

// AppointmentEntity
public boolean isParticipant(Long userId) {
    return isDoctor(userId) || patient.getId().equals(userId);
}
```

1. **Extract Method:** "find + check" became `findAsDoctor` and `findAsParticipant`, used by all four methods.
2. **Move Method:** the comparison moved to `AppointmentEntity` as `isDoctor` and `isParticipant`.

## Why it is better

The four public methods now say only what they do, and they get the appointment through a method that has already
checked the user. "Who takes part in an appointment" is defined in one place.

## The behaviour did not change

`AppointmentAccessTest` was written first and passed on the old code: who may do what, the exact error messages, and
a missing appointment being reported before the access check. The same tests pass after the refactoring, together
with the whole suite (347 tests, 0 failures, 1 skipped).

## Sonar before / after

To be filled in once SonarCloud is connected (`docs/testing/sonar.md`).

## Use of AI

**Tool:** Claude Opus 5.6 (Anthropic), via Claude Code. This refactoring **was made with AI**, so it does not ask for the
no-AI bonus.
**Prompt** (translated from Romanian): "Let's do everything now (everything with the deadline until January 2)", after a
plan that included this refactoring; asked who should do it, I chose the AI.
**What the AI did:** chose the techniques and the place, wrote `AppointmentAccessTest`, changed the two classes, ran
the tests and wrote this document.

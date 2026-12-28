# Refactoring: Change Value to Reference (AuditLog)

Technique from the catalog: [Change Value to Reference](https://sourcemaking.com/refactoring/change-value-to-reference).

## The problem

The audit log was created twice, as two separate value objects:

- `AuditLoggingAspect` keeps one `AuditLog` for register / login / doctor
  verification. This instance is exposed as a Spring bean in `AuditConfig` and
  is the one read by `GET /api/admin/audit`.
- `AnalysisAccessMonitorAspect` created its own second `AuditLog` with
  `new AuditLog()` and wrote `ANALYSIS_ACCESS_DENIED` entries into it.

Because they were two different objects, a denied analysis access was recorded
in the monitor's own log, which nothing ever reads, so it never showed up in
the admin audit endpoint. The two "values" should have been one shared entity.

## The change

Replace the two independent values with a single reference. The monitor aspect
now obtains the same `AuditLog` instance that `AuditConfig` exposes, instead of
creating a new one.

Before:

```java
private static final AnalysisAccessMonitor MONITOR =
        new AnalysisAccessMonitor(new AuditLog());
```

After:

```java
private static final AnalysisAccessMonitor MONITOR =
        new AnalysisAccessMonitor(Aspects.aspectOf(AuditLoggingAspect.class).getAuditLog());
```

`Aspects.aspectOf(AuditLoggingAspect.class).getAuditLog()` returns the one
AuditLog the whole application shares (the same call `AuditConfig` already used
for the Spring bean).

## Why it is better

There is now a single audit log for the whole application. An entry written in
one place is visible everywhere that reads the log, so a denied analysis access
written by the monitor shows up in `GET /api/admin/audit` for the administrator.
This matches the benefit the catalog lists: a change made through one reference
is seen by every other part of the program.

## Tests

Behaviour is pinned by a test (`AnalysisAccessAuditTest`): an intruder reads
another user's analysis, and the test asserts the `ANALYSIS_ACCESS_DENIED`
entry appears in the shared audit log. It failed before the change (the entry
went to the separate log) and passes after it.

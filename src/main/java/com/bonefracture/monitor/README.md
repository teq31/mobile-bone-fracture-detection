# monitor package (MOP base)

Shared base for the MOP monitors (Lab 9). A monitor observes events (through
AspectJ pointcuts), checks a rule, and acts on the result:

- `violation()` on a broken rule (the concrete monitor also blocks the action
  and writes to the audit log),
- `validation()` on a correct case (counted).

Classes:

- `Monitor` - base class: keeps state (`MonitorState`) and counts validations
  and violations.
- `MonitorState` - OK or VIOLATED.
- `MonitorStatus` - a snapshot (name, state, counts) for reporting.
- `MonitorRegistry` - collects every monitor, for `GET /api/admin/monitors`.

Concrete monitors extend `Monitor`, register themselves in `MonitorRegistry`,
and are driven by an AspectJ aspect, the same compile-time weaving used by the
other aspects in the project.

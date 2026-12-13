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

## AnalysisPipelineMonitor (Teodora)

Checks that every analysis runs its steps in order, as a finite state machine:

```
convert -> validate -> preprocess (1 or more) -> detect (1 or more models) -> save
```

| Event (observed by `AnalysisPipelineMonitorAspect`) | Join point |
|---|---|
| convert | a call to `XRayImageSource.toXRayImage` returned |
| validate | a call to `XRayImage.validate()` returned `true` (`false` = invalid, nothing may follow) |
| preprocess | before a call to `ImagePreprocessor.resize` / `normalize` |
| detect | before a call to `DetectionModel.detect`, or to the cached `compareModels(XRayImage)` |
| save | before a call to `HistoryRepository.save` |

Only calls made while `analyzeXRay` or `compareModels(Doctor, ...)` runs count (`cflow`), each analysis with
its own trace (per thread). Calls are watched rather than executions, so a step answered from the cache still
counts.

- **Validation:** the analysis returned after `save` -> counted.
- **Violation:** a step out of order (detect before preprocess, save before detect, anything after a failed
  validation) -> counted, logged, and **blocked**: the analysis stops with `MonitorViolationException`
  (409 Conflict through the API). An analysis that returns without `save` is a violation too.
- **Aborted:** the analysis threw before finishing (missing file, invalid image, no main model) -> counted
  apart, not a violation.

`GET /api/admin/monitors` (administrators) lists every monitor with its state and counts, `DELETE` resets them;
the app shows them in the admin tab **Monitors**.

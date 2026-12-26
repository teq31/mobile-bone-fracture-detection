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

## The log of the monitors

Every action of a monitor is counted and also written to the application log, one line per event:

```
[MOP] <monitor> <KIND> <detail>
```

| Kind | When | Level |
|---|---|---|
| `OBSERVED` | a step of an analysis was seen (`run=7 PREPROCESS`) | INFO |
| `VALIDATION` | the property held: the whole run, `run=7 CONVERT>VALIDATE>PREPROCESS>DETECT>SAVE`; for `analysis-access`, an allowed access | INFO |
| `VIOLATION` | the property was broken: `run=8 DETECT not allowed after converted (steps: [CONVERT, DETECT])`; for `analysis-access`, a refused access | WARNING |
| `ABORTED` | an analysis stopped with an error before the end, nothing to check (`run=9 stopped after CONVERT`) | INFO |

`MonitorEventLog` keeps the last 100 events, newest first. They are shown to administrators by
`GET /api/admin/monitors/events` and in the Monitors tab of the app; `DELETE /api/admin/monitors`
clears them together with the counters.

On the server the lines are followed with:

```
docker compose logs -f backend | grep MOP
```

Example of one analysis followed by a step out of order:

```
[MOP] analysis-pipeline OBSERVED run=1 CONVERT
[MOP] analysis-pipeline OBSERVED run=1 VALIDATE
[MOP] analysis-pipeline OBSERVED run=1 PREPROCESS
[MOP] analysis-pipeline OBSERVED run=1 DETECT
[MOP] analysis-pipeline OBSERVED run=1 SAVE
[MOP] analysis-pipeline VALIDATION run=1 CONVERT>VALIDATE>PREPROCESS>DETECT>SAVE
[MOP] analysis-pipeline OBSERVED run=2 CONVERT
[MOP] analysis-pipeline VIOLATION run=2 DETECT not allowed after converted (steps: [CONVERT, DETECT])
```

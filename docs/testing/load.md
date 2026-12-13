# Load and stress tests (Lab 10)

How many analyses the backend can do, how long they take with more users, and what gives way first.
The scripts are in `tests/load/` and use [k6](https://k6.io).

## The scripts

| File | What it does |
|---|---|
| `common.js` | registers one patient, logs in once per virtual user, then uploads an X-ray for analysis and checks the answer (201 and a fracture found) |
| `load.js` | a fixed number of users (`VUS`, default 5) for a fixed time (`DURATION`, default 3m) |
| `stress.js` | 10, 20, 40, 60, then 80 users, one minute each |
| `xray.png` | `demo/xrays/1-right-front.png` saved with a grey palette, same result (fracture 0.87, same box) |

`CachingAspect` keeps the result of every X-ray it has seen, so sending the same file again would skip
the model and measure only the cache. Before every upload the script makes greys 96-127 of the palette
one level lighter or not, from a random number: the picture looks the same, but every upload is a new
image and really goes through the model. `/api/cache/stats` showed 0 hits during the tests.

Run them:

```
k6 run -e BASE_URL=http://<server>:8080 -e VUS=5 -e DURATION=3m tests/load/load.js
k6 run -e BASE_URL=http://<server>:8080 -e VUS=10 -e DURATION=3m tests/load/load.js
k6 run -e BASE_URL=http://<server>:8080 tests/load/stress.js
```

`K6_WEB_DASHBOARD=true K6_WEB_DASHBOARD_EXPORT=report.html` before the command also saves a report with graphs.
The stress test is run on our server only, announced on the group first.

## Where they ran

The server was not reachable yet on Dec 13 (the deploy workflow could not connect to it over SSH), so the
tests ran locally on the published image (`ghcr.io/teq31/mobile-bone-fracture-detection`, model included)
with the fixes from `ianis/model-production`, limited like the 2 GB server:

```
docker run --cpus=2 --memory=1400m -e "JAVA_TOOL_OPTIONS=-Xmx512m -XX:+ExitOnOutOfMemoryError" ...
```

The plan allows this for the heavy tests ("testele grele rulate local sau pe o copie a serverului").
The load test is repeated on the server once it is up.

## Load

| Users | Analyses / s | Median | p95 | Errors | Container memory |
|---|---|---|---|---|---|
| 1 (1 min) | 4.1 | 0.22 s | 0.29 s | 0% | - |
| 5 (3 min) | 3.2 | 1.59 s | 2.60 s | 0% | 943 MB |
| 10 (3 min) | 3.4 | 2.90 s | 5.31 s | 0% | 1.15 GB |
| 10 (5 min more) | 3.5 | 2.84 s | 5.18 s | 0% | 1.21 GB |

Two CPUs do about 3.3-4 analyses per second, whatever the number of users. More users only wait longer:
with 10 users the p95 goes over 5 s (the threshold in `load.js`).

## Stress

### First run: the memory

![Container memory during the stress test, before and after the fix](load/stress-memory.png)

After 75 s (about 12 users, ~230 analyses) the Java heap was full (`OutOfMemoryError: Java heap space`).
The error also killed Tomcat's thread that accepts connections: the process kept running but answered
nothing, so Docker did not restart it. 128 of 379 requests failed or waited until the 2 min timeout.

The cause: every analysis kept its heatmaps (one image as large as the X-ray per detection, ~3 MB each)
in the in-memory history of the facade and in the result cache. The heap was full after a few hundred
analyses, even without many users at once. Fixed in `ianis/model-production`:

- heatmaps are drawn only when asked for (`Heatmap.drawnWhenAsked`);
- the model runs one image at a time (`YoloOnnxModel.detect`), ONNX Runtime already uses both CPUs for one;
- `-XX:+ExitOnOutOfMemoryError`, so if the heap is ever full Java stops and Docker restarts it.

### After the fix: the CPU

![Users, analyses per second and analysis time during the stress test after the fix](load/stress-after-fix.png)

| Users | Analyses / s | Median | p95 |
|---|---|---|---|
| 5 | 3.2 | 0.6 s | 1.8 s |
| 14 | 3.4 | 3.3 s | 6.3 s |
| 29 | 3.3 | 6.8 s | 12.3 s |
| 49 | 3.2 | 10.4 s | 23.0 s |
| 80 | 3.7 | 24.2 s | 38.9 s |

1,126 analyses, **0 errors** up to 80 users, memory at most 1.16 GB. What gives way first now is the CPU:
from 5 users on, both CPUs are at 100% and the analyses wait in turn, so the time grows with the
number of users. The mobile app should stay usable up to ~10 users at once (p95 about 5 s).

## Compared with /api/performance/stats

Average time per step, read from `/api/performance/stats` after each run:

| Step | 1 user | 5 and 10 users | 80 users (stress) |
|---|---|---|---|
| `ImagePreprocessor.resize` | 33 ms | 65 ms | 60 ms |
| `ImagePreprocessor.save` | 16 ms | 36 ms | 33 ms |
| `YoloOnnxModel.detect` | 177 ms | 293 ms | 295 ms |
| `HeatmapGenerator.generate` | 4 ms | 7 ms | 7 ms |
| whole analysis (`FractureAnalysisFacade.analyzeXRay`) | 218 ms | 2,508 ms | 10,689 ms |

The steps themselves get at most 2x slower (they share the CPUs). The whole analysis grows from 0.2 s
to 10.7 s because it waits for the model, which works on one X-ray at a time. Faster with more users
needs more CPUs, not more memory.

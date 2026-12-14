# Detection model: YOLOv8 with ONNX Runtime

Part of Problem 1, labs 6-7. The `DetectionModel` Strategy from lab 4 now has a real model.

## Model
YOLOv8s trained by Ju & Cai on GRAZPEDWRI-DX (20,327 wrist X-rays of children, 9 classes),
640 px, SGD. The authors publish the weights with their paper, so the model was not retrained:
`ml/export_onnx.py` downloads them and exports `models/yolov8-fracture.onnx` (see `ml/README.md`).

## Results
Evaluated with `ml/evaluate_map.ipynb` on the authors' own split (`csv/valid_data.csv`,
`csv/test_data.csv` in their repository), 640 px, `conf=0.001`, `iou=0.6`, as in the paper.
The validation set has 3,740 fracture boxes, the same number as Table 3 of the paper.

| | mAP50 | mAP50-95 | fracture AP50 | fracture AP50-95 |
|---|---|---|---|---|
| Paper, YOLOv8s 640 SGD, validation (Table 2) | 0.611 | 0.389 | - | - |
| Paper, YOLOv8s 1024, validation (Table 3) | 0.623 | 0.395 | 0.947 | 0.572 |
| Ours, validation (4,094 images) | **0.630** | **0.388** | **0.940** | **0.547** |
| Ours, test (2,029 images) | **0.588** | **0.383** | **0.922** | **0.522** |

- On validation the model matches the paper: mAP50-95 0.388 vs 0.389, mAP50 a bit higher (0.630 vs 0.611).
- The paper reports no test-set numbers; on test mAP50 is lower (0.588), mostly because of the rare
  classes (bone lesion AP50 0.13, bone anomaly 0.01). Foreign body has no boxes in either split.
- Fractures, the class the app is about, are found well: AP50 0.94 on validation and 0.92 on test.
- Speed on 4 CPU cores: about 75 ms of inference per image in Python, about 160 ms for a whole
  analysis in Java (reading the 16-bit PNG, letterbox, inference and NMS, measured on 30 test X-rays).

## Preprocessing before the model
The analysis pipeline (`FractureAnalysisFacade`) resizes the X-ray to 640 px (`ImagePreprocessor.resize`)
and could also stretch the contrast (`ImagePreprocessor.normalize`). Both were run with the team's Java
code on the 4,094 validation X-rays and the results evaluated as above:

| Before the model | mAP50 | mAP50-95 | fracture AP50 | fracture AP50-95 |
|---|---|---|---|---|
| nothing (only the model's letterbox) | 0.630 | 0.388 | 0.940 | 0.547 |
| resize | **0.634** | **0.391** | 0.940 | 0.546 |
| resize + contrast stretching | 0.623 | 0.386 | 0.938 | 0.543 |

Contrast stretching makes every number a little worse: the model was trained on X-rays without it.
It is therefore off (`app.analysis.contrast-stretching=false`); the resize step stays.

The model runs on the resized copy, so the facade maps the boxes back to the uploaded X-ray before
they are saved and returned (`FractureAnalysisFacade.onOriginal`); the app draws them on that image.

Phone cameras often store a photo sideways and put the turn in the EXIF Orientation tag, which Java's
ImageIO ignores. On such a photo the model saw a sideways X-ray and did not find the fracture. Uploaded
JPEGs are therefore turned upright and saved without EXIF (`xray.ExifOrientation`) before the analysis,
so the model, the stored image and the app all use the same upright picture.

## Java: YoloOnnxModel
`detection.YoloOnnxModel extends DetectionModel` (Strategy) runs the ONNX file with ONNX Runtime:

1. `Letterbox`: resizes the X-ray to 640x640 keeping the aspect ratio, grey padding (114), RGB values 0..1.
   16-bit grey PNGs keep their 8 high bits, like OpenCV, so the input is the same as in Python.
2. ONNX Runtime returns a `[1, 13, 8400]` tensor: box (cx, cy, w, h) + 9 class scores for 8,400 anchors.
3. `YoloOutputDecoder`: best class per anchor, confidence >= 0.25, NMS per class (IoU 0.45), max 300 boxes.
4. Boxes are mapped back to the original image and returned as `Detection`s in an `AnalysisResult`.
   Class names are read from the model's metadata.

The model file is loaded at startup by `ModelWarmUp` (see below). `AnalysisBeansConfig` registers `YoloOnnxModel` as
the main model when `models/yolov8-fracture.onnx` exists (path: `YOLO_MODEL`), otherwise the
placeholder `YoloModel`, so the app starts without the file.

Two aspects of the team already apply to `YoloOnnxModel` through `DetectionModel+.detect(..)`:
- `CachingAspect` (Federica): the result for the same X-ray comes from the cache, so it is not
  analysed twice;
- `PerformanceMonitoringAspect` (Teodora): times every analysis step, including the inference.

## In production (Docker)
Checked on the image published by the CD workflow (`ghcr.io/teq31/mobile-bone-fracture-detection:latest`,
built from `103e6ca`), run locally with 2 CPUs, like the server:

- The image contains the model from the `model-v1` Release, 44,759,050 bytes, SHA-256 checked while building.
- At startup the log shows which model is used (`AnalysisBeansConfig`):
  `detection model: /opt/model/yolov8-fracture.onnx`, or a warning when the file is missing and the
  empty placeholder is used.
- The 4 demo X-rays give exactly the boxes and confidences in `demo/README.md`.

Warm-up: `ModelWarmUp` runs the main model once at startup on a blank image (about 0.6 s), then clears
`/api/performance/stats`. Without it the first analysis of a user took 0.87 s instead of ~0.2 s;
with it, 0.36 s.

Memory, measured with `docker stats` (2 CPUs, `-Xmx512m`):

| | container memory |
|---|---|
| started, model loaded | ~420 MB |
| 5 users analysing for 3 min | 943 MB |
| 10 users, after ~2,300 analyses | 1.21 GB |
| 80 users (stress test) | 1.16 GB |

Java uses at most 512 MB, the rest is ONNX Runtime and the JVM itself. `docker-compose.prod.yml`
therefore sets `-Xmx512m` and `mem_limit: 1400m`, which leaves ~600 MB of a 2 GB server for the system
and PostgreSQL. `-XX:+ExitOnOutOfMemoryError` makes Java stop if the heap is ever full, so Docker restarts
it (`restart: unless-stopped`) instead of leaving a server that no longer answers.

The first stress test filled the heap after ~230 analyses and the server stopped answering: every
analysis kept its heatmaps (one image as large as the X-ray per detection, ~3 MB each) in the in-memory
history and in the cache. Heatmaps are now drawn only when they are asked for (`Heatmap.drawnWhenAsked`).
Also, `YoloOnnxModel.detect` runs one image at a time: ONNX Runtime already uses every core for one image,
so the CPUs stay fully used (3.3-4 analyses/s) and the waiting analyses do not hold the model's buffers.

Analysis time from `/api/performance/stats` (average per step):

| step | local, 1 user | local, 5 and 10 users | server |
|---|---|---|---|
| `ImagePreprocessor.resize` | 33 ms | 65 ms | to measure once the server is up |
| `YoloOnnxModel.detect` | 177 ms | 293 ms | to measure once the server is up |
| whole analysis (`FractureAnalysisFacade.analyzeXRay`) | 218 ms | 2,508 ms | to measure once the server is up |

With more users the model itself is only a little slower; the analyses wait for it in turn.

Details of the load and stress tests: `docs/testing/load.md`.

## Tests
- `LetterboxTest`: scale and padding, grey padding, RGB 0..1, 16-bit grey, boxes mapped back and clipped
- `YoloOutputDecoderTest`: threshold, centre to corners, best class, NMS, different classes kept, order
- `YoloOnnxModelTest`: class names from the metadata, missing file, and the same 5 boxes as
  Ultralytics on a GRAZPEDWRI-DX test image (confidence within 0.01, boxes within 3 px).
  The last one is skipped when the model file is missing.
- `AnalysisBeansConfigTest`: ONNX model as main model when the file exists, placeholder otherwise
- `ModelWarmUpTest`: the main model runs once at startup, its time is not left in the stats, a failed
  warm-up does not stop the app

Demo X-rays with the expected boxes: `demo/README.md`.

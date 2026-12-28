# Practice for students

A student gets an X-ray, draws a box where they think the fracture is (or answers "no fracture") and
sees the score next to the correct box. The endpoints are in [practice-api.md](../api/practice-api.md).

| Class | Role |
|---|---|
| `practice.PracticeCaseCatalog` | reads the cases from `src/main/resources/practice/cases.json`; they are in the jar, so also in the Docker image |
| `practice.PracticeAttempt` | scores one answer: the IoU with the closest correct box |
| `practice.Verdict` | `CORRECT` from 0.5, `CLOSE` from 0.3, otherwise `WRONG` |
| `practice.PracticeService` | chooses the next case, saves attempts, returns the history |
| `api.PracticeController` | the REST API, only for `STUDENT` (`@RequiresRole`) |

The answer is stored with the case, the model does not run during practice: the score is always the same
for the same box and the server does no extra work.

## Adding a case

Put the PNG in `src/main/resources/practice/` and add an entry to `cases.json`. An empty `fractures` list means
"no fracture". `PracticeCaseCatalogTest` checks the size, the boxes and that ids are unique.

## Limits

- **All four cases have a fracture**, so "no fracture" is never the right answer yet. X-rays without a fracture
  from GRAZPEDWRI-DX are needed.
- The correct boxes are the ones **found by our YOLOv8 model** on the demo X-rays (`demo/README.md`), which match
  the radiologists' boxes with IoU >= 0.5. The dataset annotations would be a better reference; only `cases.json` changes.
- The student sees the answer after each attempt and cases repeat, so the average also measures memory.

The images come from GRAZPEDWRI-DX (Nagy et al., Scientific Data 9, 222, 2022), CC BY 4.0, converted to 8-bit PNG.

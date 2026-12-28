# Practice API (student profile)

A student practises finding fractures: the server gives an X-ray without the answer, the student
draws a box where the fracture is (or says there is none), and the server scores the box against
the reference box. Proposed contract between the backend (Federica) and the app (Teodora);
change it here first if something has to be different.

All endpoints: role `STUDENT` only (`@RequiresRole`), `401` without a token, `403` for other roles.
Boxes are in pixels of the original image, like everywhere else in the API.

## GET /api/practice/next

A case the student has not answered yet (or the oldest answered one when all are done).

```json
{ "caseId": 12, "bodyPart": "WRIST", "imageUrl": "/api/practice/12/image" }
```

`404` when there are no practice cases on the server.

## GET /api/practice/{caseId}/image

The X-ray (`image/png` or `image/jpeg`). No patient data: the cases are the demo X-rays and
images from GRAZPEDWRI-DX.

## POST /api/practice/{caseId}/attempts

The student's answer: a box, or `noFracture: true`.

```json
{ "noFracture": false, "boundingBox": { "x": 120, "y": 340, "width": 80, "height": 60 } }
```

Response `201 Created`:

```json
{
  "attemptId": 5,
  "caseId": 12,
  "iou": 0.62,
  "verdict": "CORRECT",
  "fractureExpected": true,
  "expected": [ { "x": 118, "y": 330, "width": 90, "height": 70 } ],
  "studentBox": { "x": 120, "y": 340, "width": 80, "height": 60 }
}
```

- `iou`: intersection over union between the student's box and the best matching expected box
  (0 when one of them is missing).
- `verdict`: `CORRECT` when `iou >= 0.5`, `CLOSE` when `0.3 <= iou < 0.5`, `WRONG` otherwise.
  With no fracture expected, `noFracture: true` is `CORRECT` (iou `1`) and any box is `WRONG`.
- `expected`: the reference boxes (the model's boxes or the dataset annotation), shown after the answer.

`400` when there is neither a box nor `noFracture`; `404` for an unknown case.

## GET /api/practice/attempts

The student's own attempts, newest first, and the totals.

```json
{
  "total": 8,
  "correct": 5,
  "averageIou": 0.47,
  "attempts": [
    { "attemptId": 5, "caseId": 12, "verdict": "CORRECT", "iou": 0.62, "createdAt": "2027-01-05T10:15:30Z" }
  ]
}
```

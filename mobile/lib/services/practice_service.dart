import 'dart:typed_data';

import '../models/analysis.dart';
import '../models/practice.dart';
import 'api_client.dart';

// /api/practice/* - students only (docs/api/practice-api.md)
class PracticeService {
  final ApiClient _api;

  PracticeService(this._api);

  Future<PracticeCase> next() async =>
      PracticeCase.fromJson(await _api.get('/api/practice/next') as Map<String, dynamic>);

  Future<Uint8List> image(PracticeCase practiceCase) => _api.getBytes(practiceCase.imageUrl);

  // box = where the student thinks the fracture is; null = "there is no fracture"
  Future<PracticeResult> answer(PracticeCase practiceCase, BoundingBox? box) async {
    final body = attemptBody(box);
    return PracticeResult.fromJson(
        await _api.post('/api/practice/${practiceCase.caseId}/attempts', body) as Map<String, dynamic>);
  }

  Future<PracticeProgress> progress() async =>
      PracticeProgress.fromJson(await _api.get('/api/practice/attempts') as Map<String, dynamic>);

  static Map<String, dynamic> attemptBody(BoundingBox? box) => box == null
      ? {'noFracture': true, 'boundingBox': null}
      : {
          'noFracture': false,
          'boundingBox': {
            'x': box.x.round(),
            'y': box.y.round(),
            'width': box.width.round(),
            'height': box.height.round(),
          },
        };
}

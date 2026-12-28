import 'package:bone_fracture_app/models/analysis.dart';
import 'package:bone_fracture_app/models/practice.dart';
import 'package:bone_fracture_app/services/practice_service.dart';
import 'package:flutter_test/flutter_test.dart';

// json examples copied from docs/api/practice-api.md
void main() {
  test('a practice case', () {
    final practiceCase = PracticeCase.fromJson({'caseId': 12, 'bodyPart': 'WRIST', 'imageUrl': '/api/practice/12/image'});

    expect(practiceCase.caseId, 12);
    expect(practiceCase.imageUrl, '/api/practice/12/image');
  });

  test('a practice case without imageUrl gets the image endpoint', () {
    expect(PracticeCase.fromJson({'caseId': 3}).imageUrl, '/api/practice/3/image');
  });

  test('the answer to an attempt', () {
    final result = PracticeResult.fromJson({
      'attemptId': 5,
      'caseId': 12,
      'iou': 0.62,
      'verdict': 'CORRECT',
      'fractureExpected': true,
      'expected': [
        {'x': 118, 'y': 330, 'width': 90, 'height': 70}
      ],
      'studentBox': {'x': 120, 'y': 340, 'width': 80, 'height': 60}
    });

    expect(result.verdict, Verdict.correct);
    expect(result.iou, 0.62);
    expect(result.expected.single.width, 90);
    expect(result.studentBox?.x, 120);
  });

  test('an unknown verdict counts as wrong', () {
    expect(verdictFromJson('MAYBE'), Verdict.wrong);
    expect(verdictFromJson('CLOSE'), Verdict.close);
  });

  test('the progress of a student', () {
    final progress = PracticeProgress.fromJson({
      'total': 8,
      'correct': 5,
      'averageIou': 0.47,
      'attempts': [
        {'attemptId': 5, 'caseId': 12, 'verdict': 'CORRECT', 'iou': 0.62, 'createdAt': '2027-01-05T10:15:30Z'}
      ]
    });

    expect(progress.correctShare, 5 / 8);
    expect(progress.attempts.single.verdict, Verdict.correct);
  });

  test('no attempts yet', () {
    expect(PracticeProgress.fromJson({'total': 0, 'correct': 0, 'averageIou': 0, 'attempts': []}).correctShare, 0);
  });

  test('a box is sent in whole pixels', () {
    final body = PracticeService.attemptBody(const BoundingBox(x: 10.4, y: 20.6, width: 30.5, height: 40));

    expect(body['noFracture'], isFalse);
    expect(body['boundingBox'], {'x': 10, 'y': 21, 'width': 31, 'height': 40});
  });

  test('"there is no fracture" is sent without a box', () {
    expect(PracticeService.attemptBody(null), {'noFracture': true, 'boundingBox': null});
  });
}

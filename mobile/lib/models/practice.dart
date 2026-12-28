import 'analysis.dart';

// the student profile: practise finding fractures (docs/api/practice-api.md)

class PracticeCase {
  final int caseId;
  final String bodyPart;
  final String imageUrl;

  const PracticeCase({required this.caseId, required this.bodyPart, required this.imageUrl});

  factory PracticeCase.fromJson(Map<String, dynamic> json) {
    final id = (json['caseId'] as num? ?? 0).toInt();
    return PracticeCase(
      caseId: id,
      bodyPart: json['bodyPart'] as String? ?? '',
      imageUrl: json['imageUrl'] as String? ?? '/api/practice/$id/image',
    );
  }
}

enum Verdict { correct, close, wrong }

Verdict verdictFromJson(String? value) {
  switch (value) {
    case 'CORRECT':
      return Verdict.correct;
    case 'CLOSE':
      return Verdict.close;
    default:
      return Verdict.wrong;
  }
}

String verdictLabel(Verdict verdict) {
  switch (verdict) {
    case Verdict.correct:
      return 'Correct';
    case Verdict.close:
      return 'Close';
    case Verdict.wrong:
      return 'Wrong';
  }
}

// the answer to POST /api/practice/{caseId}/attempts
class PracticeResult {
  final int caseId;
  final double iou;
  final Verdict verdict;
  final bool fractureExpected;
  final List<BoundingBox> expected;
  final BoundingBox? studentBox;

  const PracticeResult({
    required this.caseId,
    required this.iou,
    required this.verdict,
    required this.fractureExpected,
    required this.expected,
    required this.studentBox,
  });

  factory PracticeResult.fromJson(Map<String, dynamic> json) => PracticeResult(
        caseId: (json['caseId'] as num? ?? 0).toInt(),
        iou: (json['iou'] as num? ?? 0).toDouble(),
        verdict: verdictFromJson(json['verdict'] as String?),
        fractureExpected: json['fractureExpected'] as bool? ?? true,
        expected: (json['expected'] as List<dynamic>? ?? [])
            .map((b) => BoundingBox.fromJson(b as Map<String, dynamic>))
            .toList(),
        studentBox:
            json['studentBox'] == null ? null : BoundingBox.fromJson(json['studentBox'] as Map<String, dynamic>),
      );
}

class PracticeAttempt {
  final int attemptId;
  final int caseId;
  final Verdict verdict;
  final double iou;
  final DateTime createdAt;

  const PracticeAttempt({
    required this.attemptId,
    required this.caseId,
    required this.verdict,
    required this.iou,
    required this.createdAt,
  });

  factory PracticeAttempt.fromJson(Map<String, dynamic> json) => PracticeAttempt(
        attemptId: (json['attemptId'] as num? ?? 0).toInt(),
        caseId: (json['caseId'] as num? ?? 0).toInt(),
        verdict: verdictFromJson(json['verdict'] as String?),
        iou: (json['iou'] as num? ?? 0).toDouble(),
        createdAt: DateTime.tryParse(json['createdAt'] as String? ?? '')?.toLocal() ?? DateTime.now(),
      );
}

// GET /api/practice/attempts
class PracticeProgress {
  final int total;
  final int correct;
  final double averageIou;
  final List<PracticeAttempt> attempts;

  const PracticeProgress({
    required this.total,
    required this.correct,
    required this.averageIou,
    required this.attempts,
  });

  // 0..1, 0 before the first attempt
  double get correctShare => total == 0 ? 0 : correct / total;

  factory PracticeProgress.fromJson(Map<String, dynamic> json) => PracticeProgress(
        total: (json['total'] as num? ?? 0).toInt(),
        correct: (json['correct'] as num? ?? 0).toInt(),
        averageIou: (json['averageIou'] as num? ?? 0).toDouble(),
        attempts: (json['attempts'] as List<dynamic>? ?? [])
            .map((a) => PracticeAttempt.fromJson(a as Map<String, dynamic>))
            .toList(),
      );
}

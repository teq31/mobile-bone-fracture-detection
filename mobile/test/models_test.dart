import 'dart:typed_data';

import 'package:bone_fracture_app/models/analysis.dart';
import 'package:bone_fracture_app/models/app_notification.dart';
import 'package:bone_fracture_app/models/appointment.dart';
import 'package:bone_fracture_app/models/audit_entry.dart';
import 'package:bone_fracture_app/models/doctor.dart';
import 'package:bone_fracture_app/models/monitor_event.dart';
import 'package:bone_fracture_app/models/monitor_status.dart';
import 'package:bone_fracture_app/models/operation_stats.dart';
import 'package:bone_fracture_app/models/user.dart';
import 'package:bone_fracture_app/services/analysis_service.dart';
import 'package:bone_fracture_app/services/api_client.dart';
import 'package:flutter_test/flutter_test.dart';

// json examples copied from backend-api.md / api-contract.md
void main() {
  test('user from /api/auth/me', () {
    final user = User.fromJson({'id': 2, 'name': 'Dr. Smith', 'email': 'smith@clinic.com', 'role': 'DOCTOR', 'verified': false});

    expect(user.id, 2);
    expect(user.role, Role.doctor);
    expect(user.isDoctor, isTrue);
    expect(user.verified, isFalse);
  });

  test('analysis from POST /api/analyses', () {
    final analysis = Analysis.fromJson({
      'analysisId': 42,
      'model': 'YOLO',
      'detections': [
        {
          'label': 'fracture',
          'confidence': 0.87,
          'boundingBox': {'x': 310, 'y': 520, 'width': 140, 'height': 95},
          'heatmapUrl': '/api/analyses/42/heatmap/0'
        },
        {
          'label': 'fracture',
          'confidence': 0.4,
          'boundingBox': {'x': 10.5, 'y': 20, 'width': 30, 'height': 40}
        }
      ],
      'imageUrl': '/api/analyses/42/image',
      'createdAt': '2026-11-20T10:15:00Z'
    });

    expect(analysis.id, '42');
    expect(analysis.detections, hasLength(2));
    expect(analysis.detections.first.box.width, 140);
    expect(analysis.detections.last.box.x, 10.5);
    expect(analysis.hasFracture, isTrue);
    expect(analysis.highestConfidence, 0.87);
    expect(analysis.createdAt.toUtc(), DateTime.utc(2026, 11, 20, 10, 15));
  });

  test('analysis without detections', () {
    final analysis = Analysis.fromJson({'analysisId': 'a1', 'model': 'YOLO', 'detections': [], 'createdAt': ''});

    expect(analysis.hasFracture, isFalse);
    expect(analysis.highestConfidence, 0);
  });

  test('comparison with the detections of each model', () {
    final comparison = Comparison.fromJson({
      'totalModels': 2,
      'findings': [],
      'models': [
        {
          'name': 'YOLO',
          'detections': [
            {'label': 'fracture', 'confidence': 0.9, 'boundingBox': {'x': 10, 'y': 10, 'width': 50, 'height': 50}},
            {'label': 'fracture', 'confidence': 0.3, 'boundingBox': null}
          ]
        },
        {'name': 'RF-DETR', 'detections': []}
      ]
    }, analysisId: '7');

    expect(comparison.models.map((m) => m.name), ['YOLO', 'RF-DETR']);
    expect(comparison.models.first.detections.first.box?.width, 50);
    expect(comparison.models.first.detections.last.box, isNull);
    expect(comparison.models.last.detections, isEmpty);
  });

  test('comparison from an older server without models', () {
    final comparison = Comparison.fromJson({'totalModels': 1, 'findings': []}, analysisId: '8');

    expect(comparison.models, isEmpty);
  });

  test('comparison for a doctor (the server does not send the id back)', () {
    final comparison = Comparison.fromJson({
      'totalModels': 2,
      'findings': [
        {
          'label': 'fracture',
          'confidence': 0.81,
          'boundingBox': {'x': 0, 'y': 0, 'width': 10, 'height': 10},
          'agreementLevel': 'FULL',
          'agreementCount': 2,
          'models': ['YOLO', 'RF-DETR']
        },
        {
          'label': 'fracture',
          'confidence': 0.4,
          'boundingBox': null,
          'agreementLevel': 'NONE',
          'agreementCount': 1,
          'models': ['YOLO']
        }
      ]
    }, analysisId: '42');

    expect(comparison.analysisId, '42');
    expect(comparison.totalModels, 2);
    expect(comparison.findings.last.box, isNull);
    expect(comparison.findings.first.models, ['YOLO', 'RF-DETR']);
  });

  test('appointment and notification', () {
    final appointment = Appointment.fromJson({
      'id': 3,
      'doctorId': 2,
      'doctorName': 'Dr. Smith',
      'patientId': 1,
      'patientName': 'John Doe',
      'dateTime': '2026-12-01T10:00:00',
      'status': 'CONFIRMED'
    });
    final notification = AppNotification.fromJson({
      'id': 5,
      'type': 'APPOINTMENT_CONFIRMED',
      'message': 'Your appointment on 2026-12-01T10:00 was confirmed',
      'createdAt': '2026-11-20T17:05:12.345',
      'read': false
    });

    expect(appointment.status, AppointmentStatus.confirmed);
    expect(appointment.dateTime, DateTime(2026, 12, 1, 10));
    expect(notification.read, isFalse);
  });

  test('analysis exactly as the backend sends it (numeric id, local time)', () {
    final analysis = Analysis.fromJson({
      'analysisId': 7,
      'model': 'YOLO',
      'detections': [
        {
          'label': 'fracture',
          'confidence': 0.91,
          'boundingBox': {'x': 412, 'y': 880, 'width': 96, 'height': 74}
        }
      ],
      'imageUrl': '/api/analyses/7/image',
      'createdAt': '2026-11-24T10:15:30.123456'
    });

    expect(analysis.id, '7');
    expect(analysis.imageUrl, '/api/analyses/7/image');
    expect(analysis.createdAt, DateTime(2026, 11, 24, 10, 15, 30, 123, 456));
  });

  test('only png and jpg can be drawn', () {
    expect(isDisplayableImage(Uint8List.fromList([0x89, 0x50, 0x4E, 0x47, 0x0D])), isTrue);
    expect(isDisplayableImage(Uint8List.fromList([0xFF, 0xD8, 0xFF, 0xE0])), isTrue);
    expect(isDisplayableImage(Uint8List.fromList([0x25, 0x50, 0x44, 0x46])), isFalse); // %PDF
    expect(isDisplayableImage(Uint8List(0)), isFalse);
  });

  test('doctor from GET /api/doctors', () {
    final doctor = Doctor.fromJson({'id': 2, 'name': 'Dr. Smith', 'email': 'smith@clinic.com'});

    expect(doctor.id, 2);
    expect(doctor.name, 'Dr. Smith');
  });

  test('audit entry from GET /api/admin/audit', () {
    final entry = AuditEntry.fromJson({
      'time': '2026-11-24T08:15:30.123Z',
      'actor': 'admin@clinic.com',
      'action': 'VERIFY_DOCTOR',
      'target': 'dan@clinic.com',
      'success': true
    });

    expect(entry.action, 'VERIFY_DOCTOR');
    expect(entry.time, DateTime.utc(2026, 11, 24, 8, 15, 30, 123));
    expect(entry.success, isTrue);
  });

  test('administrator role', () {
    final admin = User.fromJson({'id': 1, 'name': 'Admin', 'email': 'admin@clinic.com', 'role': 'ADMINISTRATOR', 'verified': false});

    expect(admin.isAdmin, isTrue);
  });

  test('performance line from GET /api/performance/stats', () {
    final stats = OperationStats.fromJson({
      'operation': 'YoloOnnxModel.detect',
      'calls': 3,
      'failures': 0,
      'averageMillis': 152.4,
      'minMillis': 140.1,
      'maxMillis': 170.0,
      'lastMillis': 147.2
    });

    expect(stats.operation, 'YoloOnnxModel.detect');
    expect(stats.calls, 3);
    expect(stats.averageMillis, 152.4);
  });

  test('monitor from GET /api/admin/monitors', () {
    final ok = MonitorStatus.fromJson({'name': 'analysis-pipeline', 'state': 'OK', 'validations': 12, 'violations': 0});
    final broken = MonitorStatus.fromJson({'name': 'analysis-access', 'state': 'VIOLATED', 'validations': 3, 'violations': 1});

    expect(ok.violated, isFalse);
    expect(ok.validations, 12);
    expect(broken.violated, isTrue);
    expect(broken.violations, 1);
  });

  test('monitor event from /api/admin/monitors/events', () {
    final violation = MonitorEvent.fromJson({
      'time': '2027-01-04T10:15:30Z',
      'monitor': 'analysis-pipeline',
      'kind': 'VIOLATION',
      'detail': 'run=3 DETECT not allowed after converted',
    });
    final validation = MonitorEvent.fromJson({'time': '2027-01-04T10:15:31Z', 'monitor': 'analysis-access', 'kind': 'VALIDATION', 'detail': ''});

    expect(violation.isViolation, isTrue);
    expect(violation.isValidation, isFalse);
    expect(violation.monitor, 'analysis-pipeline');
    expect(violation.detail, startsWith('run=3'));
    expect(violation.time.toUtc(), DateTime.utc(2027, 1, 4, 10, 15, 30));
    expect(validation.isValidation, isTrue);
    expect(validation.detail, isEmpty);
  });

  test('error message from a ProblemDetail body', () {
    expect(
      ApiClient.errorMessage(409, '{"title":"Conflict","status":409,"detail":"Appointment is already confirmed"}'),
      'Appointment is already confirmed',
    );
    expect(ApiClient.errorMessage(401, ''), 'Your session expired, please log in again.');
  });
}

// one line of GET /api/admin/monitors/events: what a MOP monitor saw,
// the same as a "[MOP] <monitor> <KIND> <detail>" line in the server log
class MonitorEvent {
  final DateTime time;
  final String monitor;
  final String kind;
  final String detail;

  const MonitorEvent({
    required this.time,
    required this.monitor,
    required this.kind,
    required this.detail,
  });

  bool get isViolation => kind == 'VIOLATION';

  bool get isValidation => kind == 'VALIDATION';

  factory MonitorEvent.fromJson(Map<String, dynamic> json) => MonitorEvent(
        time: DateTime.tryParse(json['time'] as String? ?? '')?.toLocal() ?? DateTime.now(),
        monitor: json['monitor'] as String? ?? '',
        kind: json['kind'] as String? ?? '',
        detail: json['detail'] as String? ?? '',
      );
}

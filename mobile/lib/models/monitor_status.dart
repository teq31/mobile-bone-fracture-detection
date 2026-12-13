// one line of GET /api/admin/monitors (the MOP monitors on the server)
class MonitorStatus {
  final String name;
  final bool violated;
  final int validations;
  final int violations;

  const MonitorStatus({
    required this.name,
    required this.violated,
    required this.validations,
    required this.violations,
  });

  factory MonitorStatus.fromJson(Map<String, dynamic> json) => MonitorStatus(
        name: json['name'] as String? ?? '',
        violated: (json['state'] as String? ?? 'OK') == 'VIOLATED',
        validations: (json['validations'] as num? ?? 0).toInt(),
        violations: (json['violations'] as num? ?? 0).toInt(),
      );
}

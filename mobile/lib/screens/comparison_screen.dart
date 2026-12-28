import 'package:flutter/material.dart';

import '../app_scope.dart';
import '../models/analysis.dart';
import '../widgets/common.dart';
import '../widgets/model_colors.dart';
import '../widgets/xray_viewer.dart';

// doctor only: every model draws its boxes in its own colour; tap a model in the legend to hide or show it
class ComparisonScreen extends StatefulWidget {
  final Analysis analysis;

  const ComparisonScreen({super.key, required this.analysis});

  @override
  State<ComparisonScreen> createState() => _ComparisonScreenState();
}

class _ComparisonScreenState extends State<ComparisonScreen> {
  Future<Comparison>? _comparison;
  final Set<String> _hidden = {};

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _comparison ??= AppScope.of(context).analysis.compare(widget.analysis.id);
  }

  void _retry() => setState(() => _comparison = AppScope.of(context).analysis.compare(widget.analysis.id));

  void _toggle(String model) {
    setState(() {
      if (!_hidden.remove(model)) _hidden.add(model);
    });
  }

  static Color _agreementColor(String level) {
    switch (level) {
      case 'FULL':
        return Colors.green;
      case 'PARTIAL':
        return Colors.orange;
      default:
        return Colors.grey;
    }
  }

  // the boxes of the models that are not hidden, each in its model's colour
  Widget _viewer(Comparison comparison) {
    final bytes = widget.analysis.imageBytes!;
    if (comparison.models.isEmpty) {
      // older server: only the findings the models agree on
      final drawn = comparison.findings.where((f) => f.box != null).toList();
      return XRayViewer(
        imageBytes: bytes,
        boxes: drawn.map((f) => f.box!).toList(),
        labels: drawn.map((f) => '${f.agreementCount}/${comparison.totalModels}').toList(),
        confidences: drawn.map((f) => f.confidence).toList(),
      );
    }
    final boxes = <BoundingBox>[];
    final labels = <String>[];
    final confidences = <double>[];
    final colors = <Color>[];
    for (var i = 0; i < comparison.models.length; i++) {
      final model = comparison.models[i];
      if (_hidden.contains(model.name)) continue;
      for (final detection in model.detections) {
        if (detection.box == null) continue;
        boxes.add(detection.box!);
        labels.add(model.name);
        confidences.add(detection.confidence);
        colors.add(modelColor(i));
      }
    }
    return XRayViewer(imageBytes: bytes, boxes: boxes, labels: labels, confidences: confidences, colors: colors);
  }

  Widget _legend(Comparison comparison) {
    return Wrap(
      spacing: 8,
      runSpacing: 4,
      children: [
        for (var i = 0; i < comparison.models.length; i++)
          FilterChip(
            avatar: CircleAvatar(backgroundColor: modelColor(i), radius: 7),
            label: Text('${comparison.models[i].name} · ${comparison.models[i].detections.length}'),
            selected: !_hidden.contains(comparison.models[i].name),
            showCheckmark: false,
            tooltip: 'Show or hide the boxes of ${comparison.models[i].name}',
            onSelected: (_) => _toggle(comparison.models[i].name),
          ),
      ],
    );
  }

  // the colour dots of the models that found this fracture
  Widget _modelDots(Comparison comparison, ComparisonFinding finding) {
    final names = comparison.models.map((m) => m.name).toList();
    return Wrap(
      spacing: 4,
      children: [
        for (final model in finding.models)
          if (names.contains(model)) CircleAvatar(backgroundColor: modelColor(names.indexOf(model)), radius: 5),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    final bytes = widget.analysis.imageBytes;
    return Scaffold(
      appBar: AppBar(title: const Text('Model comparison')),
      body: FutureBuilder<Comparison>(
        future: _comparison,
        builder: (context, snapshot) {
          if (snapshot.connectionState != ConnectionState.done) {
            return const Center(child: CircularProgressIndicator());
          }
          if (snapshot.hasError) {
            return MessageView(icon: Icons.error_outline, message: snapshot.error.toString(), onRetry: _retry);
          }
          final comparison = snapshot.data!;
          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              if (bytes != null) AspectRatio(aspectRatio: 1, child: _viewer(comparison)),
              const SizedBox(height: 12),
              Text('${comparison.totalModels} models compared', style: Theme.of(context).textTheme.titleMedium),
              if (comparison.models.isNotEmpty) ...[
                const SizedBox(height: 8),
                _legend(comparison),
              ],
              const SizedBox(height: 12),
              Text('Where the models agree', style: Theme.of(context).textTheme.titleSmall),
              if (comparison.findings.isEmpty) const ListTile(title: Text('No model found a fracture')),
              for (final finding in comparison.findings)
                Card(
                  child: ListTile(
                    leading: Icon(Icons.circle, color: _agreementColor(finding.agreementLevel)),
                    title: Text('${finding.label} · ${(finding.confidence * 100).round()}%'),
                    subtitle: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text('Agreement: ${finding.agreementLevel.toLowerCase()} '
                            '(${finding.agreementCount} of ${comparison.totalModels})'),
                        const SizedBox(height: 4),
                        Row(children: [
                          _modelDots(comparison, finding),
                          const SizedBox(width: 6),
                          Flexible(child: Text(finding.models.join(', '))),
                        ]),
                      ],
                    ),
                    isThreeLine: true,
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}

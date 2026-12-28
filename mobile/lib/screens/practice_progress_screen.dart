import 'package:flutter/material.dart';

import '../app_scope.dart';
import '../models/practice.dart';
import '../widgets/common.dart';
import 'practice_screen.dart';

// student: how the practice went so far
class PracticeProgressScreen extends StatefulWidget {
  final bool visible;

  const PracticeProgressScreen({super.key, required this.visible});

  @override
  State<PracticeProgressScreen> createState() => _PracticeProgressScreenState();
}

class _PracticeProgressScreenState extends State<PracticeProgressScreen> {
  Future<PracticeProgress>? _progress;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (widget.visible) _progress ??= _load();
  }

  @override
  void didUpdateWidget(PracticeProgressScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    // reload every time the tab is opened, so new attempts show up
    if (widget.visible && !oldWidget.visible) setState(() => _progress = _load());
  }

  Future<PracticeProgress> _load() => AppScope.of(context).practice.progress();

  @override
  Widget build(BuildContext context) {
    final progress = _progress;
    if (progress == null) return const SizedBox.shrink();
    return FutureBuilder<PracticeProgress>(
      future: progress,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return MessageView(
            icon: Icons.cloud_off,
            message: snapshot.error.toString(),
            onRetry: () => setState(() => _progress = _load()),
          );
        }
        final data = snapshot.data!;
        if (data.total == 0) {
          return const MessageView(icon: Icons.school_outlined, message: 'No attempts yet: start in the Practice tab');
        }
        final text = Theme.of(context).textTheme;
        return RefreshIndicator(
          onRefresh: () async {
            final reload = _load();
            setState(() => _progress = reload);
            await reload;
          },
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('${data.correct} of ${data.total} correct', style: text.titleLarge),
                      const SizedBox(height: 8),
                      LinearProgressIndicator(value: data.correctShare, minHeight: 8),
                      const SizedBox(height: 8),
                      Text('Average overlap with the right box: ${(data.averageIou * 100).round()}%'),
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 8),
              for (final attempt in data.attempts)
                ListTile(
                  leading: Icon(Icons.circle, color: verdictColor(attempt.verdict)),
                  title: Text('X-ray #${attempt.caseId} · ${verdictLabel(attempt.verdict)}'),
                  subtitle: Text('Overlap ${(attempt.iou * 100).round()}% · ${formatDateTime(attempt.createdAt)}'),
                ),
            ],
          ),
        );
      },
    );
  }
}

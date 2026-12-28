import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../app_scope.dart';
import '../models/analysis.dart';
import '../models/practice.dart';
import '../services/api_client.dart';
import '../widgets/common.dart';
import '../widgets/image_fit.dart';

Color verdictColor(Verdict verdict) {
  switch (verdict) {
    case Verdict.correct:
      return Colors.green;
    case Verdict.close:
      return Colors.orange;
    case Verdict.wrong:
      return Colors.red;
  }
}

// student: draw a box where the fracture is (or say there is none), then see the right answer
class PracticeScreen extends StatefulWidget {
  const PracticeScreen({super.key});

  @override
  State<PracticeScreen> createState() => _PracticeScreenState();
}

class _PracticeScreenState extends State<PracticeScreen> {
  static const studentColor = Color(0xFFD500F9);
  static const expectedColor = Color(0xFF00C853);

  PracticeCase? _case;
  Uint8List? _bytes;
  Size? _imageSize;
  Object? _error;
  bool _loading = false;
  bool _sending = false;

  Offset? _start;
  Rect? _drawn; // on the screen, while the student draws
  ImageFit? _fit;
  PracticeResult? _result;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_case == null && !_loading && _error == null) _next();
  }

  Future<void> _next() async {
    setState(() {
      _loading = true;
      _error = null;
      _result = null;
      _drawn = null;
    });
    try {
      final practice = AppScope.of(context).practice;
      final next = await practice.next();
      final bytes = await practice.image(next);
      final image = await decodeImageFromList(bytes);
      final size = Size(image.width.toDouble(), image.height.toDouble());
      image.dispose();
      if (!mounted) return;
      setState(() {
        _case = next;
        _bytes = bytes;
        _imageSize = size;
      });
    } catch (e) {
      if (mounted) setState(() => _error = e);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _answer({required bool noFracture}) async {
    final practiceCase = _case;
    final fit = _fit;
    final size = _imageSize;
    if (practiceCase == null || size == null) return;
    BoundingBox? box;
    if (!noFracture) {
      if (_drawn == null || fit == null) return;
      box = fit.toImage(_drawn!, size);
    }
    setState(() => _sending = true);
    try {
      final result = await AppScope.of(context).practice.answer(practiceCase, box);
      if (mounted) setState(() => _result = result);
    } catch (e) {
      if (mounted) showError(context, e);
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  bool get _hasBox => _drawn != null && _drawn!.width > 8 && _drawn!.height > 8;

  String _errorMessage(Object error) {
    if (error is ApiException && error.status == 404) {
      return 'There are no practice X-rays on the server yet';
    }
    return error.toString();
  }

  @override
  Widget build(BuildContext context) {
    if (_loading && _case == null) return const Center(child: CircularProgressIndicator());
    final error = _error;
    if (error != null) {
      return MessageView(icon: Icons.school_outlined, message: _errorMessage(error), onRetry: _next);
    }
    final bytes = _bytes;
    final size = _imageSize;
    if (bytes == null || size == null) return const SizedBox.shrink();
    final result = _result;
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Text(
          result == null
              ? 'Draw a box around the fracture with your finger, or tap "No fracture".'
              : 'Your box is purple, the right answer is green.',
          style: Theme.of(context).textTheme.bodyMedium,
        ),
        const SizedBox(height: 8),
        AspectRatio(aspectRatio: 1, child: _image(bytes, size, result)),
        const SizedBox(height: 12),
        if (result == null)
          Row(
            children: [
              Expanded(
                child: OutlinedButton(
                  onPressed: _sending ? null : () => _answer(noFracture: true),
                  child: const Text('No fracture'),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: FilledButton(
                  onPressed: _sending || !_hasBox ? null : () => _answer(noFracture: false),
                  child: Text(_sending ? 'Checking...' : 'Check my box'),
                ),
              ),
            ],
          )
        else ...[
          Card(
            child: ListTile(
              leading: Icon(Icons.circle, color: verdictColor(result.verdict)),
              title: Text(verdictLabel(result.verdict)),
              subtitle: Text(result.fractureExpected
                  ? 'Overlap with the right box: ${(result.iou * 100).round()}% (50% or more is correct)'
                  : 'There was no fracture on this X-ray'),
            ),
          ),
          const SizedBox(height: 8),
          FilledButton.icon(
            onPressed: _loading ? null : _next,
            icon: const Icon(Icons.navigate_next),
            label: const Text('Next X-ray'),
          ),
        ],
      ],
    );
  }

  Widget _image(Uint8List bytes, Size size, PracticeResult? result) {
    return ClipRRect(
      borderRadius: BorderRadius.circular(12),
      child: ColoredBox(
        color: Colors.black,
        child: LayoutBuilder(
          builder: (context, constraints) {
            final fit = ImageFit.contain(size, Size(constraints.maxWidth, constraints.maxHeight));
            _fit = fit;
            final boxes = <(Rect, Color)>[
              if (result != null) ...[
                for (final box in result.expected) (fit.toScreen(box), expectedColor),
                if (result.studentBox != null) (fit.toScreen(result.studentBox!), studentColor),
              ] else if (_drawn != null)
                (_drawn!, studentColor),
            ];
            return GestureDetector(
              onPanStart: result != null
                  ? null
                  : (details) => setState(() {
                        _start = details.localPosition;
                        _drawn = Rect.fromPoints(details.localPosition, details.localPosition);
                      }),
              onPanUpdate: result != null
                  ? null
                  : (details) => setState(() => _drawn = Rect.fromPoints(_start!, details.localPosition)),
              child: Stack(
                fit: StackFit.expand,
                children: [
                  Image.memory(bytes, fit: BoxFit.contain, gaplessPlayback: true),
                  CustomPaint(painter: _BoxesPainter(boxes)),
                ],
              ),
            );
          },
        ),
      ),
    );
  }
}

class _BoxesPainter extends CustomPainter {
  final List<(Rect, Color)> boxes;

  _BoxesPainter(this.boxes);

  @override
  void paint(Canvas canvas, Size size) {
    for (final (rect, color) in boxes) {
      canvas.drawRect(
        rect,
        Paint()
          ..color = color
          ..style = PaintingStyle.stroke
          ..strokeWidth = 3,
      );
    }
  }

  @override
  bool shouldRepaint(_BoxesPainter old) => true;
}

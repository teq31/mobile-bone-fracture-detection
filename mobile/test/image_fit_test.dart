import 'dart:ui';

import 'package:bone_fracture_app/models/analysis.dart';
import 'package:bone_fracture_app/widgets/image_fit.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  const box = BoundingBox(x: 100, y: 50, width: 200, height: 100);

  test('wide image in a square area: scaled to the width, centred vertically', () {
    final fit = ImageFit.contain(const Size(800, 400), const Size(400, 400));

    expect(fit.scale, 0.5);
    expect(fit.toScreen(box), const Rect.fromLTWH(50, 125, 100, 50));
  });

  test('tall image in a square area: scaled to the height, centred horizontally', () {
    final fit = ImageFit.contain(const Size(300, 600), const Size(400, 400));

    expect(fit.toScreen(const BoundingBox(x: 0, y: 0, width: 300, height: 600)),
        const Rect.fromLTWH(100, 0, 200, 400));
  });

  test('empty area draws nothing', () {
    expect(ImageFit.contain(const Size(10, 10), Size.zero).scale, 0);
  });

  test('a box drawn on the screen goes back to image pixels', () {
    // 800x400 image in a 400x400 area: scale 0.5, 100 px of black above
    final fit = ImageFit.contain(const Size(800, 400), const Size(400, 400));

    final box = fit.toImage(const Rect.fromLTWH(50, 150, 100, 50), const Size(800, 400));

    expect(box.x, 100);
    expect(box.y, 100);
    expect(box.width, 200);
    expect(box.height, 100);
  });

  test('a box drawn past the image is cut to the image', () {
    final fit = ImageFit.contain(const Size(800, 400), const Size(400, 400));

    final box = fit.toImage(const Rect.fromLTWH(350, 50, 100, 100), const Size(800, 400));

    expect(box.x, 700);
    expect(box.y, 0);
    expect(box.width, 100);
    expect(box.height, 100);
  });
}

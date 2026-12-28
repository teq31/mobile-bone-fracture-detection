import 'dart:math';
import 'dart:ui';

import '../models/analysis.dart';

// maps a box from image pixels to the screen (BoxFit.contain)
class ImageFit {
  final double scale;
  final Offset offset;

  const ImageFit._(this.scale, this.offset);

  factory ImageFit.contain(Size imageSize, Size area) {
    if (imageSize.isEmpty || area.isEmpty) {
      return const ImageFit._(0, Offset.zero);
    }
    final scale = min(area.width / imageSize.width, area.height / imageSize.height);
    final drawn = Size(imageSize.width * scale, imageSize.height * scale);
    return ImageFit._(scale, Offset((area.width - drawn.width) / 2, (area.height - drawn.height) / 2));
  }

  Rect toScreen(BoundingBox box) =>
      Rect.fromLTWH(offset.dx + box.x * scale, offset.dy + box.y * scale, box.width * scale, box.height * scale);

  // the other way: a box drawn on the screen back to image pixels, cut to the image
  BoundingBox toImage(Rect rect, Size imageSize) {
    if (scale == 0) return const BoundingBox(x: 0, y: 0, width: 0, height: 0);
    final left = ((rect.left - offset.dx) / scale).clamp(0.0, imageSize.width);
    final top = ((rect.top - offset.dy) / scale).clamp(0.0, imageSize.height);
    final right = ((rect.right - offset.dx) / scale).clamp(0.0, imageSize.width);
    final bottom = ((rect.bottom - offset.dy) / scale).clamp(0.0, imageSize.height);
    return BoundingBox(x: left, y: top, width: right - left, height: bottom - top);
  }
}

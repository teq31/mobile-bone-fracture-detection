import 'package:bone_fracture_app/widgets/model_colors.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('the first models get different colours', () {
    final colours = {for (var i = 0; i < modelPalette.length; i++) modelColor(i)};

    expect(colours.length, modelPalette.length);
  });

  test('a model keeps its colour', () {
    expect(modelColor(1), modelColor(1));
  });

  test('more models than colours start again from the first', () {
    expect(modelColor(modelPalette.length), modelColor(0));
  });

  test('no model is drawn in the red of a normal analysis', () {
    expect(modelPalette, isNot(contains(const Color(0xFFFF3B30))));
  });
}

import 'package:flutter/material.dart';

// one colour per model in the comparison, by the model's place in the list the server sends
// (always the same order), so the doctor can tell which model drew which box.
// Red is left out: it is the colour of the boxes on a normal analysis.
const List<Color> modelPalette = [
  Color(0xFF2979FF), // blue
  Color(0xFFFF9100), // orange
  Color(0xFF00C853), // green
  Color(0xFFD500F9), // purple
  Color(0xFF00B8D4), // cyan
  Color(0xFFFFD600), // yellow
];

Color modelColor(int index) => modelPalette[index % modelPalette.length];

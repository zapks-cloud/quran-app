// Renders the launcher icon master (1024px). Run:
//   flutter test tool/icon_test.dart --update-goldens
// then tool/make_icons.py resizes it into the Android/iOS icon sets.
import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';

import '../test/helpers.dart';

void main() {
  setUpAll(loadAppFonts);
  testWidgets('icon', (t) async {
    await t.binding.setSurfaceSize(const Size(512, 512));
    t.view.devicePixelRatio = 2.0;
    await t.pumpWidget(Directionality(
      textDirection: TextDirection.rtl,
      child: Container(
        color: const Color(0xFF1E2A44),
        alignment: Alignment.center,
        child: Container(
          width: 380,
          height: 380,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: Border.all(color: const Color(0xFFFF6B1A), width: 14),
          ),
          child: const Text('القرآن',
              style: TextStyle(
                  fontFamily: 'Amiri',
                  fontWeight: FontWeight.w700,
                  fontSize: 120,
                  height: 1.2,
                  color: Color(0xFFF5F2EA))),
        ),
      ),
    ));
    await expectLater(find.byType(Container).first, matchesGoldenFile('icon_master.png'));
  });
}

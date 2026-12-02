// Live check against alquran.cloud: all 114 surahs (text + audio, 5 reciters).
// Run: dart run tool/check_all.dart
import 'dart:io';

import 'package:quran_app/data/api.dart';
import 'package:quran_app/data/arabic.dart';
import 'package:quran_app/data/surahs.dart';

Future<void> main() async {
  final api = QuranApi();
  final problems = <String>[];
  var textOk = 0, audioOk = 0, audioMissing = 0;

  Future<void> one(int n) async {
    final s = kSurahs[n - 1];
    try {
      final t = await _retry(() => api.surahText(n));
      if (t.length != s.ayahs) {
        problems.add('surah $n: ${t.length} ayahs, expected ${s.ayahs}');
      } else if (t.any((a) => a.text.trim().isEmpty)) {
        problems.add('surah $n: empty ayah text');
      } else if (n != 1 &&
          normalizeArabic(t.first.text).startsWith('بسم الله الرحمن')) {
        problems.add('surah $n: basmala not stripped from ayah 1');
      } else {
        textOk++;
      }
    } catch (e) {
      problems.add('surah $n text failed: $e');
    }
    for (final r in kReciters) {
      try {
        final m = await _retry(() => api.surahAudio(n, r.id));
        final missing = [for (var i = 1; i <= s.ayahs; i++) if (m[i] == null) i];
        if (missing.isEmpty) {
          audioOk++;
        } else {
          audioMissing++;
          problems.add('surah $n ${r.id}: no audio for ayahs $missing');
        }
      } catch (e) {
        problems.add('surah $n ${r.id} audio failed: $e');
      }
    }
  }

  const batch = 6;
  for (var start = 1; start <= 114; start += batch) {
    await Future.wait([
      for (var n = start; n < start + batch && n <= 114; n++) one(n),
    ]);
  }
  stdout.writeln('text ok: $textOk/114');
  stdout.writeln('audio ok: $audioOk/${114 * kReciters.length} (incomplete: $audioMissing)');
  stdout.writeln('105 text: ${(await api.surahText(105)).map((a) => a.n).toList()}');
  stdout.writeln('problems: ${problems.length}');
  for (final p in problems) {
    stdout.writeln('  $p');
  }
  api.close();
  exit(problems.isEmpty ? 0 : 1);
}

Future<T> _retry<T>(Future<T> Function() f) async {
  Object? last;
  for (var i = 0; i < 3; i++) {
    try {
      return await f();
    } catch (e) {
      last = e;
      await Future<void>.delayed(const Duration(milliseconds: 600));
    }
  }
  throw last!;
}

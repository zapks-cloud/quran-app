import 'package:flutter_test/flutter_test.dart';
import 'package:quran_app/data/arabic.dart';
import 'package:quran_app/data/surahs.dart';

List<int> search(String q) {
  final nq = normalizeArabic(q);
  return kSurahs
      .where((s) => normalizeArabic(s.name).contains(nq) || s.n.toString() == nq)
      .map((s) => s.n)
      .toList();
}

void main() {
  test('114 surahs, ayah total 6236', () {
    expect(kSurahs.length, 114);
    expect(kSurahs.fold<int>(0, (a, s) => a + s.ayahs), 6236);
    expect(kSurahs[104].name, 'الفيل');
  });

  test('search ignores tashkeel, alef/ya/ta marbuta forms, digits', () {
    expect(search('بقر'), [2]);
    expect(search('البَقَرَة'), [2]);
    expect(search('فاتحه'), [1]);
    expect(search('الفاتحة'), [1]);
    expect(search('اخلاص'), [112]);
    expect(search('الإخلاص'), [112]);
    expect(search('١٠٥'), [105]);
    expect(search('105'), [105]);
    expect(search('ابراهيم'), [14]);
    expect(search('زززز'), isEmpty);
  });

  test('basmala is stripped from ayah 1 except surah 1 and 9', () {
    const raw = 'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ الٓمٓ';
    expect(stripBasmala(raw, 2), 'الٓمٓ');
    expect(stripBasmala(raw, 1), raw);
    expect(stripBasmala(raw, 9), raw);
    expect(stripBasmala('ٱلْحَمْدُ لِلَّهِ', 2), 'ٱلْحَمْدُ لِلَّهِ');
    expect(stripBasmala('بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ', 2),
        'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ');
  });

  test('Arabic digits', () {
    expect(toAr(286), '٢٨٦');
    expect(ayahCountLabel(2), 'آيتان');
    expect(ayahCountLabel(5), '٥ آيات');
    expect(ayahCountLabel(286), '٢٨٦ آية');
  });
}

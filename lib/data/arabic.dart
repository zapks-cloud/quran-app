// Arabic text helpers (pure Dart, no Flutter imports).

final RegExp _marks = RegExp(
    r'[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u200C-\u200F\uFEFF]');

const _arDigits = '٠١٢٣٤٥٦٧٨٩';

/// Latin digits -> Arabic-Indic digits.
String toAr(int n) => n
    .toString()
    .split('')
    .map((c) {
      final d = int.tryParse(c);
      return d == null ? c : _arDigits[d];
    })
    .join();

/// Normalizes text for search: removes tashkeel and tatweel, unifies alef
/// forms, ya, ta marbuta, converts Arabic digits to Latin, collapses spaces.
String normalizeArabic(String s) {
  var out = s.replaceAll(_marks, '');
  out = out
      .replaceAll(RegExp('[أإآٱ]'), 'ا')
      .replaceAll('ى', 'ي')
      .replaceAll('ة', 'ه');
  final b = StringBuffer();
  for (final r in out.runes) {
    final c = String.fromCharCode(r);
    final i = _arDigits.indexOf(c);
    b.write(i >= 0 ? '$i' : c);
  }
  return b.toString().replaceAll(RegExp(r'\s+'), ' ').trim();
}

/// Removes the basmala from the start of the first ayah text (all surahs
/// except 1 and 9). Matching ignores diacritics and alef variants, so it works
/// with the Uthmani script. Returns the text unchanged if it does not start
/// with the basmala.
String stripBasmala(String text, int surah) {
  if (surah == 1 || surah == 9) return text;
  const target = 'بسماللهالرحمنالرحيم';
  var ti = 0;
  var i = 0;
  while (i < text.length && ti < target.length) {
    final ch = text[i];
    if (_marks.hasMatch(ch) || ch == ' ') {
      i++;
      continue;
    }
    final c = 'ٱأإآ'.contains(ch) ? 'ا' : ch;
    if (c != target[ti]) return text;
    ti++;
    i++;
  }
  if (ti < target.length) return text;
  while (i < text.length && (_marks.hasMatch(text[i]) || text[i] == ' ')) {
    i++;
  }
  final rest = text.substring(i).trim();
  return rest.isEmpty ? text : rest;
}

String ayahCountLabel(int n) {
  if (n == 1) return 'آية واحدة';
  if (n == 2) return 'آيتان';
  if (n <= 10) return '${toAr(n)} آيات';
  return '${toAr(n)} آية';
}

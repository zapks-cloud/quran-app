import 'dart:convert';

import 'package:http/http.dart' as http;

import 'arabic.dart';

class Reciter {
  final String id;
  final String name;
  const Reciter(this.id, this.name);
}

const List<Reciter> kReciters = [
  Reciter('ar.alafasy', 'مشاري العفاسي'),
  Reciter('ar.husary', 'محمود خليل الحصري'),
  Reciter('ar.minshawi', 'محمد صديق المنشاوي'),
  Reciter('ar.abdulbasitmurattal', 'عبد الباسط عبد الصمد (مرتل)'),
  Reciter('ar.abdurrahmaansudais', 'عبد الرحمن السديس'),
];

class Ayah {
  final int n;
  final String text;
  const Ayah(this.n, this.text);
}

class ApiException implements Exception {
  final String message;
  ApiException(this.message);
  @override
  String toString() => 'ApiException: $message';
}

/// alquran.cloud client with in-memory caching (a surah is fetched once per
/// session). Pure Dart so it can be exercised from a plain `dart` script.
class QuranApi {
  QuranApi({http.Client? client}) : _client = client ?? http.Client();

  final http.Client _client;
  static const String base = 'https://api.alquran.cloud/v1';
  static const Duration timeout = Duration(seconds: 20);
  Duration retryDelay = const Duration(milliseconds: 700);

  final Map<int, List<Ayah>> _text = {};
  final Map<String, Map<int, String>> _audio = {};

  Future<List<dynamic>> _ayahList(String path) async {
    http.Response? r;
    Object? err;
    // One quick retry for rate limiting (429) and transient server errors.
    for (var attempt = 0; attempt < 3; attempt++) {
      try {
        r = await _client.get(Uri.parse('$base$path')).timeout(timeout);
        err = null;
        if (r.statusCode == 200) break;
        if (r.statusCode != 429 && r.statusCode < 500) break;
      } catch (e) {
        err = e;
      }
      if (attempt < 2) {
        await Future<void>.delayed(retryDelay * (attempt + 1));
      }
    }
    if (err != null || r == null) throw ApiException('network: $err');
    if (r.statusCode != 200) throw ApiException('HTTP ${r.statusCode}');
    final dynamic j;
    try {
      j = jsonDecode(utf8.decode(r.bodyBytes));
    } catch (_) {
      throw ApiException('invalid JSON');
    }
    final data = (j is Map) ? j['data'] : null;
    final list = (data is Map) ? data['ayahs'] : null;
    if (list is! List || list.isEmpty) throw ApiException('empty response');
    return list;
  }

  Future<List<Ayah>> surahText(int n) async {
    final cached = _text[n];
    if (cached != null) return cached;
    final list = await _ayahList('/surah/$n/quran-uthmani');
    final out = <Ayah>[];
    for (var i = 0; i < list.length; i++) {
      final a = list[i];
      if (a is! Map) continue;
      final num = (a['numberInSurah'] is int) ? a['numberInSurah'] as int : i + 1;
      var text = (a['text'] ?? '').toString();
      if (i == 0) text = stripBasmala(text, n);
      out.add(Ayah(num, text));
    }
    if (out.isEmpty) throw ApiException('no ayahs');
    return _text[n] = out;
  }

  /// ayah number -> audio URL. Ayahs without audio are simply absent.
  Future<Map<int, String>> surahAudio(int n, String reciter) async {
    final key = '$n/$reciter';
    final cached = _audio[key];
    if (cached != null) return cached;
    final list = await _ayahList('/surah/$n/$reciter');
    final map = <int, String>{};
    for (var i = 0; i < list.length; i++) {
      final a = list[i];
      if (a is! Map) continue;
      final num = (a['numberInSurah'] is int) ? a['numberInSurah'] as int : i + 1;
      String? url;
      final u = a['audio'];
      if (u is String && u.isNotEmpty) {
        url = u;
      } else if (a['audioSecondary'] is List) {
        for (final s in a['audioSecondary'] as List) {
          if (s is String && s.isNotEmpty) {
            url = s;
            break;
          }
        }
      }
      if (url != null) map[num] = url;
    }
    return _audio[key] = map;
  }

  void close() => _client.close();
}

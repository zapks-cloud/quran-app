import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:just_audio/just_audio.dart';
import 'package:quran_app/data/api.dart';
import 'package:quran_app/installer.dart';

/// Serves recorded alquran.cloud responses (test/fixtures). Surahs without a
/// fixture return 404 so error states can be exercised.
MockClient fixtureClient({Set<int> failing = const {}, List<String>? log}) {
  return MockClient((req) async {
    log?.add(req.url.path);
    final m = RegExp(r'/v1/surah/(\d+)/(.+)$').firstMatch(req.url.path);
    if (m == null) return http.Response('{}', 404);
    final n = int.parse(m.group(1)!);
    final kind = m.group(2)!;
    if (failing.contains(n)) return http.Response('{}', 500);
    final f = File('test/fixtures/${kind == 'quran-uthmani' ? 'text' : 'audio'}_$n.json');
    if (!f.existsSync()) return http.Response('{}', 404);
    var body = f.readAsStringSync();
    if (kind != 'quran-uthmani' && kind != 'ar.alafasy') {
      body = body.replaceAll('ar.alafasy', kind);
    }
    return http.Response.bytes(utf8.encode(body), 200);
  });
}

QuranApi fixtureApi({Set<int> failing = const {}, List<String>? log}) {
  final api = QuranApi(client: fixtureClient(failing: failing, log: log));
  api.retryDelay = Duration.zero;
  return api;
}

Future<void> loadAppFonts() async {
  Future<void> load(String family, List<String> files) async {
    final l = FontLoader(family);
    for (final f in files) {
      l.addFont(Future.value(ByteData.sublistView(File(f).readAsBytesSync())));
    }
    await l.load();
  }

  final root = Platform.environment['FLUTTER_ROOT'] ??
      File(Platform.resolvedExecutable).parent.parent.parent.parent.path;
  final icons =
      File('$root/bin/cache/artifacts/material_fonts/MaterialIcons-Regular.otf');
  if (icons.existsSync()) await load('MaterialIcons', [icons.path]);
  await load('Amiri', ['assets/fonts/Amiri-400.ttf', 'assets/fonts/Amiri-700.ttf']);
  await load('NotoNaskhArabic',
      ['assets/fonts/NotoNaskhArabic-400.ttf', 'assets/fonts/NotoNaskhArabic-600.ttf']);
}

/// In-memory stand-in for the audio player: records URLs, never touches a
/// platform channel.
class FakePlayer extends AudioPlayer {
  FakePlayer() : super();
  final List<String> urls = [];
  final _state = StreamController<ProcessingState>.broadcast();
  ProcessingState _ps = ProcessingState.idle;
  bool failNext = false;

  @override
  Stream<ProcessingState> get processingStateStream => _state.stream;
  @override
  ProcessingState get processingState => _ps;
  @override
  AudioSource? get audioSource => urls.isEmpty ? null : AudioSource.uri(Uri.parse(urls.last));
  @override
  Duration get position => const Duration(seconds: 3);
  @override
  Duration? get duration => const Duration(seconds: 10);
  @override
  Stream<Duration> get positionStream =>
      Stream<Duration>.value(const Duration(seconds: 3));

  @override
  Future<Duration?> setUrl(String url,
      {Map<String, String>? headers,
      Duration? initialPosition,
      bool preload = true,
      dynamic tag}) async {
    if (failNext) {
      failNext = false;
      throw PlayerException(0, 'fake failure', null);
    }
    urls.add(url);
    _ps = ProcessingState.ready;
    return const Duration(seconds: 10);
  }

  @override
  Future<void> play() async {}
  @override
  Future<void> pause() async {}
  @override
  Future<void> stop() async {}
  @override
  Future<void> dispose() async {
    await _state.close();
  }

  /// Simulates the current ayah finishing.
  void finish() {
    _ps = ProcessingState.completed;
    _state.add(ProcessingState.completed);
  }
}

class FakeInstaller implements Installer {
  FakeInstaller({this.supported = true, this.code = 1, this.result = InstallResult.started, String? dir})
      : dir = dir ?? Directory.systemTemp.createTempSync('qapk').path;
  @override
  final bool supported;
  final int code;
  final String dir;
  InstallResult result;
  final List<String> installed = [];
  @override
  Future<AppVersion> appVersion() async => AppVersion(code, '1.0.0');
  @override
  Future<String> downloadDir() async => dir;
  @override
  Future<InstallResult> install(String apkPath) async {
    installed.add(apkPath);
    return result;
  }
}

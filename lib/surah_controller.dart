import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:just_audio/just_audio.dart';

import 'data/api.dart';
import 'data/arabic.dart';
import 'data/store.dart';
import 'data/surahs.dart';

/// State and playback logic for the surah page.
class SurahController extends ChangeNotifier {
  SurahController(this.api, this.store, this.surah,
      {int? ayah, AudioPlayer? player})
      : player = player ?? AudioPlayer(),
        reciter = store.reciter,
        _wantedAyah = ayah {
    _sub = this.player.processingStateStream.listen((s) {
      if (s == ProcessingState.completed) _onCompleted();
    });
    load(surah, ayah: ayah);
  }

  final QuranApi api;
  final Store store;
  final AudioPlayer player;
  StreamSubscription<ProcessingState>? _sub;

  int surah;
  String reciter;
  List<Ayah> ayahs = const [];
  bool loading = true;
  bool failed = false;
  int cur = 1;
  bool playing = false;
  bool playAll = false;
  String status = '';
  bool statusError = false;
  final Map<int, String> ayahErrors = {};
  Map<int, String> _urls = {};
  bool _urlsLoaded = false;
  int _token = 0;
  int? _wantedAyah;
  bool _disposed = false;

  /// Bumped when the cursor should be scrolled into view.
  int scrollTick = 0;
  int scrollTarget = 1;

  SurahInfo get info => kSurahs[surah - 1];

  void _set(String msg, {bool error = false}) {
    status = msg;
    statusError = error;
  }

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  Future<void> load(int n, {int? ayah, bool autoplay = false}) async {
    final token = ++_token;
    await _stop();
    surah = n;
    loading = true;
    failed = false;
    ayahs = const [];
    ayahErrors.clear();
    _urls = {};
    _urlsLoaded = false;
    playAll = false;
    cur = 1;
    _set('');
    _notify();
    try {
      final list = await api.surahText(n);
      if (token != _token) return;
      ayahs = list;
    } catch (_) {
      if (token != _token) return;
      loading = false;
      failed = true;
      _notify();
      return;
    }
    loading = false;
    final lr = store.lastRead;
    final want = ayah ?? _wantedAyah ?? ((lr != null && lr.surah == n) ? lr.ayah : 1);
    _wantedAyah = null;
    cur = want.clamp(1, ayahs.length);
    store.setLastRead(n, cur);
    _set('الآية ${toAr(cur)} من ${toAr(ayahs.length)}');
    if (cur > 1) {
      scrollTarget = cur;
      scrollTick++;
    }
    _notify();
    if (autoplay) {
      playAll = true;
      await playAyah(1);
    }
  }

  Future<void> retry() => load(surah, ayah: cur);

  Future<bool> _loadAudio(int token) async {
    try {
      final m = await api.surahAudio(surah, reciter);
      if (token != _token) return false;
      _urls = m;
      _urlsLoaded = true;
      return true;
    } catch (_) {
      if (token != _token) return false;
      _set('تعذّر تحميل التلاوة، تحقق من الاتصال وحاول مرة أخرى', error: true);
      return false;
    }
  }

  Future<void> playAyah(int n) async {
    if (loading || failed || n < 1 || n > ayahs.length) return;
    final token = _token;
    final reciterAtStart = reciter;
    cur = n;
    store.setLastRead(surah, n);
    ayahErrors.remove(n);
    scrollTarget = n;
    scrollTick++;
    if (!_urlsLoaded) {
      _set('جارٍ تحميل التلاوة…');
      _notify();
      final ok = await _loadAudio(token);
      if (token != _token) return;
      if (!ok) {
        playing = false;
        playAll = false;
        _notify();
        return;
      }
    }
    if (cur != n || reciterAtStart != reciter) return;
    final url = _urls[n];
    if (url == null) {
      playing = false;
      playAll = false;
      ayahErrors[n] = 'التلاوة غير متوفرة لهذه الآية';
      _set('التلاوة غير متوفرة لهذه الآية', error: true);
      _notify();
      return;
    }
    playing = true;
    _set('الآية ${toAr(n)} من ${toAr(ayahs.length)}');
    _notify();
    try {
      await player.setUrl(url);
      if (token != _token || cur != n) return;
      unawaited(player.play());
    } catch (_) {
      if (token != _token || cur != n) return;
      playing = false;
      playAll = false;
      ayahErrors[n] = 'تعذّر تشغيل تلاوة هذه الآية';
      _set('تعذّر تشغيل تلاوة هذه الآية، يمكنك المتابعة بالآيات الأخرى',
          error: true);
      _notify();
    }
  }

  void _onCompleted() {
    if (loading || failed) return;
    if (playAll) {
      if (cur < ayahs.length) {
        playAyah(cur + 1);
      } else if (surah < 114) {
        load(surah + 1, ayah: 1, autoplay: true);
      } else {
        playing = false;
        playAll = false;
        _notify();
      }
    } else {
      playing = false;
      _notify();
    }
  }

  Future<void> togglePlay() async {
    if (loading || failed) return;
    if (playing) {
      await player.pause();
      playing = false;
      playAll = false;
      _notify();
      return;
    }
    if (player.audioSource != null &&
        player.processingState != ProcessingState.completed &&
        _urls[cur] != null &&
        player.position > Duration.zero) {
      playing = true;
      _notify();
      unawaited(player.play());
      return;
    }
    await playAyah(cur);
  }

  Future<void> toggleAyah(int n) async {
    if (playing && cur == n) {
      await togglePlay();
    } else {
      playAll = false;
      await playAyah(n);
    }
  }

  void selectAyah(int n) {
    if (loading || failed || playing) return;
    cur = n;
    store.setLastRead(surah, n);
    _set('الآية ${toAr(n)} من ${toAr(ayahs.length)}');
    _notify();
  }

  Future<void> next() => playAyah(cur + 1);
  Future<void> prev() => playAyah(cur - 1);

  Future<void> togglePlayAll() async {
    if (loading || failed) return;
    if (playAll) {
      playAll = false;
      _notify();
      return;
    }
    playAll = true;
    _notify();
    if (!playing) await playAyah(cur);
  }

  /// Changing the reciter continues from the same ayah.
  Future<void> setReciter(String id) async {
    if (id == reciter) return;
    reciter = id;
    await store.setReciter(id);
    final wasPlaying = playing;
    _urls = {};
    _urlsLoaded = false;
    _notify();
    if (wasPlaying) {
      await playAyah(cur);
    }
  }

  Future<void> _stop() async {
    playing = false;
    try {
      await player.stop();
    } catch (_) {}
  }

  @override
  void dispose() {
    _disposed = true;
    _token++;
    _sub?.cancel();
    player.dispose();
    super.dispose();
  }
}

import 'package:material_ui/material_ui.dart';

import 'data/api.dart';
import 'data/arabic.dart';
import 'surah_controller.dart';
import 'theme.dart';
import 'widgets.dart';

const String kBasmala = 'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ';

class SurahPage extends StatefulWidget {
  const SurahPage({super.key, required this.controller, required this.onBack});
  final SurahController controller;
  final VoidCallback onBack;

  @override
  State<SurahPage> createState() => _SurahPageState();
}

class _SurahPageState extends State<SurahPage> {
  final _scroll = ScrollController();
  final Map<int, GlobalKey> _keys = {};
  int _lastTick = 0;
  int _lastSurah = 0;

  SurahController get c => widget.controller;

  @override
  void initState() {
    super.initState();
    c.addListener(_onChange);
    _lastSurah = c.surah;
  }

  void _onChange() {
    if (c.surah != _lastSurah) {
      _lastSurah = c.surah;
      _keys.clear();
      if (_scroll.hasClients) _scroll.jumpTo(0);
    }
    if (c.scrollTick != _lastTick) {
      _lastTick = c.scrollTick;
      final target = c.scrollTarget;
      WidgetsBinding.instance.addPostFrameCallback((_) {
        final ctx = _keys[target]?.currentContext;
        if (ctx != null && mounted) {
          Scrollable.ensureVisible(ctx,
              duration: const Duration(milliseconds: 350),
              alignment: 0.3,
              curve: Curves.easeOut);
        }
      });
    }
  }

  @override
  void dispose() {
    c.removeListener(_onChange);
    _scroll.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) {
        final info = c.info;
        return Column(
          children: [
            _SurahHeader(
                n: c.surah, name: info.name, onBack: widget.onBack),
            Expanded(
              child: c.loading
                  ? Center(
                      child: SizedBox(
                        width: 36,
                        height: 36,
                        child: CircularProgressIndicator(
                            key: const ValueKey('loading'),
                            color: AppColors.orange,
                            strokeWidth: 3),
                      ),
                    )
                  : c.failed
                      ? _ErrorView(onRetry: c.retry)
                      : _body(context, p),
            ),
            if (!c.loading && !c.failed) _PlayerBar(c: c),
          ],
        );
      },
    );
  }

  Widget _body(BuildContext context, Pal p) {
    final info = c.info;
    final showBasmala = c.surah != 1 && c.surah != 9;
    return SingleChildScrollView(
      controller: _scroll,
      padding: const EdgeInsets.fromLTRB(16, 20, 16, 24),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('سورة ${info.name}',
              textAlign: TextAlign.center,
              style: TextStyle(
                  fontFamily: 'Amiri',
                  fontWeight: FontWeight.w700,
                  fontSize: 38,
                  height: 1.5,
                  color: p.text)),
          Text(
            '${ayahCountLabel(info.ayahs)} · ${info.makki ? 'مكية' : 'مدنية'}',
            textAlign: TextAlign.center,
            style: TextStyle(fontSize: 16, color: p.subtext),
          ),
          const SizedBox(height: 18),
          if (showBasmala)
            Padding(
              padding: const EdgeInsets.only(bottom: 18),
              child: Text(kBasmala,
                  key: const ValueKey('basmala'),
                  textAlign: TextAlign.center,
                  style: TextStyle(
                      fontFamily: 'Amiri',
                      fontSize: 28,
                      height: 2.0,
                      color: p.text)),
            ),
          for (final a in c.ayahs) _AyahCard(a: a, c: c, k: _keys.putIfAbsent(a.n, () => GlobalKey())),
        ],
      ),
    );
  }
}

class _SurahHeader extends StatelessWidget {
  const _SurahHeader(
      {required this.n, required this.name, required this.onBack});
  final int n;
  final String name;
  final VoidCallback onBack;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    return Container(
      color: p.bar,
      padding: EdgeInsets.only(top: MediaQuery.of(context).padding.top),
      child: SizedBox(
        height: 64,
        child: Stack(
          alignment: Alignment.center,
          children: [
            Align(
              // Right side in RTL: surah number in a circle.
              alignment: AlignmentDirectional.centerStart,
              child: Padding(
                padding: const EdgeInsetsDirectional.only(start: 16),
                child: NumCircle(n, size: 38, onBar: true),
              ),
            ),
            Text(name,
                style: TextStyle(
                    fontFamily: 'Amiri',
                    fontWeight: FontWeight.w700,
                    fontSize: 26,
                    color: p.onBar)),
            Align(
              alignment: AlignmentDirectional.centerEnd,
              child: IconButton(
                key: const ValueKey('back'),
                tooltip: 'رجوع',
                onPressed: onBack,
                icon: Icon(Icons.arrow_back, color: p.onBar),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ErrorView extends StatelessWidget {
  const _ErrorView({required this.onRetry});
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.cloud_off, size: 44, color: p.subtext),
          const SizedBox(height: 12),
          Text('تعذّر تحميل السورة',
              key: const ValueKey('error-text'),
              style: TextStyle(fontSize: 20, color: p.text)),
          const SizedBox(height: 16),
          ElevatedButton(
            key: const ValueKey('retry'),
            onPressed: onRetry,
            style: ElevatedButton.styleFrom(
              backgroundColor: AppColors.orange,
              foregroundColor: AppColors.navy,
              elevation: 0,
              padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 12),
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(24)),
              textStyle:
                  const TextStyle(
                    fontFamily: 'NotoNaskhArabic',
                    fontSize: 16,
                    fontWeight: FontWeight.w600),
            ),
            child: const Text('إعادة المحاولة'),
          ),
        ],
      ),
    );
  }
}

class _AyahCard extends StatelessWidget {
  const _AyahCard({required this.a, required this.c, required this.k});
  final Ayah a;
  final SurahController c;
  final GlobalKey k;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    final isCur = c.cur == a.n;
    final isPlaying = isCur && c.playing;
    final err = c.ayahErrors[a.n];
    return GestureDetector(
      key: ValueKey('ayah-${a.n}'),
      onTap: () => c.selectAyah(a.n),
      child: Container(
        key: k,
        margin: const EdgeInsets.only(bottom: 12),
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 14),
        decoration: BoxDecoration(
          color: p.card,
          borderRadius: BorderRadius.circular(16),
          border: Border.all(
              color: isPlaying ? AppColors.orange : p.border,
              width: isPlaying ? 2 : 1),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                NumCircle(a.n, size: 34, filled: isCur),
                const Spacer(),
                SizedBox(
                  height: 36,
                  child: ElevatedButton.icon(
                    key: ValueKey('play-${a.n}'),
                    onPressed: () => c.toggleAyah(a.n),
                    icon: Icon(isPlaying ? Icons.pause : Icons.play_arrow,
                        size: 20),
                    label: Text(isPlaying ? 'إيقاف' : 'تشغيل'),
                    style: ElevatedButton.styleFrom(
                      elevation: 0,
                      backgroundColor:
                          isPlaying ? AppColors.orange : Colors.transparent,
                      foregroundColor: isPlaying ? AppColors.navy : p.text,
                      padding: const EdgeInsets.symmetric(horizontal: 14),
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(18),
                        side: BorderSide(
                            color: isPlaying ? AppColors.orange : p.border),
                      ),
                      textStyle: const TextStyle(
                          fontFamily: 'NotoNaskhArabic', fontSize: 14),
                    ),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 10),
            Text(a.text,
                style: TextStyle(
                    fontFamily: 'Amiri',
                    fontSize: 28,
                    height: 2.0,
                    color: p.text)),
            if (err != null)
              Padding(
                padding: const EdgeInsets.only(top: 6),
                child: Text(err,
                    key: ValueKey('ayah-err-${a.n}'),
                    style: TextStyle(fontSize: 14, color: p.subtext)),
              ),
          ],
        ),
      ),
    );
  }
}

class _PlayerBar extends StatelessWidget {
  const _PlayerBar({required this.c});
  final SurahController c;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    const onBar = AppColors.offWhite;
    return Container(
      key: const ValueKey('player-bar'),
      color: p.bar,
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 8),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          StreamBuilder<Duration>(
            stream: c.player.positionStream,
            builder: (context, snap) {
              final pos = snap.data ?? Duration.zero;
              final dur = c.player.duration ?? Duration.zero;
              final v = (dur.inMilliseconds > 0 && c.playing)
                  ? (pos.inMilliseconds / dur.inMilliseconds).clamp(0.0, 1.0)
                  : 0.0;
              return ClipRRect(
                borderRadius: BorderRadius.circular(2),
                child: LinearProgressIndicator(
                  key: const ValueKey('progress'),
                  value: v,
                  minHeight: 3,
                  color: AppColors.orange,
                  backgroundColor: onBar.withValues(alpha: 0.2),
                ),
              );
            },
          ),
          const SizedBox(height: 8),
          Row(
            children: [
              Expanded(
                child: Text(
                  c.status.isEmpty
                      ? 'الآية ${toAr(c.cur)} من ${toAr(c.ayahs.length)}'
                      : c.status,
                  key: const ValueKey('status'),
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                      fontSize: 15,
                      color: c.statusError ? AppColors.orange : onBar),
                ),
              ),
              TextButton.icon(
                key: const ValueKey('play-all'),
                onPressed: c.togglePlayAll,
                icon: Icon(Icons.playlist_play,
                    color: c.playAll ? AppColors.orange : onBar),
                label: Text('السورة كاملة',
                    style: TextStyle(
                        fontSize: 14,
                        color: c.playAll ? AppColors.orange : onBar)),
              ),
            ],
          ),
          Row(
            children: [
              // In RTL "previous" points right: skip_next glyph is ▶| .
              IconButton(
                key: const ValueKey('prev'),
                tooltip: 'الآية السابقة',
                onPressed: c.cur > 1 ? c.prev : null,
                icon: const Icon(Icons.skip_next),
                color: onBar,
                disabledColor: onBar.withValues(alpha: 0.3),
              ),
              Container(
                width: 52,
                height: 52,
                decoration: const BoxDecoration(
                    color: AppColors.orange, shape: BoxShape.circle),
                child: IconButton(
                  key: const ValueKey('play-pause'),
                  tooltip: c.playing ? 'إيقاف مؤقت' : 'تشغيل',
                  onPressed: c.togglePlay,
                  icon: Icon(c.playing ? Icons.pause : Icons.play_arrow,
                      size: 30, color: AppColors.navy),
                ),
              ),
              IconButton(
                key: const ValueKey('next'),
                tooltip: 'الآية التالية',
                onPressed: c.cur < c.ayahs.length ? c.next : null,
                icon: const Icon(Icons.skip_previous),
                color: onBar,
                disabledColor: onBar.withValues(alpha: 0.3),
              ),
              const SizedBox(width: 12),
              const Text('القارئ',
                  style: TextStyle(fontSize: 15, color: onBar)),
              const SizedBox(width: 8),
              Expanded(
                child: DropdownButtonHideUnderline(
                  child: DropdownButton<String>(
                    key: const ValueKey('reciter'),
                    value: c.reciter,
                    isExpanded: true,
                    dropdownColor: AppColors.navy,
                    iconEnabledColor: onBar,
                    style: const TextStyle(
                        fontSize: 15,
                        color: onBar,
                        fontFamily: 'NotoNaskhArabic'),
                    items: [
                      for (final r in kReciters)
                        DropdownMenuItem(
                          value: r.id,
                          child: Text(r.name, overflow: TextOverflow.ellipsis),
                        ),
                    ],
                    onChanged: (v) {
                      if (v != null) c.setReciter(v);
                    },
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

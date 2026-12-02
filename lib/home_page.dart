import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import 'data/arabic.dart';
import 'data/store.dart';
import 'data/surahs.dart';
import 'theme.dart';
import 'widgets.dart';

class HomePage extends StatefulWidget {
  const HomePage({
    super.key,
    required this.store,
    required this.dark,
    required this.onToggleTheme,
    required this.onOpenSurah,
    required this.lastRead,
  });

  final Store store;
  final bool dark;
  final VoidCallback onToggleTheme;
  final void Function(int surah, int? ayah) onOpenSurah;
  final ValueListenable<LastRead?> lastRead;

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  bool _searching = false;
  final _ctl = TextEditingController();
  final _focus = FocusNode();
  String _q = '';

  @override
  void dispose() {
    _ctl.dispose();
    _focus.dispose();
    super.dispose();
  }

  List<SurahInfo> get _results {
    final q = normalizeArabic(_q);
    if (q.isEmpty) return kSurahs;
    return kSurahs
        .where((s) =>
            normalizeArabic(s.name).contains(q) ||
            normalizeArabic('سورة ${s.name}').contains(q) ||
            s.n.toString() == q)
        .toList();
  }

  void _toggleSearch() {
    setState(() {
      _searching = !_searching;
      if (!_searching) {
        _ctl.clear();
        _q = '';
      }
    });
    if (_searching) {
      WidgetsBinding.instance.addPostFrameCallback((_) => _focus.requestFocus());
    }
  }

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    final results = _results;
    return Column(
      children: [
        _Header(
          searching: _searching,
          controller: _ctl,
          focus: _focus,
          dark: widget.dark,
          onChanged: (v) => setState(() => _q = v),
          onSearch: _toggleSearch,
          onTheme: widget.onToggleTheme,
        ),
        Expanded(
          child: results.isEmpty
              ? Center(
                  child: Text('لا توجد نتائج',
                      key: const ValueKey('no-results'),
                      style: TextStyle(fontSize: 20, color: p.subtext)),
                )
              : ValueListenableBuilder<LastRead?>(
                  valueListenable: widget.lastRead,
                  builder: (context, lr, _) => ListView.builder(
                    padding: const EdgeInsets.only(bottom: 16),
                    itemCount: results.length + (_q.isEmpty ? 1 : 0),
                    itemBuilder: (context, i) {
                      if (_q.isEmpty && i == 0) {
                        return _ContinueCard(
                            lr: lr, onOpen: widget.onOpenSurah);
                      }
                      final s = results[_q.isEmpty ? i - 1 : i];
                      return _SurahTile(
                        s: s,
                        onTap: () => widget.onOpenSurah(s.n, null),
                        last: s == results.last,
                      );
                    },
                  ),
                ),
        ),
      ],
    );
  }
}

class _Header extends StatelessWidget {
  const _Header({
    required this.searching,
    required this.controller,
    required this.focus,
    required this.dark,
    required this.onChanged,
    required this.onSearch,
    required this.onTheme,
  });

  final bool searching;
  final TextEditingController controller;
  final FocusNode focus;
  final bool dark;
  final ValueChanged<String> onChanged;
  final VoidCallback onSearch;
  final VoidCallback onTheme;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    return Container(
      color: p.bar,
      padding: EdgeInsets.only(top: MediaQuery.of(context).padding.top),
      child: SizedBox(
        height: 64,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 8),
          child: searching
              ? Row(
                  children: [
                    Expanded(
                      child: TextField(
                        key: const ValueKey('search-field'),
                        controller: controller,
                        focusNode: focus,
                        onChanged: onChanged,
                        cursorColor: AppColors.orange,
                        style: TextStyle(color: p.onBar, fontSize: 18),
                        decoration: InputDecoration(
                          hintText: 'ابحث باسم السورة أو رقمها',
                          hintStyle:
                              TextStyle(color: p.onBar.withValues(alpha: 0.6)),
                          border: InputBorder.none,
                          contentPadding:
                              const EdgeInsets.symmetric(horizontal: 12),
                        ),
                      ),
                    ),
                    IconButton(
                      key: const ValueKey('search-close'),
                      tooltip: 'إغلاق البحث',
                      onPressed: onSearch,
                      icon: Icon(Icons.close, color: p.onBar),
                    ),
                  ],
                )
              : Row(
                  children: [
                    const SizedBox(width: 8),
                    Text(
                      'القرآن الكريم',
                      style: TextStyle(
                        fontFamily: 'Amiri',
                        fontWeight: FontWeight.w700,
                        fontSize: 26,
                        color: p.onBar,
                      ),
                    ),
                    const Spacer(),
                    IconButton(
                      key: const ValueKey('theme-toggle'),
                      tooltip: dark ? 'الوضع الفاتح' : 'الوضع الليلي',
                      onPressed: onTheme,
                      icon: Icon(dark ? Icons.light_mode : Icons.dark_mode,
                          color: p.onBar),
                    ),
                    IconButton(
                      key: const ValueKey('search-open'),
                      tooltip: 'بحث',
                      onPressed: onSearch,
                      icon: Icon(Icons.search, color: p.onBar),
                    ),
                  ],
                ),
        ),
      ),
    );
  }
}

class _ContinueCard extends StatelessWidget {
  const _ContinueCard({required this.lr, required this.onOpen});
  final LastRead? lr;
  final void Function(int surah, int? ayah) onOpen;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    final l = lr;
    final title = l == null
        ? 'ابدأ قراءتك من سورة الفاتحة'
        : 'سورة ${kSurahs[l.surah - 1].name}';
    final sub = l == null ? null : 'الآية ${toAr(l.ayah)}';
    return Container(
      key: const ValueKey('continue-card'),
      margin: const EdgeInsets.fromLTRB(16, 16, 16, 8),
      padding: const EdgeInsets.all(18),
      decoration: BoxDecoration(
        color: p.hero,
        borderRadius: BorderRadius.circular(20),
      ),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('متابعة القراءة',
                    style: TextStyle(
                        color: AppColors.offWhite.withValues(alpha: 0.7),
                        fontSize: 14)),
                const SizedBox(height: 6),
                Text(title,
                    style: const TextStyle(
                        fontFamily: 'Amiri',
                        fontWeight: FontWeight.w700,
                        color: AppColors.offWhite,
                        fontSize: 24,
                        height: 1.4)),
                if (sub != null)
                  Text(sub,
                      style: const TextStyle(
                          color: AppColors.offWhite, fontSize: 16)),
              ],
            ),
          ),
          const SizedBox(width: 12),
          SizedBox(
            height: 44,
            child: ElevatedButton(
              key: const ValueKey('continue-button'),
              onPressed: () => onOpen(l?.surah ?? 1, l?.ayah),
              style: ElevatedButton.styleFrom(
                backgroundColor: AppColors.orange,
                foregroundColor: AppColors.navy,
                elevation: 0,
                padding: const EdgeInsets.symmetric(horizontal: 22),
                shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(22)),
                textStyle:
                    const TextStyle(
                    fontFamily: 'NotoNaskhArabic',
                    fontSize: 16,
                    fontWeight: FontWeight.w600),
              ),
              child: const Text('متابعة'),
            ),
          ),
        ],
      ),
    );
  }
}

class _SurahTile extends StatelessWidget {
  const _SurahTile({required this.s, required this.onTap, required this.last});
  final SurahInfo s;
  final VoidCallback onTap;
  final bool last;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    return InkWell(
      key: ValueKey('surah-${s.n}'),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
        decoration: BoxDecoration(
          border: Border(
            bottom: BorderSide(
                color: last ? const Color(0x00000000) : p.border, width: 1),
          ),
        ),
        child: Row(
          children: [
            NumCircle(s.n),
            const SizedBox(width: 16),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(s.name,
                      style: TextStyle(
                          fontFamily: 'Amiri',
                          fontWeight: FontWeight.w700,
                          fontSize: 24,
                          height: 1.5,
                          color: p.text)),
                  Text(
                    '${ayahCountLabel(s.ayahs)} · ${s.makki ? 'مكية' : 'مدنية'}',
                    style: TextStyle(fontSize: 14, color: p.subtext),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

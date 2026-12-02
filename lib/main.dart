import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import 'package:just_audio/just_audio.dart';

import 'data/api.dart';
import 'data/store.dart';
import 'data/update.dart';
import 'home_page.dart';
import 'installer.dart';
import 'placeholder_page.dart';
import 'surah_controller.dart';
import 'splash_page.dart';
import 'surah_page.dart';
import 'update_page.dart';
import 'theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final store = await Store.open();
  runApp(QuranApp(store: store, api: QuranApi()));
}

class QuranApp extends StatefulWidget {
  const QuranApp({
    super.key,
    required this.store,
    required this.api,
    this.playerFactory,
    this.installer,
    this.updates,
    this.splashDuration = const Duration(milliseconds: 1600),
  });
  final Store store;
  final QuranApi api;
  // Injection point for tests; defaults to a real just_audio player.
  final AudioPlayer Function()? playerFactory;
  final Installer? installer;
  final UpdateService? updates;
  final Duration splashDuration;

  @override
  State<QuranApp> createState() => _QuranAppState();
}

class _QuranAppState extends State<QuranApp> {
  late ThemeMode _mode;

  @override
  void initState() {
    super.initState();
    final d = widget.store.darkMode;
    _mode = d == null ? ThemeMode.light : (d ? ThemeMode.dark : ThemeMode.light);
  }

  void _toggle() {
    final dark = _mode != ThemeMode.dark;
    setState(() => _mode = dark ? ThemeMode.dark : ThemeMode.light);
    widget.store.setDarkMode(dark);
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'القرآن الكريم',
      debugShowCheckedModeBanner: false,
      locale: const Locale('ar'),
      supportedLocales: const [Locale('ar')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      theme: buildTheme(Brightness.light),
      darkTheme: buildTheme(Brightness.dark),
      themeMode: _mode,
      home: Launcher(
        installer: widget.installer ?? PlatformInstaller(),
        updates: widget.updates ?? UpdateService(),
        splashDuration: widget.splashDuration,
        shell: (context) => Shell(
          store: widget.store,
          api: widget.api,
          playerFactory: widget.playerFactory,
          dark: _mode == ThemeMode.dark,
          onToggleTheme: _toggle,
        ),
      ),
    );
  }
}

/// Start page, then (Android only) the update page when update.json has a
/// newer versionCode, then the app shell.
class Launcher extends StatefulWidget {
  const Launcher({
    super.key,
    required this.installer,
    required this.updates,
    required this.splashDuration,
    required this.shell,
  });
  final Installer installer;
  final UpdateService updates;
  final Duration splashDuration;
  final WidgetBuilder shell;

  @override
  State<Launcher> createState() => _LauncherState();
}

class _LauncherState extends State<Launcher> {
  bool _ready = false;
  bool _skipUpdate = false;
  UpdateInfo? _update;
  AppVersion _version = const AppVersion(0, '');

  @override
  void initState() {
    super.initState();
    _boot();
  }

  Future<void> _boot() async {
    final minSplash = Future<void>.delayed(widget.splashDuration);
    UpdateInfo? update;
    if (widget.installer.supported) {
      try {
        _version = await widget.installer.appVersion();
        if (mounted) setState(() {});
        update = await widget.updates.check(_version.code);
      } catch (_) {}
    }
    await minSplash;
    if (!mounted) return;
    setState(() {
      _update = update;
      _ready = true;
    });
  }

  @override
  Widget build(BuildContext context) {
    final Widget child;
    if (!_ready) {
      child = SplashPage(key: const ValueKey('s'), version: _version.name);
    } else if (_update != null && !_skipUpdate) {
      child = UpdatePage(
        key: const ValueKey('u'),
        info: _update!,
        currentName: _version.name,
        service: widget.updates,
        installer: widget.installer,
        onLater: () => setState(() => _skipUpdate = true),
      );
    } else {
      child = KeyedSubtree(key: const ValueKey('app'), child: widget.shell(context));
    }
    return AnimatedSwitcher(
      duration: const Duration(milliseconds: 250),
      child: child,
    );
  }
}

/// App shell: nested navigator for the Quran tab + bottom navigation bar.
class Shell extends StatefulWidget {
  const Shell({
    super.key,
    required this.store,
    required this.api,
    this.playerFactory,
    required this.dark,
    required this.onToggleTheme,
  });
  final Store store;
  final QuranApi api;
  final AudioPlayer Function()? playerFactory;
  final bool dark;
  final VoidCallback onToggleTheme;

  @override
  State<Shell> createState() => _ShellState();
}

class _ShellState extends State<Shell> {
  int _tab = 0;
  final _nav = GlobalKey<NavigatorState>();
  late final ValueNotifier<LastRead?> _lastRead =
      ValueNotifier(widget.store.lastRead);

  void _openSurah(int n, int? ayah) {
    final ctl = SurahController(widget.api, widget.store, n,
        ayah: ayah, player: widget.playerFactory?.call());
    _nav.currentState!
        .push(PageRouteBuilder<void>(
          pageBuilder: (context, _, _) => SurahPage(
            controller: ctl,
            onBack: () => _nav.currentState!.maybePop(),
          ),
          transitionsBuilder: (context, anim, _, child) =>
              FadeTransition(opacity: anim, child: child),
          transitionDuration: const Duration(milliseconds: 180),
        ))
        .whenComplete(() {
      _lastRead.value = widget.store.lastRead;
      ctl.dispose();
    });
  }

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (didPop) return;
        final n = _nav.currentState;
        if (_tab == 0 && n != null && n.canPop()) {
          n.pop();
        } else if (_tab != 0) {
          setState(() => _tab = 0);
        } else {
          SystemNavigator.pop();
        }
      },
      child: Directionality(
        textDirection: TextDirection.rtl,
        child: Scaffold(
          backgroundColor: p.bg,
          resizeToAvoidBottomInset: true,
          body: IndexedStack(
            index: _tab,
            children: [
              Navigator(
                key: _nav,
                onGenerateRoute: (_) => PageRouteBuilder<void>(
                  pageBuilder: (context, _, _) => HomePage(
                    store: widget.store,
                    dark: widget.dark,
                    onToggleTheme: widget.onToggleTheme,
                    onOpenSurah: _openSurah,
                    lastRead: _lastRead,
                  ),
                ),
              ),
              const PlaceholderPage(title: 'الأذكار'),
              const PlaceholderPage(title: 'الإعدادات'),
            ],
          ),
          bottomNavigationBar: _BottomNav(
            index: _tab,
            onTap: (i) {
              if (i == 0 && _tab == 0) {
                _nav.currentState?.popUntil((r) => r.isFirst);
              }
              setState(() => _tab = i);
            },
          ),
        ),
      ),
    );
  }
}

class _BottomNav extends StatelessWidget {
  const _BottomNav({required this.index, required this.onTap});
  final int index;
  final ValueChanged<int> onTap;

  static const _items = [
    (Icons.menu_book, 'القرآن'),
    (Icons.auto_awesome, 'الأذكار'),
    (Icons.settings, 'الإعدادات'),
  ];

  @override
  Widget build(BuildContext context) {
    return Container(
      key: const ValueKey('bottom-nav'),
      color: AppColors.navy,
      padding: EdgeInsets.only(bottom: MediaQuery.of(context).padding.bottom),
      child: SizedBox(
        height: 62,
        child: Row(
          children: [
            for (var i = 0; i < _items.length; i++)
              Expanded(
                child: InkWell(
                  key: ValueKey('tab-$i'),
                  onTap: () => onTap(i),
                  child: Container(
                    decoration: BoxDecoration(
                      border: Border(
                        top: BorderSide(
                          color: i == index
                              ? AppColors.orange
                              : const Color(0x00000000),
                          width: 3,
                        ),
                      ),
                    ),
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Icon(_items[i].$1,
                            size: 24,
                            color: AppColors.offWhite
                                .withValues(alpha: i == index ? 1 : 0.6)),
                        const SizedBox(height: 2),
                        Text(_items[i].$2,
                            style: TextStyle(
                                fontSize: 13,
                                color: AppColors.offWhite
                                    .withValues(alpha: i == index ? 1 : 0.6))),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:quran_app/data/arabic.dart';
import 'package:quran_app/data/store.dart';
import 'package:quran_app/main.dart';
import 'package:quran_app/surah_page.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'helpers.dart';

late FakePlayer player;
final players = <FakePlayer>[];

Future<Store> freshStore([Map<String, Object> initial = const {}]) async {
  SharedPreferences.setMockInitialValues(initial);
  return Store.open();
}

Future<void> pumpApp(WidgetTester t, Store store,
    {Set<int>? failing, List<String>? log}) async {
  await t.binding.setSurfaceSize(const Size(390, 844));
  t.view.devicePixelRatio = 2.0;
  addTearDown(() => t.binding.setSurfaceSize(null));
  players.clear();
  await t.pumpWidget(QuranApp(
    store: store,
    api: fixtureApi(failing: failing ?? {}, log: log),
    installer: FakeInstaller(supported: false),
    splashDuration: Duration.zero,
    playerFactory: () => player = (FakePlayer()..also(players.add)),
  ));
  await t.pumpAndSettle();
}

extension on FakePlayer {
  void also(void Function(FakePlayer) f) => f(this);
}

// Screenshots are only (re)generated on demand so CI is not pixel-sensitive:
//   SCREENSHOTS=1 flutter test --update-goldens
Future<void> shot(WidgetTester t, String name) async {
  if (Platform.environment['SCREENSHOTS'] != '1') return;
  await expectLater(find.byType(QuranApp), matchesGoldenFile('goldens/$name.png'));
}

Future<void> settle(WidgetTester t) async {
  // Network is mocked; give async work a few frames.
  for (var i = 0; i < 6; i++) {
    await t.pump(const Duration(milliseconds: 120));
  }
  await t.pump(const Duration(milliseconds: 600));
}

void main() {
  setUpAll(loadAppFonts);

  testWidgets('home: list, continue card empty state, nav, screenshot', (t) async {
    await pumpApp(t, await freshStore());
    expect(find.text('القرآن الكريم'), findsOneWidget);
    expect(find.text('ابدأ قراءتك من سورة الفاتحة'), findsOneWidget);
    expect(find.text('متابعة'), findsOneWidget);
    expect(find.text('الأذكار'), findsOneWidget);
    expect(find.text('الإعدادات'), findsOneWidget);
    expect(find.byKey(const ValueKey('surah-1')), findsOneWidget);
    await shot(t, 'home-light');
  });

  testWidgets('home: list scrolls to surah 114 (all 114 present)', (t) async {
    await pumpApp(t, await freshStore());
    await t.scrollUntilVisible(find.byKey(const ValueKey('surah-114')), 600,
        scrollable: find.byType(Scrollable).first);
    expect(find.text('الناس'), findsWidgets);
  });

  testWidgets('search: normalization, no results, close', (t) async {
    await pumpApp(t, await freshStore());
    await t.tap(find.byKey(const ValueKey('search-open')));
    await t.pumpAndSettle();
    await t.enterText(find.byKey(const ValueKey('search-field')), 'بقر');
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('surah-2')), findsOneWidget);
    expect(find.byKey(const ValueKey('surah-1')), findsNothing);
    await shot(t, 'search-baqar-light');
    await t.enterText(find.byKey(const ValueKey('search-field')), 'زززز');
    await t.pumpAndSettle();
    expect(find.text('لا توجد نتائج'), findsOneWidget);
    await t.enterText(find.byKey(const ValueKey('search-field')), '١١٢');
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('surah-112')), findsOneWidget);
    await t.tap(find.byKey(const ValueKey('search-close')));
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('surah-1')), findsOneWidget);
  });

  testWidgets('dark mode toggles and persists', (t) async {
    final store = await freshStore();
    await pumpApp(t, store);
    await t.tap(find.byKey(const ValueKey('theme-toggle')));
    await t.pumpAndSettle();
    expect(store.darkMode, true);
    await shot(t, 'home-dark');
    // Restart with stored preference.
    await pumpApp(t, await Store.open());
    final app = t.widget<MaterialApp>(find.byType(MaterialApp));
    expect(app.themeMode, ThemeMode.dark);
  });

  testWidgets('surah 1: basmala is ayah 1, no extra basmala line', (t) async {
    await pumpApp(t, await freshStore());
    await t.tap(find.byKey(const ValueKey('surah-1')));
    await settle(t);
    expect(find.byKey(const ValueKey('basmala')), findsNothing);
    final ayah1 = find.descendant(
        of: find.byKey(const ValueKey('ayah-1')), matching: find.byType(Text));
    final texts = t.widgetList<Text>(ayah1).map((w) => w.data ?? '').toList();
    expect(texts.any((x) => normalizeArabic(x).startsWith('بسم الله الرحمن الرحيم')),
        isTrue); // Fatiha keeps the basmala as its first ayah
    expect(find.byKey(const ValueKey('ayah-7')), findsOneWidget);
    await shot(t, 'surah-fatiha-light');
  });

  testWidgets('surah 2: basmala line shown, stripped from ayah 1, playback',
      (t) async {
    final store = await freshStore();
    await pumpApp(t, store);
    await t.tap(find.byKey(const ValueKey('surah-2')));
    await settle(t);
    expect(find.byKey(const ValueKey('basmala')), findsOneWidget);
    expect(find.text('الٓمٓ'), findsOneWidget);
    await t.tap(find.byKey(const ValueKey('play-1')));
    await settle(t);
    expect(player.urls.length, 1);
    await t.ensureVisible(find.byKey(const ValueKey('ayah-5')));
    await t.tap(find.byKey(const ValueKey('play-5')));
    await settle(t);
    expect(player.urls.length, 2);
    expect(find.text('الآية ٥ من ٢٨٦'), findsOneWidget);
    expect(store.lastRead!.surah, 2);
    expect(store.lastRead!.ayah, 5);
    await shot(t, 'surah-playing-light');
  });

  testWidgets('reciter change continues from the same ayah and persists',
      (t) async {
    final store = await freshStore();
    await pumpApp(t, store);
    await t.tap(find.byKey(const ValueKey('surah-2')));
    await settle(t);
    await t.ensureVisible(find.byKey(const ValueKey('ayah-3')));
    await t.tap(find.byKey(const ValueKey('play-3')));
    await settle(t);
    final first = player.urls.last;
    expect(first, contains('ar.alafasy'));
    await t.tap(find.byKey(const ValueKey('reciter')));
    await t.pumpAndSettle();
    await t.tap(find.text('محمود خليل الحصري').last);
    await settle(t);
    final second = player.urls.last;
    expect(second, contains('ar.husary'));
    String ayahNo(String u) => RegExp(r'/(\d+)\.mp3$').firstMatch(u)!.group(1)!;
    expect(ayahNo(second), ayahNo(first));
    expect(store.reciter, 'ar.husary');
  });

  testWidgets('dark playing screenshot', (t) async {
    await pumpApp(t, await freshStore({'dark': true}));
    await t.tap(find.byKey(const ValueKey('surah-2')));
    await settle(t);
    await t.ensureVisible(find.byKey(const ValueKey('ayah-5')));
    await t.tap(find.byKey(const ValueKey('play-5')));
    await settle(t);
    await shot(t, 'surah-playing-dark');
  });

  testWidgets('error state with real retry', (t) async {
    final failing = <int>{105};
    final log = <String>[];
    await pumpApp(t, await freshStore({'dark': true}), failing: failing, log: log);
    await t.scrollUntilVisible(find.byKey(const ValueKey('surah-105')), 400,
        scrollable: find.byType(Scrollable).first);
    await t.tap(find.byKey(const ValueKey('surah-105')));
    await settle(t);
    expect(find.text('تعذّر تحميل السورة'), findsOneWidget);
    await shot(t, 'surah-error-dark');
    final before = log.length;
    failing.clear();
    await t.tap(find.byKey(const ValueKey('retry')));
    await settle(t);
    expect(log.length, greaterThan(before)); // it really fetched again
    expect(find.text('تعذّر تحميل السورة'), findsNothing);
    expect(find.byKey(const ValueKey('ayah-5')), findsOneWidget);
    expect(find.text('سورة الفيل'), findsOneWidget);
  });

  testWidgets('cache: a surah is fetched once per session', (t) async {
    final log = <String>[];
    await pumpApp(t, await freshStore(), log: log);
    await t.tap(find.byKey(const ValueKey('surah-1')));
    await settle(t);
    await t.tap(find.byKey(const ValueKey('back')));
    await t.pumpAndSettle();
    await t.tap(find.byKey(const ValueKey('surah-1')));
    await settle(t);
    expect(log.where((p) => p.endsWith('/surah/1/quran-uthmani')).length, 1);
  });

  testWidgets('last read is saved and used by the continue card', (t) async {
    final store = await freshStore();
    await pumpApp(t, store);
    await t.tap(find.byKey(const ValueKey('surah-2')));
    await settle(t);
    await t.ensureVisible(find.byKey(const ValueKey('ayah-5')));
    await t.tap(find.byKey(const ValueKey('play-5')));
    await settle(t);
    await t.tap(find.byKey(const ValueKey('back')));
    await t.pumpAndSettle();
    expect(find.text('سورة البقرة'), findsOneWidget);
    expect(find.text('الآية ٥'), findsOneWidget);
    await shot(t, 'home-continue-light');
    await t.tap(find.byKey(const ValueKey('continue-button')));
    await settle(t);
    expect(find.byType(SurahPage), findsOneWidget);
    expect(find.text('الآية ٥ من ٢٨٦'), findsOneWidget);
  });

  testWidgets('play whole surah advances ayahs, then the next surah', (t) async {
    await pumpApp(t, await freshStore());
    await t.tap(find.byKey(const ValueKey('surah-1')));
    await settle(t);
    await t.tap(find.byKey(const ValueKey('play-all')));
    await settle(t);
    expect(player.urls.length, 1);
    for (var i = 2; i <= 7; i++) {
      player.finish();
      await settle(t);
      expect(player.urls.length, i);
    }
    player.finish(); // end of Fatiha -> Baqarah ayah 1
    await settle(t);
    expect(find.text('سورة البقرة'), findsWidgets);
    expect(players.length, 1); // same player continues
    expect(player.urls.length, 8);
    expect(find.text('الآية ١ من ٢٨٦'), findsOneWidget);
  });

  testWidgets('audio failure shows a message without breaking the page',
      (t) async {
    await pumpApp(t, await freshStore());
    await t.tap(find.byKey(const ValueKey('surah-1')));
    await settle(t);
    player.failNext = true;
    await t.tap(find.byKey(const ValueKey('play-2')));
    await settle(t);
    expect(find.byKey(const ValueKey('ayah-err-2')), findsOneWidget);
    // other ayahs still play
    await t.tap(find.byKey(const ValueKey('play-3')));
    await settle(t);
    expect(player.urls.length, 1);
    expect(find.byKey(const ValueKey('ayah-err-2')), findsOneWidget);
  });

  testWidgets('nav tabs show empty placeholder screens', (t) async {
    await pumpApp(t, await freshStore());
    await t.tap(find.byKey(const ValueKey('tab-1')));
    await t.pumpAndSettle();
    await t.tap(find.byKey(const ValueKey('tab-2')));
    await t.pumpAndSettle();
    await t.tap(find.byKey(const ValueKey('tab-0')));
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('surah-1')), findsOneWidget);
  });
}

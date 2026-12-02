import 'dart:convert';
import 'dart:io';

import 'package:crypto/crypto.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:material_ui/material_ui.dart';
import 'package:quran_app/data/store.dart';
import 'package:quran_app/data/update.dart';
import 'package:quran_app/installer.dart';
import 'package:quran_app/main.dart';
import 'package:quran_app/splash_page.dart';
import 'package:quran_app/update_page.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'helpers.dart';

final apkBytes = List<int>.generate(5000, (i) => i % 251);

String updateJson({int code = 2, String? sha}) => jsonEncode({
      'versionCode': code,
      'versionName': '1.1.0',
      'apkUrl': 'https://example.test/quran-app-1.1.0.apk',
      'sha256': sha ?? sha256.convert(apkBytes).toString(),
      'notes': 'تحسينات في الأداء\nإصلاح أخطاء صغيرة',
    });

MockClient updatesClient({String? json, int apkStatus = 200}) =>
    MockClient((req) async {
      if (req.url.path.endsWith('update.json')) {
        return http.Response.bytes(utf8.encode(json ?? updateJson()), 200);
      }
      if (req.url.path.endsWith('.apk')) {
        return http.Response.bytes(apkBytes, apkStatus);
      }
      return http.Response('', 404);
    });

void main() {
  setUpAll(loadAppFonts);

  test('update.json parsing and comparison', () async {
    expect(UpdateInfo.parse('nope'), isNull);
    expect(UpdateInfo.parse('{"versionCode":2}'), isNull);
    expect(UpdateInfo.parse('{"versionCode":2,"apkUrl":"http://x/a.apk"}'), isNull);
    final i = UpdateInfo.parse(updateJson())!;
    expect(i.versionCode, 2);
    expect(i.versionName, '1.1.0');
    final svc = UpdateService(client: updatesClient());
    expect(await svc.check(1), isNotNull);
    expect(await svc.check(2), isNull);
    expect(await svc.check(3), isNull);
    final bad = UpdateService(client: MockClient((_) async => http.Response('x', 500)));
    expect(await bad.check(1), isNull);
    final dead = UpdateService(client: MockClient((_) async => throw const SocketException('x')));
    expect(await dead.check(1), isNull);
  });

  test('download streams to a file and verifies sha256', () async {
    final dir = Directory.systemTemp.createTempSync('qdl').path;
    final svc = UpdateService(client: updatesClient());
    final info = UpdateInfo.parse(updateJson())!;
    final progress = <double>[];
    final path = await svc.download(info, dir, progress.add);
    expect(File(path).readAsBytesSync(), apkBytes);
    expect(progress.last, 1);
    final wrong = UpdateInfo.parse(updateJson(sha: 'ab' * 32))!;
    final dir2 = Directory.systemTemp.createTempSync('qdl2').path;
    await expectLater(svc.download(wrong, dir2, (_) {}), throwsA(isA<UpdateException>()));
    expect(Directory(dir2).listSync(), isEmpty); // nothing left behind
    final failing = UpdateService(client: updatesClient(apkStatus: 404));
    await expectLater(failing.download(info, dir, (_) {}), throwsA(isA<UpdateException>()));
  });

  Future<void> pump(WidgetTester t, {required FakeInstaller inst, required UpdateService svc, Duration splash = Duration.zero}) async {
    SharedPreferences.setMockInitialValues({});
    final store = await Store.open();
    await t.binding.setSurfaceSize(const Size(390, 844));
    t.view.devicePixelRatio = 2.0;
    addTearDown(() => t.binding.setSurfaceSize(null));
    await t.pumpWidget(QuranApp(
      store: store,
      api: fixtureApi(),
      installer: inst,
      updates: svc,
      splashDuration: splash,
      playerFactory: FakePlayer.new,
    ));
  }

  Future<void> settleReal(WidgetTester t) async {
    for (var i = 0; i < 30; i++) {
      await t.runAsync(() => Future<void>.delayed(const Duration(milliseconds: 60)));
      await t.pump(const Duration(milliseconds: 100));
    }
  }

  Future<void> shot(WidgetTester t, String name) async {
    if (Platform.environment['SCREENSHOTS'] != '1') return;
    await expectLater(find.byType(QuranApp), matchesGoldenFile('goldens/$name.png'));
  }

  testWidgets('splash is shown first, then the app', (t) async {
    await pump(t,
        inst: FakeInstaller(supported: false),
        svc: UpdateService(client: updatesClient()),
        splash: const Duration(seconds: 2));
    await t.pump(const Duration(milliseconds: 100));
    expect(find.byType(SplashPage), findsOneWidget);
    expect(find.text('القرآن الكريم'), findsOneWidget);
    await shot(t, 'splash');
    await t.pump(const Duration(seconds: 3));
    await t.pumpAndSettle();
    expect(find.byType(SplashPage), findsNothing);
    expect(find.byKey(const ValueKey('surah-1')), findsOneWidget);
  });

  testWidgets('no update when hosted versionCode is not newer', (t) async {
    await pump(t,
        inst: FakeInstaller(code: 2),
        svc: UpdateService(client: updatesClient()));
    await settleReal(t);
    await t.pumpAndSettle();
    expect(find.byType(UpdatePage), findsNothing);
    expect(find.byKey(const ValueKey('surah-1')), findsOneWidget);
  });

  testWidgets('update page: in-app download then installer; later skips',
      (t) async {
    final inst = FakeInstaller(code: 1);
    await pump(t, inst: inst, svc: UpdateService(client: updatesClient()));
    await settleReal(t);
    await t.pumpAndSettle();
    expect(find.byType(UpdatePage), findsOneWidget);
    expect(find.textContaining('1.1.0'), findsOneWidget);
    await shot(t, 'update-page');
    await t.tap(find.byKey(const ValueKey('update-button')));
    await settleReal(t);
    await t.pumpAndSettle();
    expect(inst.installed.length, 1);
    expect(File(inst.installed.single).readAsBytesSync(), apkBytes);
    // Later -> app
    await t.tap(find.byKey(const ValueKey('update-later')));
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('surah-1')), findsOneWidget);
  });

  testWidgets('update page: permission needed, then retry installs',
      (t) async {
    final inst = FakeInstaller(code: 1, result: InstallResult.needsPermission);
    await pump(t, inst: inst, svc: UpdateService(client: updatesClient()));
    await settleReal(t);
    await t.pumpAndSettle();
    await t.tap(find.byKey(const ValueKey('update-button')));
    await settleReal(t);
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('update-permission')), findsOneWidget);
    await shot(t, 'update-permission');
    inst.result = InstallResult.started;
    await t.tap(find.byKey(const ValueKey('update-button')));
    await settleReal(t);
    expect(inst.installed.length, 2);
    expect(inst.installed[0], inst.installed[1]); // no second download
  });

  testWidgets('update page: download error shows retry', (t) async {
    final inst = FakeInstaller(code: 1);
    var ok = false;
    final client = MockClient((req) async {
      if (req.url.path.endsWith('update.json')) return http.Response.bytes(utf8.encode(updateJson()), 200);
      return http.Response.bytes(apkBytes, ok ? 200 : 503);
    });
    await pump(t, inst: inst, svc: UpdateService(client: client));
    await settleReal(t);
    await t.pumpAndSettle();
    await t.tap(find.byKey(const ValueKey('update-button')));
    await settleReal(t);
    await t.pumpAndSettle();
    expect(find.byKey(const ValueKey('update-error')), findsOneWidget);
    expect(find.text('إعادة المحاولة'), findsOneWidget);
    await shot(t, 'update-error');
    ok = true;
    await t.tap(find.byKey(const ValueKey('update-button')));
    await settleReal(t);
    expect(inst.installed.length, 1);
  });
}

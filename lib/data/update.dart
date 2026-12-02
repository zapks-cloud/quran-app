import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:crypto/crypto.dart';
import 'package:http/http.dart' as http;

/// Contents of update.json (hosted in the repo, same pattern as Al-Bayan).
class UpdateInfo {
  final int versionCode;
  final String versionName;
  final String apkUrl;
  final String notes;
  final String sha256; // optional, lowercase hex; verified when present
  final bool force;
  const UpdateInfo({
    required this.versionCode,
    required this.versionName,
    required this.apkUrl,
    this.notes = '',
    this.sha256 = '',
    this.force = false,
  });

  static UpdateInfo? parse(String body) {
    try {
      final j = jsonDecode(body);
      if (j is! Map) return null;
      final code = j['versionCode'];
      final url = j['apkUrl'];
      if (code is! int || url is! String || !url.startsWith('https://')) {
        return null;
      }
      return UpdateInfo(
        versionCode: code,
        versionName: (j['versionName'] ?? '').toString(),
        apkUrl: url,
        notes: (j['notes'] ?? '').toString(),
        sha256: (j['sha256'] ?? '').toString().toLowerCase(),
        force: j['force'] == true,
      );
    } catch (_) {
      return null;
    }
  }
}

const String kUpdateJsonUrl =
    'https://raw.githubusercontent.com/zapks-cloud/quran-app/main/update.json';

class UpdateException implements Exception {
  final String message;
  UpdateException(this.message);
  @override
  String toString() => message;
}

class UpdateService {
  UpdateService({http.Client? client, this.url = kUpdateJsonUrl})
      : _client = client ?? http.Client();
  final http.Client _client;
  final String url;

  /// Returns the update if the hosted versionCode is newer, otherwise null.
  /// Any network or format problem returns null (never blocks the app).
  Future<UpdateInfo?> check(int currentCode) async {
    try {
      final r = await _client
          .get(Uri.parse(url), headers: {'Cache-Control': 'no-cache'})
          .timeout(const Duration(seconds: 6));
      if (r.statusCode != 200) return null;
      final info = UpdateInfo.parse(utf8.decode(r.bodyBytes));
      if (info == null || info.versionCode <= currentCode) return null;
      return info;
    } catch (_) {
      return null;
    }
  }

  /// Downloads the APK inside the app (progress 0..1) and verifies sha256 when
  /// update.json provides one. Returns the file path.
  Future<String> download(
    UpdateInfo info,
    String dir,
    void Function(double progress) onProgress,
  ) async {
    final file = File('$dir/quran-app-${info.versionName}.apk');
    final tmp = File('${file.path}.part');
    if (await tmp.exists()) await tmp.delete();
    final req = http.Request('GET', Uri.parse(info.apkUrl));
    final http.StreamedResponse resp;
    try {
      resp = await _client.send(req).timeout(const Duration(seconds: 30));
    } catch (_) {
      throw UpdateException('تعذّر الاتصال بالخادم');
    }
    if (resp.statusCode != 200) {
      throw UpdateException('تعذّر تنزيل التحديث (${resp.statusCode})');
    }
    final total = resp.contentLength ?? 0;
    var got = 0;
    final sink = tmp.openWrite();
    try {
      await for (final chunk in resp.stream) {
        sink.add(chunk);
        got += chunk.length;
        if (total > 0) onProgress((got / total).clamp(0.0, 1.0));
      }
      await sink.flush();
      await sink.close();
    } catch (_) {
      try {
        await sink.close();
      } catch (_) {}
      throw UpdateException('انقطع التنزيل، حاول مرة أخرى');
    }
    if (info.sha256.isNotEmpty) {
      final digest = await sha256.bind(tmp.openRead()).first;
      if (digest.toString() != info.sha256) {
        await tmp.delete();
        throw UpdateException('الملف المُنزَّل تالف، حاول مرة أخرى');
      }
    }
    if (await file.exists()) await file.delete();
    await tmp.rename(file.path);
    onProgress(1);
    return file.path;
  }

  void close() => _client.close();
}

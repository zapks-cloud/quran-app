import 'dart:io';

import 'package:flutter/services.dart';

class AppVersion {
  final int code;
  final String name;
  const AppVersion(this.code, this.name);
}

enum InstallResult { started, needsPermission, failed }

/// Bridge to Android for the in-app update: app version, a cache folder for
/// the download, and launching the system package installer (FileProvider).
abstract class Installer {
  bool get supported;
  Future<AppVersion> appVersion();
  Future<String> downloadDir();
  Future<InstallResult> install(String apkPath);
}

class PlatformInstaller implements Installer {
  static const _ch = MethodChannel('com.zaidlh.quran_app/installer');

  @override
  bool get supported => Platform.isAndroid;

  @override
  Future<AppVersion> appVersion() async {
    final m = await _ch.invokeMapMethod<String, Object?>('appVersion');
    return AppVersion((m?['code'] as num?)?.toInt() ?? 0,
        (m?['name'] as String?) ?? '');
  }

  @override
  Future<String> downloadDir() async =>
      (await _ch.invokeMethod<String>('downloadDir'))!;

  @override
  Future<InstallResult> install(String apkPath) async {
    try {
      final r = await _ch.invokeMethod<String>('install', {'path': apkPath});
      switch (r) {
        case 'started':
          return InstallResult.started;
        case 'needs_permission':
          return InstallResult.needsPermission;
      }
    } catch (_) {}
    return InstallResult.failed;
  }
}

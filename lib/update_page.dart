import 'package:material_ui/material_ui.dart';

import 'data/arabic.dart';
import 'data/update.dart';
import 'installer.dart';
import 'splash_page.dart';
import 'theme.dart';

enum _Phase { idle, downloading, error, needsPermission, installing }

/// Full-screen update page, shown when update.json has a newer versionCode.
/// The APK is downloaded inside the app, then the system installer opens.
class UpdatePage extends StatefulWidget {
  const UpdatePage({
    super.key,
    required this.info,
    required this.currentName,
    required this.service,
    required this.installer,
    required this.onLater,
  });

  final UpdateInfo info;
  final String currentName;
  final UpdateService service;
  final Installer installer;
  final VoidCallback onLater;

  @override
  State<UpdatePage> createState() => _UpdatePageState();
}

class _UpdatePageState extends State<UpdatePage> {
  _Phase _phase = _Phase.idle;
  double _progress = 0;
  String _error = '';
  String? _apkPath;

  Future<void> _start() async {
    setState(() {
      _phase = _Phase.downloading;
      _progress = 0;
      _error = '';
    });
    try {
      _apkPath ??= await widget.service.download(
        widget.info,
        await widget.installer.downloadDir(),
        (p) {
          if (mounted) setState(() => _progress = p);
        },
      );
    } on UpdateException catch (e) {
      if (!mounted) return;
      setState(() {
        _phase = _Phase.error;
        _error = e.message;
      });
      return;
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _phase = _Phase.error;
        _error = 'تعذّر تنزيل التحديث، حاول مرة أخرى';
      });
      return;
    }
    await _install();
  }

  Future<void> _install() async {
    if (!mounted) return;
    setState(() => _phase = _Phase.installing);
    final r = await widget.installer.install(_apkPath!);
    if (!mounted) return;
    setState(() {
      switch (r) {
        case InstallResult.started:
          _phase = _Phase.idle;
        case InstallResult.needsPermission:
          _phase = _Phase.needsPermission;
        case InstallResult.failed:
          _phase = _Phase.error;
          _error = 'تعذّر فتح المثبّت، حاول مرة أخرى';
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final busy = _phase == _Phase.downloading || _phase == _Phase.installing;
    final info = widget.info;
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Container(
        key: const ValueKey('update-page'),
        color: AppColors.navy,
        child: SafeArea(
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 28),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Spacer(flex: 2),
                const Center(child: BrandMark(size: 112)),
                const SizedBox(height: 24),
                const Text('تحديث جديد متاح',
                    textAlign: TextAlign.center,
                    style: TextStyle(
                        fontFamily: 'Amiri',
                        fontWeight: FontWeight.w700,
                        fontSize: 34,
                        color: AppColors.offWhite,
                        decoration: TextDecoration.none)),
                const SizedBox(height: 10),
                Text(
                  info.versionName.isEmpty
                      ? 'يتوفر إصدار أحدث من التطبيق'
                      : 'الإصدار ${info.versionName} متاح'
                          '${widget.currentName.isEmpty ? '' : ' (إصدارك الحالي ${widget.currentName})'}',
                  key: const ValueKey('update-versions'),
                  textAlign: TextAlign.center,
                  style: TextStyle(
                      fontFamily: 'NotoNaskhArabic',
                      fontSize: 16,
                      color: AppColors.offWhite.withValues(alpha: 0.8),
                      decoration: TextDecoration.none),
                ),
                if (info.notes.isNotEmpty) ...[
                  const SizedBox(height: 18),
                  Container(
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(
                      color: AppColors.navyCard,
                      borderRadius: BorderRadius.circular(14),
                    ),
                    child: Text(info.notes,
                        key: const ValueKey('update-notes'),
                        style: const TextStyle(
                            fontFamily: 'NotoNaskhArabic',
                            fontSize: 15,
                            height: 1.7,
                            color: AppColors.offWhite,
                            decoration: TextDecoration.none)),
                  ),
                ],
                const Spacer(flex: 2),
                if (_phase == _Phase.downloading)
                  Column(
                    children: [
                      ClipRRect(
                        borderRadius: BorderRadius.circular(3),
                        child: LinearProgressIndicator(
                          key: const ValueKey('update-progress'),
                          value: _progress > 0 ? _progress : null,
                          minHeight: 6,
                          color: AppColors.orange,
                          backgroundColor:
                              AppColors.offWhite.withValues(alpha: 0.2),
                        ),
                      ),
                      const SizedBox(height: 8),
                      Text('جارٍ التنزيل ${toAr((_progress * 100).round())}٪',
                          key: const ValueKey('update-status'),
                          style: const TextStyle(
                              fontFamily: 'NotoNaskhArabic',
                              fontSize: 14,
                              color: AppColors.offWhite,
                              decoration: TextDecoration.none)),
                    ],
                  ),
                if (_phase == _Phase.installing)
                  const Text('جارٍ فتح المثبّت…',
                      key: ValueKey('update-status'),
                      textAlign: TextAlign.center,
                      style: TextStyle(
                          fontFamily: 'NotoNaskhArabic',
                          fontSize: 14,
                          color: AppColors.offWhite,
                          decoration: TextDecoration.none)),
                if (_phase == _Phase.error)
                  Text(_error,
                      key: const ValueKey('update-error'),
                      textAlign: TextAlign.center,
                      style: const TextStyle(
                          fontFamily: 'NotoNaskhArabic',
                          fontSize: 15,
                          color: AppColors.orange,
                          decoration: TextDecoration.none)),
                if (_phase == _Phase.needsPermission)
                  const Text(
                      'اسمح للتطبيق بتثبيت التطبيقات من الإعدادات التي فُتحت، ثم ارجع واضغط «متابعة التثبيت».',
                      key: ValueKey('update-permission'),
                      textAlign: TextAlign.center,
                      style: TextStyle(
                          fontFamily: 'NotoNaskhArabic',
                          fontSize: 15,
                          height: 1.6,
                          color: AppColors.offWhite,
                          decoration: TextDecoration.none)),
                const SizedBox(height: 16),
                SizedBox(
                  height: 52,
                  child: ElevatedButton(
                    key: const ValueKey('update-button'),
                    onPressed: busy
                        ? null
                        : (_phase == _Phase.needsPermission
                            ? _install
                            : _start),
                    style: ElevatedButton.styleFrom(
                      backgroundColor: AppColors.orange,
                      foregroundColor: AppColors.navy,
                      disabledBackgroundColor:
                          AppColors.orange.withValues(alpha: 0.5),
                      disabledForegroundColor: AppColors.navy,
                      elevation: 0,
                      shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(26)),
                      textStyle: const TextStyle(
                          fontFamily: 'NotoNaskhArabic',
                          fontSize: 18,
                          fontWeight: FontWeight.w600),
                    ),
                    child: Text(switch (_phase) {
                      _Phase.needsPermission => 'متابعة التثبيت',
                      _Phase.error => 'إعادة المحاولة',
                      _ => 'تحديث الآن',
                    }),
                  ),
                ),
                const SizedBox(height: 8),
                if (!info.force)
                  TextButton(
                    key: const ValueKey('update-later'),
                    onPressed: busy ? null : widget.onLater,
                    child: Text('لاحقاً',
                        style: TextStyle(
                            fontFamily: 'NotoNaskhArabic',
                            fontSize: 16,
                            color: AppColors.offWhite
                                .withValues(alpha: busy ? 0.3 : 0.8))),
                  )
                else
                  const SizedBox(height: 48),
                const SizedBox(height: 16),
              ],
            ),
          ),
        ),
      ),
    );
  }
}


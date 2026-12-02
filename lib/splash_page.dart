import 'package:material_ui/material_ui.dart';

import 'theme.dart';

/// Start page: app name and branding, shown on launch.
class SplashPage extends StatelessWidget {
  const SplashPage({super.key, this.version = ''});
  final String version;

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Container(
        key: const ValueKey('splash'),
        color: AppColors.navy,
        width: double.infinity,
        height: double.infinity,
        child: SafeArea(
          child: Column(
            children: [
              const Spacer(flex: 3),
              const BrandMark(size: 168),
              const SizedBox(height: 28),
              const Text('القرآن الكريم',
                  style: TextStyle(
                      fontFamily: 'Amiri',
                      fontWeight: FontWeight.w700,
                      fontSize: 44,
                      height: 1.4,
                      color: AppColors.offWhite,
                      decoration: TextDecoration.none)),
              const SizedBox(height: 6),
              Text('اقرأ واستمع',
                  style: TextStyle(
                      fontFamily: 'NotoNaskhArabic',
                      fontSize: 18,
                      color: AppColors.offWhite.withValues(alpha: 0.7),
                      decoration: TextDecoration.none)),
              const Spacer(flex: 3),
              const SizedBox(
                width: 28,
                height: 28,
                child: CircularProgressIndicator(
                    color: AppColors.orange, strokeWidth: 3),
              ),
              const SizedBox(height: 18),
              Text(version.isEmpty ? '' : 'الإصدار $version',
                  style: TextStyle(
                      fontFamily: 'NotoNaskhArabic',
                      fontSize: 13,
                      color: AppColors.offWhite.withValues(alpha: 0.55),
                      decoration: TextDecoration.none)),
              const SizedBox(height: 28),
            ],
          ),
        ),
      ),
    );
  }
}

/// The launcher-icon motif: orange ring around the word "القرآن".
class BrandMark extends StatelessWidget {
  const BrandMark({super.key, this.size = 120});
  final double size;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
      alignment: Alignment.center,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        border: Border.all(color: AppColors.orange, width: size * 0.035),
      ),
      child: Text('القرآن',
          style: TextStyle(
              fontFamily: 'Amiri',
              fontWeight: FontWeight.w700,
              fontSize: size * 0.3,
              height: 1.2,
              color: AppColors.offWhite,
              decoration: TextDecoration.none)),
    );
  }
}

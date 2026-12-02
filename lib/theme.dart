import 'package:material_ui/material_ui.dart';

/// Mandatory palette: off-white 60%, navy 30%, orange 10%. Nothing else.
class AppColors {
  static const offWhite = Color(0xFFF5F2EA);
  static const navy = Color(0xFF1E2A44);
  static const orange = Color(0xFFFF6B1A);
  // Slightly lighter navy for cards in dark mode (spec: "أفتح قليلاً من الكحلي").
  static const navyCard = Color(0xFF2A3859);
}

/// Resolved palette for the current brightness.
class Pal {
  const Pal._(this.dark);
  final bool dark;

  static Pal of(BuildContext c) =>
      Pal._(Theme.of(c).brightness == Brightness.dark);

  Color get bg => dark ? AppColors.navy : AppColors.offWhite;
  Color get card => dark ? AppColors.navyCard : AppColors.offWhite;
  Color get text => dark ? AppColors.offWhite : AppColors.navy;
  Color get subtext => text.withValues(alpha: 0.68);
  Color get border => text.withValues(alpha: 0.18);
  // Header, bottom nav, player bar: always navy with off-white text.
  Color get bar => AppColors.navy;
  Color get onBar => AppColors.offWhite;
  // "Continue reading" card is navy (slightly lighter in dark mode).
  Color get hero => dark ? AppColors.navyCard : AppColors.navy;
}

ThemeData buildTheme(Brightness b) {
  final dark = b == Brightness.dark;
  final bg = dark ? AppColors.navy : AppColors.offWhite;
  final fg = dark ? AppColors.offWhite : AppColors.navy;
  return ThemeData(
    useMaterial3: true,
    brightness: b,
    fontFamily: 'NotoNaskhArabic',
    scaffoldBackgroundColor: bg,
    canvasColor: bg,
    colorScheme: ColorScheme(
      brightness: b,
      primary: AppColors.orange,
      onPrimary: AppColors.navy,
      secondary: AppColors.orange,
      onSecondary: AppColors.navy,
      surface: bg,
      onSurface: fg,
      error: AppColors.orange,
      onError: AppColors.navy,
    ),
    dividerColor: fg.withValues(alpha: 0.14),
    textTheme: ThemeData(brightness: b).textTheme.apply(
          fontFamily: 'NotoNaskhArabic',
          bodyColor: fg,
          displayColor: fg,
        ),
  );
}

import 'package:flutter/widgets.dart';
import 'package:material_ui/material_ui.dart';

import 'data/arabic.dart';
import 'theme.dart';

/// Surah number inside a circle.
class NumCircle extends StatelessWidget {
  const NumCircle(this.n,
      {super.key, this.size = 40, this.filled = false, this.onBar = false});
  final int n;
  final double size;
  final bool filled;
  final bool onBar;

  @override
  Widget build(BuildContext context) {
    final p = Pal.of(context);
    final fg = filled ? AppColors.navy : (onBar ? p.onBar : p.text);
    final line = filled
        ? AppColors.orange
        : (onBar ? p.onBar.withValues(alpha: 0.6) : p.text.withValues(alpha: 0.45));
    return Container(
      width: size,
      height: size,
      alignment: Alignment.center,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: filled ? AppColors.orange : null,
        border: Border.all(color: line, width: 1.5),
      ),
      child: Text(
        toAr(n),
        style: TextStyle(
            color: fg,
            fontSize: size * 0.4,
            fontWeight: FontWeight.w600,
            height: 1.1),
      ),
    );
  }
}

import 'package:shared_preferences/shared_preferences.dart';

class LastRead {
  final int surah;
  final int ayah;
  const LastRead(this.surah, this.ayah);
}

/// Local persistence: theme, reciter, last read position.
class Store {
  Store(this._p);
  final SharedPreferences _p;

  static Future<Store> open() async => Store(await SharedPreferences.getInstance());

  bool? get darkMode => _p.getBool('dark');
  Future<void> setDarkMode(bool v) => _p.setBool('dark', v);

  String get reciter => _p.getString('reciter') ?? 'ar.alafasy';
  Future<void> setReciter(String id) => _p.setString('reciter', id);

  LastRead? get lastRead {
    final s = _p.getInt('lr_surah');
    final a = _p.getInt('lr_ayah');
    if (s == null || a == null || s < 1 || s > 114 || a < 1) return null;
    return LastRead(s, a);
  }

  Future<void> setLastRead(int surah, int ayah) async {
    await _p.setInt('lr_surah', surah);
    await _p.setInt('lr_ayah', ayah);
  }
}

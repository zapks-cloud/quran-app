# القرآن الكريم (Quran App)

تطبيق Flutter للقراءة والاستماع للقرآن الكريم، يعمل على أندرويد وiOS من قاعدة كود واحدة.

A Flutter Quran reader and player for Android and iOS (single codebase). Arabic, RTL, light and dark themes.

## Features
- Surah list (114 surahs) with search that ignores tashkeel and alef / ya / ta marbuta forms (typing "بقر" finds Al-Baqarah) and accepts the surah number.
- "Continue reading" card, backed by the last saved surah and ayah.
- Surah page: Uthmani text from [alquran.cloud](https://alquran.cloud/api), basmala rules (shown above every surah except Al-Fatihah and At-Tawbah, stripped from ayah 1 when the API includes it), one card per ayah.
- Player bar: ayah play/pause, previous / next, play the whole surah (continues into the next surah), five reciters (Alafasy, Husary, Minshawi, Abdul Basit Murattal, Sudais). Changing the reciter keeps the current ayah.
- In-memory cache (a surah is fetched once per session), loading indicator, error message with a retry button, per-ayah audio error messages.
- Palette: off-white `#F5F2EA`, navy `#1E2A44`, orange `#FF6B1A`.

## Build
```
flutter pub get
flutter test
flutter build apk --release
```

Live API check for all 114 surahs and 5 reciters: `dart run tool/check_all.dart`.

## Releases
Pushing a tag like `v1.0.0` runs `.github/workflows/release.yml`, which builds the Android APK (and an AAB when a release keystore is configured), an **unsigned** iOS IPA, and publishes them to GitHub Releases.
The IPA must be signed before it can be installed.

Optional repository secrets for a signed release build: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` (optional). Without them the APK is signed with the debug key.

## License
MIT, copyright ZA ID LH.

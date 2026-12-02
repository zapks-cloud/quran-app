# القرآن الكريم (Quran app)

Native Android app in Java (no frameworks, no Gradle). Arabic, RTL, Amiri font bundled, light and dark themes.

Palette: off-white #F5F2EA (60%), navy #1E2A44 (30%), orange #FF6B1A (10%).

- Home: 114 surahs, search with Arabic normalization, continue-reading card.
- Surah page: basmala rules (none for Al-Fatiha and At-Tawbah), player bar, 5 reciters, last-read saved.
- Splash page and in-app update page (reads `update.json`, downloads the APK inside the app, checks SHA-256, opens the installer).
- Data: https://api.alquran.cloud

## Build
Needs JDK 17 and Android SDK build-tools + platform android-36.
```
KEYSTORE=/path/release.p12 PASSFILE=/path/password.txt tools/build.sh
```
Output: `out/quran-app-1.0.0.apk` (key alias `quran`).

Live API check (114 surahs, 5 reciters): see `tools/Check.java` (needs org.json on the classpath).

## Releases
Built locally and uploaded to GitHub Releases. Android only. If you have an older WebView v1.0.0 APK, uninstall it first (different signing key).

## License
MIT, copyright ZA ID LH.

## Recitation audio

Recitations are streamed, never bundled. By default the app plays one full-surah file per surah from mp3quran.net and highlights the ayah being recited using mp3quran.net timing data. It falls back to ayah-by-ayah files from Al Quran Cloud if a full file or its timings cannot be loaded. Since 2.6.1 the reciter list (244 reciters, 299 recitations at the time of writing) is loaded from the mp3quran.net API at runtime and cached on the device; only the surahs a recitation actually has are playable, and reciters without timing data get an estimated ayah highlight (labelled تقريبي). The reciter sheet lists exact-timing reciters first with a pinned icon legend, groups multiple recitations per reciter under an exclusive accordion, and can be enlarged by a header button or by dragging the handle up. Sources, checks and terms: [docs/AUDIO_SOURCES.md](docs/AUDIO_SOURCES.md).

## Adhkar data

The adhkar in `assets/adhkar.json` come from two MIT-licensed public datasets. Sources, licenses, selection and the verification result are in [docs/ADHKAR_SOURCES.md](docs/ADHKAR_SOURCES.md).

## v2.0.0 design

Dark-first emerald / gold / mint palette, three tabs (Quran, Adhkar, Settings), Amiri for
ayahs and titles, system sans-serif for UI text. Duas come from Hisn al-Muslim (see docs/ADHKAR_SOURCES.md).

## v2.1.0

Tafsir per ayah (Al-Muyassar `ar.muyassar` and Al-Jalalayn `ar.jalalayn`) from api.alquran.cloud, fetched once per surah and saved on the device. Restyled update page.

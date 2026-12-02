# Recitation audio sources

The app streams recitations. No audio is bundled in the APK and nothing is stored by the app.

## Full-surah files (default, v2.6.0)

Source: mp3quran.net (https://www.mp3quran.net). One MP3 per surah:
`https://cdn.mp3quran.net/audio/<folder>/<NNN>.mp3`

| Reciter in the app | Folder | Narration |
| --- | --- | --- |
| مشاري العفاسي | mishary-alafasy/r1 | Hafs, murattal |
| محمود خليل الحصري | mahmoud-husary/r1 | Hafs, murattal |
| محمد صديق المنشاوي | muhammad-minshawi/r1 | Hafs, murattal |
| عبد الباسط عبد الصمد (مرتل) | abdulbasit-abdulsamad/r3 | Hafs, murattal |
| عبد الرحمن السديس | abdulrahman-sudais/r1 | Hafs, murattal |

Checked on 2026-12-02: every surah 1 to 114 of the five folders answers HTTP 200 and supports range requests.

Ayah timings (to highlight the ayah being recited) come from
`https://www.mp3quran.net/api/v3/ayat_timing?surah=<n>&read=<id>`, with read ids 123, 118, 112, 53 and 54 in the same order as the table.
Checked: the last ayah end time matches the real file length to within about 3 seconds for surahs 1 and 112 for all five reciters.
If the timings cannot be loaded or the full file fails, the app plays ayah by ayah instead.

Terms: https://www.mp3quran.net/privacy-en.html says "All rights are available to everyone, and we allow any visitor or developer to copy any material or use any link on the website." This is a general permission, not a licence per reciter. Copyright in each recitation stays with the reciter or the rights holder. The app only streams and credits the source.

## Ayah-by-ayah files (fallback)

Source: Al Quran Cloud / Islamic Network CDN (https://cdn.islamic.network), through https://api.alquran.cloud/v1. Terms: https://alquran.cloud/terms-and-conditions. Copyright stays with the reciters.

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

## All reciters (v2.6.1)

The reciter list comes from `https://www.mp3quran.net/api/v3/reciters?language=ar` at runtime (cached in the app's private storage, refreshed after 24 hours). Each recitation has a `server` folder and a `surah_list`; the file is `<server>NNN.mp3`. Names are shown as the reciter name, plus the riwaya/recitation name when a reciter has several.
Timing reads come from `https://www.mp3quran.net/api/v3/ayat_timing/reads`, matched to a recitation by folder URL.
Checked on 2026-12-02: 299 recitations, all https; HEAD on the first, middle and last listed surah of each (894 files) all answered 200; 115 recitations have timing data, and for 21 of those some surahs fail the app's validity rules (then those surahs play without highlight). Timing end versus real file length was compared for 12 random recitations (surah 112): within 3 seconds.
Same terms and attribution as above.

## Estimated ayah highlight (v2.6.2)

For recitations without timing data (and for the 438 surahs whose timing fails the validity rule) the app estimates the ayah boundaries: it fetches the real timings of the five built-in reciters for that surah, keeps the 3 whose surah length is closest to the real file duration, averages their normalised ayah boundaries and scales them to the real duration. The highlight is labelled "تقريبي".
Measured on 141 (recitation, surah) pairs from 18 recitations that do have real timing (surahs 1, 18, 36, 55, 67, 78, 93, 112), comparing the estimate with the real timing: ayah shown correctly 53% of the time, within one ayah 86%, mean absolute boundary error 7.2 s (3.2% of the file length; about 1 to 2 s for short surahs, 13 to 18 s for surahs 18 and 36). Estimating from ayah text length alone scored 43% / 79% / 3.8%.

## Ayah-by-ayah files (fallback)

Source: Al Quran Cloud / Islamic Network CDN (https://cdn.islamic.network), through https://api.alquran.cloud/v1. Terms: https://alquran.cloud/terms-and-conditions. Copyright stays with the reciters.

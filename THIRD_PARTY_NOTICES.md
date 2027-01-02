# Third-party material

The [MIT License](LICENSE) covers the source code and artwork made for Muslim Auto. It does not cover the following.

## Open source, under their own licences

| Material | Licence |
| --- | --- |
| Fonts: Amiri Quran, Cormorant Garamond, IBM Plex Sans Thai, Taviraj | [SIL Open Font License 1.1](licenses/OFL.txt) |
| Page, Juz, Hizb and Ruku starts, from [quran-meta](https://www.npmjs.com/package/quran-meta) | [MIT](app/src/main/assets/quran_divisions_LICENSE.txt) |
| AndroidX libraries | [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| Map data and tiles © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), fetched while the app runs | ODbL |

## Source and rights not yet established

No permission to reuse these is given here. Check them before redistributing the app.

- The Qur'an text and its Thai and English translations (`app/src/main/assets/quran_verses_th_en.tsv.gz`)
- The Adhan recordings (`app/src/main/assets/adhan_audio`)
- The Du'a recordings (`app/src/main/assets/dua_audio`)

## UmmahAPI

The longer Du'a collection and the 99 Names of Allah are fetched from [UmmahAPI](https://ummahapi.com) while the app runs and kept on that phone. The service is free to call and states no licence for its data, so none of it is in this repository or the app. The Thai beside it (`app/src/main/assets/dua_library_th.json`, `home/AsmaulHusnaThai.kt`) was translated from the Arabic by AI and has not been reviewed.

## Thai Tafsir

`app/src/main/assets/tafsir_th` is a machine translation of Tafsir Ibn Kathir that has not been reviewed.

## Services

Recitations, prayer times, weather, air quality and places come from online services while the app runs, each under its own terms. PM2.5 in Thailand is from [Air4Thai](http://air4thai.pcd.go.th), the Pollution Control Department; weather and model estimates are from [Open-Meteo](https://open-meteo.com) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)). YouTube is a trademark of Google LLC.

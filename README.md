# Lapis Suara

Penampil bentuk suara berlapis (frekuensi x waktu) untuk Android. Aplikasi web (`app/src/main/assets/index.html`) dibungkus WebView.

- Satu garis per suara, warna = kecerahan; lapis frekuensi dengan rentang yang bisa diubah
- Putar/jeda, tempo, zoom, gulir; sentuh dan tarik titik pada garis untuk melengkungkan atau meregangkannya
- "Hasil edit" memutar rekonstruksi dari garis yang sudah diubah
- Muat file audio, rekam mic, atau Demo

## Build
Unggah zip ini ke root repo (branch `main`). `extract.yml` mengekstrak, `build.yml` membangun APK.
APK: Actions > run terbaru > Artifacts > `LapisSuara-debug-apk`.
Workflow tidak ditimpa dari dalam zip; pasang `.github/workflows/` sekali secara manual.

# FreeStream

Aplikasi Android anime streaming (untuk belajar) dibangun dengan **Kotlin + Jetpack Compose + Material 3** bergaya UI **Apple TV / iOS** (adaptif Light & Dark mengikuti sistem), tanpa autentikasi, terhubung ke backend publik `https://api.aniverse.nl`.

## Fitur Utama
- **Tanpa Login:** Fokus langsung menonton anime.
- **Beranda (Tonton Sekarang):** Hero Spotlight carousel, Lanjutkan Menonton (lokal), Tayang Hari Ini, Sedang Tayang (Ongoing), dan Top Anime.
- **Jelajah:** Pencarian dengan debounce + filter status (`Ongoing` / `Completed`) dan hari tayang + infinite scroll.
- **Detail Anime:** Header sinematik ala Apple TV+, sinopsis, daftar episode (bisa diurutkan terbaru/terlama), related anime, dan rekomendasi.
- **Player:** Custom WebView embed player dengan fullscreen landscape, pemblokir redirect iklan eksternal, switcher server & kualitas (`480p` / `720p`), navigasi episode sebelumnya/selanjutnya, serta tombol laporkan link rusak (`POST /report`).
- **Pustaka Lokal (Room DB):** Favorit dan Riwayat Tontonan tersimpan langsung di perangkat.

## Build Otomatis via GitHub Actions (Trigger Push Tag)
Workflow ada di `.github/workflows/android_release.yml` dan **hanya berjalan ketika kamu push tag baru berawalan `v`** (tidak berjalan saat push commit biasa):

```bash
git tag v1.0.0
git push origin v1.0.0
```

### Opsional: Signing Release APK (seperti `AdSkip`)
Jika ingin menghasilkan **Signed Release APK**, tambahkan 4 Repository Secrets di GitHub (**Settings → Secrets and variables → Actions**):
1. `SIGNING_KEY_STORE_BASE64` — hasil `base64 -w 0 release.jks`
2. `SIGNING_STORE_PASSWORD`
3. `SIGNING_KEY_ALIAS`
4. `SIGNING_KEY_PASSWORD`

Jika secrets belum diset, workflow otomatis melakukan fallback ke `assembleDebug` agar APK tetap bisa diunduh dan langsung diinstal dari halaman GitHub Releases.

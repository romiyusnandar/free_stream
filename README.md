<div align="center">

# FreeStream

**Aplikasi streaming & unduh anime Android gratis tanpa login, dengan antarmuka Android Material 3 Expressive yang bersih dan ringan.**

[![Download Latest APK](https://img.shields.io/badge/Download_APK_Terbaru-GitHub_Releases-2563EB?style=for-the-badge&logo=android&logoColor=white)](https://github.com/romiyusnandar/free_stream/releases/latest)

[![Latest Release](https://img.shields.io/github/v/release/romiyusnandar/free_stream?style=flat-square&label=Versi%20Terbaru&color=2563EB)](https://github.com/romiyusnandar/free_stream/releases/latest)
![Android](https://img.shields.io/badge/Android-7.0%20%E2%80%93%2015%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Zero Auth](https://img.shields.io/badge/Login-Tidak%20Perlu%20Akun-64748B?style=flat-square)

</div>

---

## Tampilan Aplikasi

| Beranda | Jelajah | Detail Anime |
| :---: | :---: | :---: |
| ![Beranda](docs/screenshots/home.png) | ![Jelajah](docs/screenshots/explore.png) | ![Detail Anime](docs/screenshots/detail.png) |

| Pemutar Video | Pustaka | Pengaturan |
| :---: | :---: | :---: |
| ![Pemutar Video](docs/screenshots/player.png) | ![Pustaka](docs/screenshots/library.png) | ![Pengaturan](docs/screenshots/settings.png) |

---

## Fitur Utama

### 1. Langsung Nonton Tanpa Akun
- Tidak perlu login, daftar, atau verifikasi — buka aplikasi dan langsung tonton anime favoritmu.
- Semua riwayat tontonan, favorit, dan daftar unduhan disimpan secara lokal di perangkatmu.

### 2. Beranda & Katalog Lengkap
- **Hero Spotlight Carousel** untuk anime unggulan dengan akses cepat *Tonton Sekarang*.
- **Lanjutkan Menonton** otomatis menyimpan posisi menit terakhir setiap episode yang kamu tonton.
- **Grid 3 Kolom** untuk **Tayang Hari Ini**, **Sedang Tayang** (dilengkapi tombol *Lihat Lainnya* agar navigasi tetap ringkas), dan **Top Anime** (*Anime dengan rating tertinggi*).
- **Jelajah & Filter Cepat** dengan pencarian judul instan, filter **Hari Tayang** (Senin–Minggu), dan filter **Genre**.

### 3. Pemutar Video Native (ExoPlayer)
- Pemutaran langsung dengan **Media3 ExoPlayer** — mendukung pemilihan server & resolusi (`480p` / `720p`), kontrol kecepatan putar (`0.75x` – `2.0x`), dan **Putar Otomatis** ke episode berikutnya.
- **Mini Player melayang** ala YouTube (geser ke bawah / tekan Back untuk mengecilkan video sambil menjelajah halaman lain) serta dukungan **Picture-in-Picture (PiP)**.
- Aplikasi dikunci **Portrait** agar nyaman digunakan satu tangan, dan otomatis masuk **Landscape Fullscreen** hanya saat tombol layar penuh pada player ditekan.

### 4. Unduhan & Mode Offline 100% Bebas Kuota
- **Unduh Satuan & Batch** langsung dari halaman Detail Anime (mendukung MP4 via Android `DownloadManager` maupun HLS segment downloader) tersimpan rapi ke `Downloads/FreeStream`.
- **Impor Video Lokal** menggunakan *Android System Picker* (SAF) tanpa memerlukan izin baca galeri/media tambahan.
- **Proteksi Data 0 Byte saat Offline:** Episode yang sudah diunduh atau diimpor selalu diputar langsung dari penyimpanan lokal menggunakan *local-only DataSource* (ditandai dengan badge **`OFFLINE • Lokal`**) sehingga tidak pernah diam-diam menyedot kuota internet.
- Mendukung pemutaran di player internal maupun **Buka di Pemutar Eksternal** (MX Player, VLC, dll.), serta hapus satuan, multi-pilih, atau hapus semua.

### 5. Desain Android Material 3 Expressive & Pengaturan Lengkap
- **Material You (Warna Dinamis)** pada Android 12+ yang otomatis menyesuaikan warna aplikasi dan *floating capsule navbar* dengan wallpaper sistem, plus pilihan tema **Sistem / Terang / Gelap**.
- **Collapsing Toolbar** bergaya Settings AOSP di Pengaturan, Tentang Aplikasi, Pustaka, dan Detail Anime (kompatibel penuh mulai Android 7 sampai Android 15).
- **Bahasa Judul** fleksibel (**Jepang** / **Inggris**), pembersih cache, halaman **Tentang Aplikasi** dengan changelog live, serta **Pembaruan Otomatis** langsung dari GitHub Releases.

---

## Teknologi

- **Kotlin** & **Jetpack Compose** (Material 3)
- **Media3 ExoPlayer** untuk pemutaran streaming & lokal
- **Room Database** untuk penyimpanan lokal (Riwayat, Favorit, Unduhan)
- **Retrofit**, **OkHttp**, & **Kotlinx Serialization**
- **Coil 3** untuk pemuatan poster & thumbnail

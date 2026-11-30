# FreeStream

Aplikasi streaming anime Android yang dirancang dengan tampilan bersih dan modern bergaya Apple di atas Material 3, tanpa perlu login atau membuat akun.

## Fitur Utama

- **Langsung Nonton Tanpa Akun** — Tidak ada halaman login atau registrasi; buka aplikasi dan langsung tonton anime favoritmu.
- **Beranda Sinematik** — Dilengkapi Hero Spotlight carousel, daftar *Lanjutkan Menonton*, *Tayang Hari Ini*, *Sedang Tayang (Ongoing)*, serta *Top Anime*.
- **Jelajah & Pencarian Cepat** — Cari judul anime secara instan, atau telusuri katalog dengan filter status (`Ongoing` / `Completed`) dan hari tayang.
- **Detail Anime Lengkap** — Menampilkan informasi rating, studio, genre, sinopsis, daftar episode (urut terbaru/terlama), anime terkait/season lain, dan rekomendasi serupa.
- **Video Player Terintegrasi** — Mendukung pemutaran layar penuh (*landscape fullscreen*), pilihan server & kualitas video (`480p` / `720p`), navigasi episode sebelumnya/selanjutnya, pemblokir redirect eksternal, serta fitur laporkan link rusak.
- **Pustaka Lokal (Favorit & Riwayat)** — Simpan anime favorit dan pantau riwayat tontonan langsung di perangkat tanpa perlu autentikasi.
- **Pengaturan & Pembaruan Otomatis** — Menampilkan versi aplikasi, tombol cek pembaruan manual, serta toggle pembaruan otomatis langsung dari GitHub Releases.
- **Tema Adaptif Light & Dark** — Menyesuaikan otomatis dengan tema sistem perangkat dengan tipografi rapi, sudut membulat besar, dan bilah navigasi *liquid glass* dengan animasi transisi halus.

## Teknologi

- **Kotlin** & **Jetpack Compose** (Material 3)
- **Room Database** untuk penyimpanan favorit & riwayat lokal
- **Retrofit**, **OkHttp**, & **Kotlinx Serialization** untuk konsumsi REST API
- **Coil 3** untuk pemuatan gambar poster dan thumbnail

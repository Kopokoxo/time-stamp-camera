# GeoStamp Cam

![Version](https://img.shields.io/badge/versi-v1.2-FFC857?style=for-the-badge)
![Build](https://img.shields.io/badge/build-3-56B4E9?style=for-the-badge)
![Platform](https://img.shields.io/badge/Android-7.0%2B-38D39F?style=for-the-badge&logo=android&logoColor=white)

Kamera timestamp Android bergaya klasik ringan dengan **peta mini Google Street View**, **kompas bulat transparan**, **keterangan GPS lengkap**, **ikon bergaya Google Camera**, dan **kustomisasi font watermark**.

---

## Rilis Terbaru

- **Versi Saat Ini:** `v1.2` (Build `3`)
- **Pembaruan Rilis:** Halaman **Releases** di sisi kanan repo akan dibuat dan diperbarui **otomatis** oleh GitHub Actions setiap kali `versionName` di `app/build.gradle.kts` dinaikkan lalu di-push ke branch `main`.

> Unduh APK terbaru langsung melalui menu **Releases** di halaman utama repository ini.

---

## Fitur Utama

- **Gaya Timestamp Klasik Ringan:**
  - **Kompas bulat transparan (N / E / S / W + jarum biru)** di kiri atas mengikuti sensor arah perangkat secara real-time.
  - **Peta jalan mini semi-transparan** menempel di sudut kiri bawah dengan pin lokasi merah (mendukung gaya *Google Street*, *OSM Klasik*, dan *Mode Gelap*).
  - **Teks putih rata kanan bertingkat** tanpa kotak latar gelap (dengan bayangan tipis agar tetap jelas di berbagai kondisi cahaya):
    1. Tanggal & waktu (`dd MMM yyyy HH.mm.ss`)
    2. Koordinat GPS format **DMS** (atau Desimal)
    3. Derajat & arah mata angin kompas (`195° S`)
    4. Alamat lengkap per baris (jalan, kelurahan/desa, kecamatan, kabupaten/kota, provinsi)
    5. Ketinggian (`Altitude: ...msnm`)
    6. Kecepatan (`Speed: ...km/h`)
    7. **Index number** otomatis yang bertambah setiap kali mengambil foto
    8. Catatan khusus opsional
- **Antarmuka Minimalis (1 Tombol Gerigi):**
  - Seluruh pengaturan kamera (Flash, Rasio `4:3` / `16:9` / `1:1`, Garis Grid), font, transparansi peta, kompas, dan nomor index terpusat di **1 tombol gerigi** di sudut kanan atas.
  - Ketuk **peta mini** untuk membuka detail GPS, menyalin koordinat, atau membuka lokasi langsung di **Google Street View** / **Google Maps**.
- **Stamp Foto dari Galeri (Waktu & Lokasi Kustom):**
  - Tombol khusus **Stamp Foto Galeri** di layar kamera dan galeri (memakai Android Photo Picker tanpa izin penyimpanan berlebih).
  - Otomatis membaca tanggal & koordinat EXIF asli foto jika tersedia, lalu bisa diubah bebas: tanggal, jam, detik, pencarian nama lokasi/jalan, latitude/longitude manual, alamat per baris, altitude, arah kompas, index number, catatan, dan font.
  - Menyimpan hasil dengan rasio foto asli ke album **`Pictures/GeoStampCam`**.
- **6 Pilihan Font Watermark Lokal:**
  - Jakarta Sans, Oswald, JetBrains Mono, Space Grotesk, Poppins, dan Playfair Display (tersimpan langsung di dalam APK agar tampil konsisten tanpa internet).
- **Kamera & Galeri Asli:**
  - CameraX (kamera belakang/depan, pinch-to-zoom, tap-to-focus).
  - Hasil foto otomatis ditempel watermark sesuai pratinjau, diberi metadata EXIF GPS, dan disimpan ke album **`Pictures/GeoStampCam`**.
  - Galeri bawaan dengan zoom, berbagi, dan hapus foto.
- **Ikon Aplikasi Bergaya Google Camera:**
  - Adaptive icon lensa minimalis dengan latar bersih untuk semua ukuran layar.

---

## Cara Update & Rilis Otomatis

Workflow GitHub Actions (`.github/workflows/auto-release.yml`) sudah disiapkan agar setiap pembaruan versi otomatis tampil di halaman utama repository:

1. Ubah `versionCode` dan `versionName` di `app/build.gradle.kts`, contoh:
   ```kotlin
   versionCode = 2
   versionName = "1.1"
   ```
2. Tambahkan catatan perubahan pada `CHANGELOG.md`.
3. Push perubahan ke branch `main`.
4. GitHub Actions akan otomatis:
   - Memperbarui badge versi dan bagian **Rilis Terbaru** di `README.md`.
   - Mem-build file APK (`GeoStampCam-v<versi>.apk`).
   - Membuat **Tag & GitHub Release** `v<versi>` sebagai rilis terbaru di halaman utama repo dan melampirkan APK-nya.

---

## Riwayat Versi

Lihat rincian lengkap setiap pembaruan di [CHANGELOG.md](CHANGELOG.md).

- **v1.2** — Optimasi ukuran APK Release menjadi **~3,1 MB** dengan mengganti paket ikon berat ke vektor ringan, kompresi ikon launcher, serta mengaktifkan R8 minification & resource shrinking. GitHub Actions kini otomatis merilis APK versi Release yang ringkas.
- **v1.1** — Tambah fitur **Stamp Foto Galeri** dengan tombol khusus, pembacaan EXIF otomatis, atur tanggal/jam/detik, pencarian nama lokasi & alamat bertingkat, latitude/longitude manual, serta simpan rasio foto asli.
- **v1.0** — Rilis perdana GeoStamp Cam dengan kompas bulat, peta jalan mini semi-transparan, alamat GPS bertingkat, index number otomatis, 6 font kustom, ikon Google Camera, dan UI 1 tombol gerigi.

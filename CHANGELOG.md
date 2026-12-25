# Changelog

Semua perubahan penting pada **GeoStamp Cam** akan dicatat di file ini.

## [v1.2] - 2026-12-25
### Dioptimalkan
- Ukuran APK Release berhasil diperkecil menjadi **~3,1 MB** dengan mengaktifkan `isMinifyEnabled = true` dan `isShrinkResources = true` (R8).
- Mengganti dependensi `material-icons-extended` dengan 14 ikon vektor ringan di `res/drawable/` dan mengompresi aset ikon launcher (`ic_launcher_art.png` dari 828 KB menjadi 72 KB).
- Menambahkan aturan ProGuard/R8 khusus untuk menjaga model data, resource font, CameraX, OkHttp, Coil, dan Play Services Location.
- Workflow GitHub Actions (`auto-release.yml`) kini otomatis mem-build dan melampirkan APK **Release** yang ringkas ke GitHub Releases.

## [v1.1] - 2026-12-25
### Ditambahkan
- Fitur **Stamp Foto Galeri** dengan tombol khusus **Stamp Foto Galeri** di layar kamera dan ikon tambah di halaman Galeri (menggunakan Android Photo Picker tanpa izin penyimpanan berlebih).
- Pembacaan otomatis tanggal & koordinat GPS dari metadata EXIF foto asli (jika tersedia).
- Pengaturan bebas tanggal (`DatePicker`), jam (`TimePicker`), detik, pencarian lokasi/nama jalan (Geocoder), koordinat manual (`Latitude`/`Longitude`), alamat bertingkat per baris, altitude, arah kompas, index number, catatan khusus, peta, dan font.
- Opsi penyimpanan foto galeri dengan mempertahankan rasio asli foto (tanpa terpotong ke rasio kamera).
- Pengecekan tag rilis GitHub Actions diperkuat menggunakan `git ls-remote --tags` dan `refs/tags/`.

## [v1.0] - 2026-12-25
### Ditambahkan
- Kamera real-time CameraX (kamera depan/belakang, tap-to-focus, pinch-to-zoom, flash, rasio `4:3`/`16:9`/`1:1`, grid).
- Kompas bulat transparan (`N`/`E`/`S`/`W` + jarum biru) di sudut kiri atas menggunakan sensor kompas perangkat.
- Peta jalan mini semi-transparan bergaya Google Street View di sudut kiri bawah (pilihan *Google Street*, *OSM Klasik*, *Mode Gelap*).
- Teks timestamp putih rata kanan bertingkat tanpa kotak latar: tanggal & jam, koordinat DMS/Desimal, arah derajat, alamat GPS per baris, Altitude, Speed, dan Index number otomatis.
- 6 pilihan font kustom lokal untuk watermark (*Jakarta Sans*, *Oswald*, *JetBrains Mono*, *Space Grotesk*, *Poppins*, *Playfair*).
- Pengaturan terpusat dalam 1 tombol gerigi di sudut kanan atas.
- Detail lokasi GPS dengan pintasan ke Google Street View dan Google Maps.
- Galeri bawaan (`Pictures/GeoStampCam`) dengan pratinjau zoom, bagikan, dan hapus foto.
- Adaptive launcher icon bergaya Google Camera.
- Workflow GitHub Actions untuk pembaruan badge `README.md` dan pembuatan GitHub Release APK otomatis berdasarkan `versionName`.

<div align="center">
  <img src="app/src/main/res/mipmap-xhdpi/banner.png" alt="NuvCloudTV" width="320" />
</div>

# NuvCloudTV

Pemutar media sumber terbuka untuk Android TV. Akses beranda, pencarian, koleksi, kalender, dan pengaturan dari menu horizontal di atas layar. NuvCloudTV tidak menyertakan katalog berbayar atau sumber video bawaan. Gunakan sumber yang Anda berhak akses.

## Fitur

- **Navigasi remote** — Tekan Atas dari baris pertama atau tahan Kembali di layar utama untuk menuju menu. Pilih tab dengan Kiri dan Kanan, tekan OK untuk membuka, lalu Bawah untuk kembali ke konten. Tab aktif berwarna hijau kebiruan dan fokus remote berwarna putih.
- **Beranda sinematik** — Poster, latar lebar, rekomendasi, dan Lanjutkan Menonton. Sidebar mengambang tetap tersedia lewat pengaturan tata letak.
- **TV dengan RAM 1–2 GB** — Profil memori membatasi cache gambar, pemrosesan paralel, buffer trailer, dan efek blur sesuai perangkat. TV kelas 1 GB menjalankan maksimal tiga penyedia dan dua unduhan ekstensi secara paralel. Batas pada kelas 2 GB adalah lima penyedia dan tiga unduhan.
- **Profil dan koleksi** — Beralih profil, kelola daftar tontonan, dan lanjutkan pemutaran dari posisi terakhir.
- **CloudStream** — Varian `full` dapat memuat ekstensi penyedia yang kompatibel dari repositori eksternal.

## Menambahkan ekstensi

1. Pada varian `full`, gunakan mode **Lanjutan**. Buka **Pengaturan → Konten & Penemuan → Plugin → Tambah repositori**.
2. Masukkan URL HTTPS manifest `repo.json` dengan `pluginLists`, atau URL daftar `plugins.json` secara langsung.
3. Aktifkan penyedia yang diinginkan dan periksa sumber di halaman pemutaran.

Ekstensi `.cs3` menjalankan kode di dalam aplikasi. Tambahkan hanya repositori tepercaya. Kompatibilitas bergantung pada API yang digunakan penyedia. Varian Play Store tidak memuat ekstensi ini.

## APK dan build

[Build pengujian di GitHub Actions](../../actions/workflows/nuvcloud-compact.yml) menghasilkan dua APK terpisah jika proses berhasil. Gunakan `arm64-v8a` untuk Android ARM 64-bit atau `armeabi-v7a` untuk Android ARM 32-bit. Paket Compact menyediakan bahasa Indonesia dan Inggris. APK CI menggunakan kunci pengujian sementara sehingga pembaruan di atas instalasi dengan tanda tangan berbeda akan gagal.

Untuk build lokal, gunakan JDK 17, Android SDK 36, dan NDK 29.0.14206865. Lihat [contoh konfigurasi](local.example.properties) untuk layanan opsional. Contoh berikut menggunakan Bash dan kunci debug untuk pengujian.

```bash
Invoke-ProjectGit clone -b feat/lite-appletv-ui https://github.com/alfinzahalfin/NuvioTV.git
cd NuvioTV
python3 native/usenet/scripts/fetch_prebuilts.py
python3 native/usenet/scripts/check_prebuilts.py
CI_USE_DEBUG_SIGNING=true ./gradlew -PcompactTv=true :app:assembleFullRelease
```

APK berada di `app/build/outputs/apk/full/release/`. Hapus `-PcompactTv=true` untuk membangun seluruh pilihan bahasa, x86, dan APK universal. Untuk distribusi, gunakan kunci rilis sendiri secara konsisten.

## Asal proyek dan lisensi

NuvCloudTV merupakan fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) dengan perubahan pada antarmuka, penggunaan memori, dan dukungan repositori ekstensi. Terima kasih kepada para kontributor proyek asal. Kode sumber tersedia di bawah [GNU GPL v3](LICENSE).

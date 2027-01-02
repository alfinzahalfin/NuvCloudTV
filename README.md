<div align="center">
  <img src="assets/brand/nuvcloudtv.png" alt="NuvCloudTV" width="320" />
  <h1>NuvCloudTV</h1>
  <p>Aplikasi streaming untuk Android TV yang mendukung plugin Nuvio dan ekstensi CloudStream.</p>
  <p>
    <a href="https://github.com/alfinzahalfin/NuvCloudTV/releases/download/v2.2.1-beta.2/NuvCloudTV-universal-compact.apk"><strong>Unduh APK Universal · 2.2.1 Beta 2</strong></a> ·
    <a href="https://github.com/alfinzahalfin/NuvCloudTV/releases/latest">Versi stabil</a>
  </p>
</div>

Satu APK untuk Android TV 7.0 ke atas, baik ARM 32-bit maupun 64-bit. Pasang langsung tanpa mencopot versi lama agar profil tetap tersimpan.

Aplikasi tidak menyediakan konten bawaan. Gunakan hanya plugin dan ekstensi tepercaya.

## Membangun dari kode sumber

<details>
<summary>Lihat petunjuk build</summary>

Fitur NuvCloudTV terbaru berada di branch [`beta/2.2.0`](https://github.com/alfinzahalfin/NuvCloudTV/tree/beta/2.2.0). Gunakan JDK 17, Android SDK 36, dan NDK 29.0.14206865. Lihat [contoh konfigurasi](local.example.properties) untuk layanan opsional. Contoh berikut menggunakan Bash dan kunci debug untuk pengujian.

```bash
git clone -b beta/2.2.0 https://github.com/alfinzahalfin/NuvCloudTV.git
cd NuvCloudTV
# Untuk checkout baru tanpa local.properties
python3 scripts/configure_tv_login.py
python3 native/usenet/scripts/fetch_prebuilts.py
python3 native/usenet/scripts/check_prebuilts.py
CI_USE_DEBUG_SIGNING=true ./gradlew -PcompactTv=true :app:assembleFullRelease
```

APK berada di `app/build/outputs/apk/full/release/`. Pilih `app-full-universal-release.apk` untuk paket universal. Untuk distribusi, gunakan kunci rilis sendiri secara konsisten.

</details>

## Asal proyek dan lisensi

NuvCloudTV merupakan fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) dengan perubahan pada antarmuka, penggunaan memori, alur pemutaran, dan dukungan repositori ekstensi. Terima kasih kepada para kontributor proyek asal. Kode sumber tersedia di bawah [GNU GPL v3](LICENSE).

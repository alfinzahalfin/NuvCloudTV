<div align="center">
  <img src="assets/brand/nuvcloudtv.png" alt="NuvCloudTV" width="320" />
  <h1>NuvCloudTV</h1>
  <p>Aplikasi streaming untuk Android TV yang mendukung plugin Nuvio dan ekstensi CloudStream.</p>
  <p>
    <a href="https://github.com/alfinzahalfin/NuvCloudTV/releases/latest"><strong>Unduh APK stabil</strong></a> ·
    <a href="https://github.com/alfinzahalfin/NuvCloudTV/releases"><strong>Semua rilis</strong></a> ·
    <a href="#pilih-apk">Pilih APK</a>
  </p>
</div>

Cari dan putar film atau serial dari berbagai sumber dengan remote TV. NuvCloudTV tidak menyediakan konten bawaan. Gunakan hanya plugin dan ekstensi tepercaya.

## Pilih APK

Mendukung Android 7.0 ke atas. Sudah memasang versi sebelumnya? Periksa pembaruan langsung di TV untuk memperbarui tanpa menghapus aplikasi.

| Sistem Android TV | Small | Compact |
| --- | --- | --- |
| ARM 64-bit | [Unduh Small](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-arm64-v8a-small.apk) | [Unduh Compact](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-arm64-v8a-compact.apk) |
| ARM 32-bit | [Unduh Small](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-armeabi-v7a-small.apk) | [Unduh Compact](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-armeabi-v7a-compact.apk) |

Pilih **Small** untuk menghemat ruang, atau **Compact** jika Anda menggunakan sinkronisasi subtitle berbasis suara. Kedua varian memakai sertifikat dan ID aplikasi yang sama.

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

APK berada di `app/build/outputs/apk/full/release/`. Tambahkan `-PomitSpeechSync=true` untuk paket kecil (Small). Hapus `-PcompactTv=true` untuk membangun seluruh pilihan bahasa, x86, dan APK universal. Untuk distribusi, gunakan kunci rilis sendiri secara konsisten.

</details>

## Asal proyek dan lisensi

NuvCloudTV merupakan fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) dengan perubahan pada antarmuka, penggunaan memori, alur pemutaran, dan dukungan repositori ekstensi. Terima kasih kepada para kontributor proyek asal. Kode sumber tersedia di bawah [GNU GPL v3](LICENSE).

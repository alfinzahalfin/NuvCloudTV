<div align="center">
  <img src="assets/brand/nuvcloudtv.png" alt="NuvCloudTV" width="320" />
  <h1>NuvCloudTV</h1>
  <p>Satu beranda Android TV untuk menjelajah katalog CloudStream dari banyak provider sekaligus.</p>
  <p>
    <a href="https://github.com/alfinzahalfin/NuvCloudTV/releases/latest"><strong>Unduh APK stabil</strong></a> ·
    <a href="https://github.com/alfinzahalfin/NuvCloudTV/releases"><strong>Semua rilis</strong></a> ·
    <a href="#pilih-apk">Pilih APK</a>
  </p>
</div>

## Tentang NuvCloudTV

NuvCloudTV adalah fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) yang dirancang khusus untuk **Android TV**. Aplikasi menggabungkan beberapa katalog CloudStream ke dalam satu beranda, dengan navigasi penuh remote, manajemen memori hemat untuk TV RAM kecil, serta alur pemutaran yang lebih tenang: metadata dimuat lebih dulu, sumber dicari hanya saat pengguna menekan **Putar**.

- 🎯 Dirancang untuk remote TV (D-pad), tanpa membutuhkan layar sentuh atau mouse.
- 📦 Mendukung Android 7.0 (API 24) ke atas, ARM 32-bit & 64-bit.
- 🧠 Ramah perangkat RAM 1–2 GB dengan mode performa dan pembatalan pekerjaan yang tidak relevan.
- 🔒 ID aplikasi `com.nuvcloud.tv` — dapat dipasang berdampingan dengan Nuvio TV.

> Aplikasi tidak menyertakan konten apa pun. Tambahkan hanya repositori ekstensi yang tepercaya, karena berkas `.cs3` menjalankan kode di dalam aplikasi.

## Fitur utama

**Beranda terpadu & Mix**
Jelajah beberapa katalog CloudStream dari satu layar. **Mix** menggabungkan hasil dari beberapa provider favorit, dan **Cari bersama** mencari satu judul di banyak sumber sekaligus.

**Alur Putar sesuai permintaan**
Membuka detail film/serial hanya memuat metadata. Sumber dicari setelah menekan **Putar** atau memilih episode — lebih cepat, lebih hemat jaringan, dan mengurangi risiko tautan kedaluwarsa.

| Mode | Perilaku |
| --- | --- |
| **Cerdas** (default) | Satu sumber langsung diputar; beberapa sumber ditampilkan untuk dipilih. |
| **Manual** | Selalu meminta pengguna memilih sumber. |
| **Otomatis** | Memilih sumber dengan peringkat tertinggi. |

**Pemutar & sumber**
Perpindahan otomatis **ExoPlayer → MPV** menjaga header, subtitle, posisi, dan status jeda. Pencarian ulang sumber tersedia langsung dari pemutar, dengan prioritas server yang berhasil dan cooldown sementara untuk server yang gagal.

**Pemilih provider di pojok kiri atas**
Ditempatkan di samping jam agar navigasi remote lebih fleksibel — kanan menuju tab, bawah menuju konten, lengkap dengan indikator status dan waktu respons.

**DNS per domain & diagnostik**
Pilih DNS per domain dari hasil tes tanpa mengubah DNS seluruh TV. Menu diagnostik menampilkan format video, codec, dan player aktif. Ekspor log diagnostik menutup otomatis token, cookie, header autentikasi, dan tautan bertanda tangan.

**Cadangan & pembaruan di TV**
- Saluran pembaruan **Stabil** dan **Beta** langsung dari GitHub.
- **Other Version** menawarkan versi lama sesuai kanal, ABI, dan edisi (diverifikasi sebelum disimpan).
- Cadangan per profil di TV, dengan transfer ke HP lewat QR dalam dua menit.
- **Safe Mode** menonaktifkan ekstensi bermasalah dan memulihkan versi sebelumnya bila tersedia.

**Spotlight & beranda sinematik**
Hero sinematik dengan backdrop penuh dan metadata bersih, kartu poster dengan indikator progres dan badge kualitas, serta kartu episode horizontal bergaya thumbnail. Spotlight menempatkan judul, sisa waktu, dan garis progres di bagian bawah video.

## Pilih APK

Sudah memasang versi sebelumnya? Periksa pembaruan langsung di TV untuk memperbarui tanpa menghapus aplikasi.

| Sistem Android TV | Small | Compact |
| --- | --- | --- |
| ARM 64-bit | [Unduh Small](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-arm64-v8a-small.apk) | [Unduh Compact](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-arm64-v8a-compact.apk) |
| ARM 32-bit | [Unduh Small](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-armeabi-v7a-small.apk) | [Unduh Compact](https://github.com/alfinzahalfin/NuvCloudTV/releases/latest/download/NuvCloudTV-armeabi-v7a-compact.apk) |

Pilih **Small** untuk menghemat ruang, atau **Compact** jika Anda menggunakan sinkronisasi subtitle berbasis suara (pustaka pengenalan ucara). Kedua varian memakai sertifikat dan ID aplikasi yang sama.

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

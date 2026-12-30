<div align="center">
  <img src="assets/brand/nuvcloudtv.png" alt="NuvCloudTV" width="320" />
  <h1>NuvCloudTV</h1>
  <p>Jelajahi beberapa katalog CloudStream dari satu beranda Android TV.</p>
  <p><a href="https://github.com/alfinzahalfin/NuvCloudTV/releases/latest"><strong>Unduh APK terbaru</strong></a> · <a href="https://github.com/alfinzahalfin/NuvCloudTV/tree/v2.1.0">Kode sumber 2.1.0</a> · <a href="#pilih-apk">Pilih APK</a></p>
</div>

## Yang baru di 2.1.0

Pilih provider di samping kategori, tepat di bawah judul. **Cari** dan **Pengaturan** tetap berupa teks. Titik berwarna menunjukkan hasil pemeriksaan terakhir. Buka daftar provider untuk melihat waktu respons atau tes pencarian dengan kata “home”.

**Mix progresif** menampilkan hasil yang sudah siap sambil menunggu sumber lain. Untuk serial dan anime, cadangan memerlukan judul, tahun, jenis, musim, nomor episode dan jalur audio yang sesuai. Jika data tidak lengkap, pilih sumber secara manual.

**Mode performa** menawarkan Auto, Ultra Lite, Balanced dan Quality. Snapshot katalog mempercepat tampilan saat membuka kembali beranda. Safe Mode menonaktifkan ekstensi saat pemulihan. Cadangan TV menyimpan mode performa dan menyertakan daftar Keluarga bila katalog disertakan.

## Satu beranda untuk provider favorit

**★ Mix** menggabungkan hasil dari halaman pertama hingga delapan ekstensi favorit. Pada TV dengan RAM terbatas, batasnya tiga ekstensi. Gunakan **★ Cari bersama** untuk mencari judul di beberapa sumber sekaligus.

**Pindah repositori tanpa kehilangan posisi.** Saat fokus ada di baris kelima, tekan **←** atau **→** untuk langsung menuju baris kelima di repositori sebelah. Jika daftarnya lebih pendek, fokus mendarat di baris terakhir.

**Sorotan dari provider pilihan.** Aktifkan **Featured carousels** untuk menampilkan hingga lima judul dari katalog CloudStream di atas Lanjutkan Menonton. Geser dengan remote dan tekan **OK** untuk membuka detail. Pilih gaya navigasi **Tabs** jika ingin menu atas tanpa latar kapsul.

## Spotlight untuk layar TV

Spotlight menempatkan judul, sisa waktu, dan garis progres merah di bagian bawah video. Tekan tombol maju atau mundur di layar untuk melompat sesuai durasi pilihan. Tahan tombol yang sama untuk berpindah bab jika video menyediakannya.

Tahan **OK** saat kontrol tersembunyi untuk berganti tema. Cinema dan Glass menyediakan opasitas **0% dan 10%**. Pilihan tema tersimpan per profil.

Atur tampilan di **Pengaturan → Tampilan → NuvCloudTV → Pemutar dan beranda**.

## Ketika katalog kosong

| Yang ingin diperiksa | Fitur NuvCloudTV |
| --- | --- |
| Provider mana yang merespons? | **Tes provider** memeriksa kategori pertama secara berurutan dan menampilkan waktu respons. |
| Hanya satu domain yang bermasalah? | Pilih **DNS per domain** dari hasil tes tanpa mengubah DNS seluruh TV. Berlaku untuk koneksi yang memakai klien bersama aplikasi. |
| Ekstensi bermasalah setelah diperbarui? | **Pulihkan versi sebelumnya** jika salinan lokal masih tersedia. |

## Cadangan tanpa aplikasi pengelola berkas

Simpan hingga lima cadangan per profil di TV. Untuk memindahkan cadangan ke HP, pindai QR dan selesaikan transfer dalam dua menit. Gunakan Wi-Fi pribadi tepercaya karena transfer memakai HTTP lokal tanpa enkripsi. Akun, PIN, dan berkas ekstensi tidak disertakan.

## Pilih APK

Sudah memakai versi sebelumnya? Periksa pembaruan di TV untuk memasang 2.1.0 tanpa menghapus aplikasi. Pilih Spotlight, Tabs, dan Featured carousels di **Pengaturan → Tampilan → NuvCloudTV → Pemutar dan beranda**.

| Sistem Android TV | Small | Compact |
| --- | --- | --- |
| ARM 64-bit | [Unduh Small](https://github.com/alfinzahalfin/NuvCloudTV/releases/download/v2.1.0/NuvCloudTV-arm64-v8a-small.apk) | [Unduh Compact](https://github.com/alfinzahalfin/NuvCloudTV/releases/download/v2.1.0/NuvCloudTV-arm64-v8a-compact.apk) |
| ARM 32-bit | [Unduh Small](https://github.com/alfinzahalfin/NuvCloudTV/releases/download/v2.1.0/NuvCloudTV-armeabi-v7a-small.apk) | [Unduh Compact](https://github.com/alfinzahalfin/NuvCloudTV/releases/download/v2.1.0/NuvCloudTV-armeabi-v7a-compact.apk) |

Pilih **Small** untuk menghemat ruang atau **Compact** jika Anda menggunakan sinkronisasi subtitle berbasis suara. NuvCloudTV memakai ID `com.nuvcloud.tv` sehingga bisa dipasang berdampingan dengan Nuvio TV.

Aplikasi tidak menyertakan konten. Tambahkan hanya repositori tepercaya karena ekstensi `.cs3` menjalankan kode di dalam aplikasi.

<details>
<summary>Membangun dari kode sumber</summary>

Kode aplikasi NuvCloudTV berada di branch [`feat/lite-appletv-ui`](https://github.com/alfinzahalfin/NuvCloudTV/tree/feat/lite-appletv-ui). Gunakan branch ini untuk mendapatkan fitur di atas.

Untuk build lokal, gunakan JDK 17, Android SDK 36, dan NDK 29.0.14206865. Lihat [contoh konfigurasi](local.example.properties) untuk layanan opsional. Contoh berikut menggunakan Bash dan kunci debug untuk pengujian.

```bash
git clone -b feat/lite-appletv-ui https://github.com/alfinzahalfin/NuvCloudTV.git
cd NuvCloudTV
# Untuk checkout baru tanpa local.properties
python3 scripts/configure_tv_login.py
python3 native/usenet/scripts/fetch_prebuilts.py
python3 native/usenet/scripts/check_prebuilts.py
CI_USE_DEBUG_SIGNING=true ./gradlew -PcompactTv=true :app:assembleFullRelease
```

APK berada di `app/build/outputs/apk/full/release/`. Tambahkan `-PomitSpeechSync=true` untuk paket kecil. Hapus `-PcompactTv=true` untuk membangun seluruh pilihan bahasa, x86, dan APK universal. Untuk distribusi, gunakan kunci rilis sendiri secara konsisten.

</details>

## Asal proyek dan lisensi

NuvCloudTV merupakan fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) dengan perubahan pada antarmuka, penggunaan memori, dan dukungan repositori ekstensi. Terima kasih kepada para kontributor proyek asal. Kode sumber tersedia di bawah [GNU GPL v3](LICENSE).

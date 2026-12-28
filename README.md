<div align="center">
  <img src="assets/brand/nuvcloudtv.png" alt="NuvCloudTV" width="320" />
</div>

# NuvCloudTV

Pemutar media sumber terbuka untuk Android TV dengan menu horizontal, navigasi remote, dan pengaturan memori otomatis untuk TV dengan RAM 1–2 GB. Hubungkan sumber media Anda sendiri untuk menonton film dan serial.

[**Unduh APK Compact**](https://github.com/alfinzahalfin/NuvCloudTV/actions/workflows/nuvcloud-compact.yml) · [**Kode aplikasi NuvCloudTV**](https://github.com/alfinzahalfin/NuvCloudTV/tree/feat/lite-appletv-ui) · [**Panduan CloudStream**](#menambahkan-ekstensi)

## Fitur

| Fitur | Kegunaan |
| --- | --- |
| Menu atas | Akses Beranda, Pencarian, Pustaka, dan Pengaturan. Penemuan dan Kalender bisa ditampilkan sesuai preferensi. |
| Beranda sinematik | Jelajahi poster, latar lebar, rekomendasi, trailer, dan baris Lanjutkan Menonton. Menu menghilang saat Anda turun ke baris berikutnya. Baris populer yang didukung menampilkan peringkat 1–10. |
| Personalisasi | Pilih Midnight, Obsidian, Aurora, Frost, Emerald, atau Dynamic. Warna latar beranda mengikuti gambar pada TV yang mendukungnya. |
| Profil dan pustaka | Beralih profil, kelola koleksi, dan lanjutkan pemutaran dari posisi terakhir. |
| Sumber media | Hubungkan server media, tambahkan add-on, atau gunakan ekstensi CloudStream yang kompatibel pada varian `full`. |
| Pemutaran | Pilih trek audio dan subtitle. Pada TV yang mendukungnya, pemutar internal menampilkan cuplikan adegan yang baru ditonton saat Anda memundurkan video. |
| TV dengan RAM terbatas | Aplikasi menyesuaikan cache gambar, pemrosesan poster, buffer trailer, dan efek blur. |

Di TV kelas 1 GB, aplikasi membatasi pencarian sumber ke tiga penyedia dan unduhan ekstensi ke dua berkas sekaligus. Pada kelas 2 GB, batasnya lima penyedia dan tiga unduhan.

## Memasang APK Compact

1. Masuk ke GitHub dan buka [NuvCloudTV Compact](https://github.com/alfinzahalfin/NuvCloudTV/actions/workflows/nuvcloud-compact.yml). Pilih build terbaru yang berhasil dan masih memiliki artefak.
2. Di **Artifacts**, unduh `NuvCloudTV-ARM-test` dan ekstrak ZIP.
3. Pasang satu APK sesuai arsitektur sistem Android TV Anda.

| Sistem Android TV | APK |
| --- | --- |
| ARM 64-bit | `NuvCloudTV-arm64-v8a-test.apk` |
| ARM 32-bit | `NuvCloudTV-armeabi-v7a-test.apk` |

Mulai revisi antarmuka kedua, Compact memakai ID `com.nuvcloud.tv` agar dapat dipasang bersama Nuvio TV. Data lokal dari ID lama tidak dipindahkan otomatis.

Compact menyediakan bahasa Indonesia dan Inggris. Artefak pengujian tersedia selama tujuh hari. APK memakai kunci pengujian sementara dan hanya dapat memperbarui instalasi dengan tanda tangan yang sama.

## Menggunakan remote

Tekan **Atas** dari baris pertama atau tahan **Kembali** di layar utama untuk menuju menu atas. Gunakan **Kiri** dan **Kanan** untuk berpindah tab, **OK** untuk membuka tab, dan **Bawah** untuk kembali ke konten. Kapsul putih menandai fokus remote. Saat fokus kembali ke konten, kapsul putih menandai halaman aktif.

## Login akun Nuvio

Build Compact mengambil konfigurasi klien publik dari [server resmi Nuvio](https://api.nuvio.tv/.well-known/nuvio). Buka halaman akun di TV, pindai QR dengan ponsel, dan setujui login di situs resmi Nuvio. Bila pemindaian gagal, gunakan alamat dan kode yang ditampilkan di TV. Jangan bagikan QR atau kode login.

## Menambahkan ekstensi

1. Pada varian `full`, gunakan mode **Lanjutan**. Buka **Pengaturan → Konten & Penemuan → Plugin → CloudStream**.
2. Masukkan URL HTTPS manifest `repo.json` dengan `pluginLists`, atau URL daftar `plugins.json` secara langsung.
3. Anda juga dapat memasukkan satu shortcode per repositori. Pertahankan angka nol di awal. Pilih **Tambah repo**. Daftar tersedia tanpa memasang semua ekstensi.
   - Gunakan filter repositori, bahasa, jenis, dan status. Pilih kartu → **Pasang** atau gunakan **Pasang semua** pada baris repositori.
   - Aktifkan plugin. Pilih kartu yang terpasang → **Pilih provider** untuk membuka pencarian. Jumlah provider yang dimuat dapat berbeda dari jumlah ekstensi.
   - **Cek versi** menyegarkan daftar. **Perbarui semua** hanya memperbarui ekstensi terpasang. Pilih **Copot** untuk menghapus satu ekstensi.
4. Di **Beranda**, buka tombol **Provider** di kiri atas. Pilih ekstensi dan provider untuk melihat kategori serta poster. Pilihan Beranda disimpan per profil. Pilih **Beranda standar** untuk kembali. Gunakan **Cari judul** jika provider hanya mendukung pencarian.
5. Buka **Pencarian → CloudStream → Pilih provider**. Cari nama ekstensi atau repositori, lalu pilih ekstensi dan salah satu provider jika ekstensi mendaftarkan lebih dari satu. Pilihan disimpan per profil.
6. Kosongkan kata kunci untuk melihat kategori provider jika tersedia. Ketik judul untuk mencari langsung. Pilih poster, episode, lalu sumber pemutaran. Pilih **Katalog biasa** untuk kembali ke pencarian add-on.

Sebagian plugin hanya menemukan tautan dari ID film dan tidak menawarkan katalog atau pencarian judul. Untuk plugin seperti ini, buka detail film dari katalog biasa lalu pilih sumber pemutaran.

Ekstensi `.cs3` menjalankan kode di dalam aplikasi. Tambahkan hanya repositori tepercaya. Kompatibilitas bergantung pada API yang digunakan penyedia. Varian Play Store tidak memuat ekstensi ini.

## Membangun dari kode sumber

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

APK berada di `app/build/outputs/apk/full/release/`. Hapus `-PcompactTv=true` untuk membangun seluruh pilihan bahasa, x86, dan APK universal. Untuk distribusi, gunakan kunci rilis sendiri secara konsisten.

## Asal proyek dan lisensi

NuvCloudTV merupakan fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) dengan perubahan pada antarmuka, penggunaan memori, dan dukungan repositori ekstensi. Terima kasih kepada para kontributor proyek asal. Kode sumber tersedia di bawah [GNU GPL v3](LICENSE).

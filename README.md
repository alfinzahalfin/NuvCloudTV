<div align="center">
  <img src="assets/brand/nuvcloudtv.png" alt="NuvCloudTV" width="320" />
</div>

# NuvCloudTV

Pemutar media sumber terbuka untuk Android TV dengan menu horizontal, navigasi remote, dan pengaturan memori otomatis untuk TV dengan RAM 1–2 GB. Hubungkan sumber media Anda sendiri untuk menonton film dan serial.

[**Unduh APK Compact**](https://github.com/alfinzahalfin/NuvCloudTV/actions/workflows/nuvcloud-compact.yml) · [**Kode aplikasi NuvCloudTV**](https://github.com/alfinzahalfin/NuvCloudTV/tree/feat/lite-appletv-ui) · [**Panduan CloudStream**](#menambahkan-ekstensi)

## Uji coba 2.0.1

Versi ini sedang diuji melalui GitHub Actions. Pembaruan otomatis di TV mengikuti GitHub Releases.

- **Beranda** memakai navigasi mengambang. Di daftar provider, tekan Kiri atau Kanan untuk berpindah langsung antar-repositori pada nomor baris yang sama. Jika daftar lebih pendek, fokus berhenti di baris terakhir. Tekan Atas dari baris pertama untuk menuju filter. Tekan Bawah dari filter untuk kembali ke daftar. Tahan OK pada provider untuk mengelola favorit dan cache.
- **Pengaturan → Tampilan → NuvCloudTV → Pemutar dan beranda** menyediakan gaya navigasi **Glass** atau **Tabs**. Aktifkan **Featured carousels** untuk menampilkan hingga lima sorotan di atas Lanjutkan menonton. Kiri dan Kanan mengganti kartu, OK membuka detail.
- **Spotlight** menempatkan judul dan sisa waktu dekat garis progres merah. Pilih warna Auto untuk aksen merah bawaan. Tekan tombol mundur atau maju di layar untuk melompat sesuai pengaturan, tahan untuk berpindah bab bila tersedia. Atas dari timeline membuka daftar bab saat tidak ada aksi Lewati Intro atau Episode Berikutnya. Cinema dan Glass juga mendukung opasitas 0% dan 10%.
- **Detail CloudStream** menampilkan latar layar penuh, sinopsis, musim, episode dan informasi tambahan yang tersedia dari provider.
- **Tes provider** memeriksa kategori pertama secara berurutan. Kategori kosong belum tentu berarti semua judul hilang. Untuk koneksi yang memakai klien bersama, coba DNS sistem atau DNS melalui HTTPS di pengaturan NuvCloudTV. Ekstensi yang membuat koneksi sendiri dapat mengabaikan pilihan ini.
- **Pemutar** menyediakan pengaturan durasi kontrol, langkah lompat, warna dan tebal progres serta konfirmasi keluar.
- **Cadangan TV** menyimpan hingga lima salinan lokal per profil tanpa aplikasi pengelola berkas. Aktifkan cadangan mingguan untuk menyimpan opsi saat aplikasi dibuka. Salinan lokal ikut hilang jika data aplikasi dihapus. Ekspor ke Download pada Android 10 ke atas atau pindai QR untuk transfer lewat HP. Gunakan jaringan pribadi tepercaya karena transfer menggunakan HTTP lokal selama maksimal dua menit. Tinjau isi sebelum memulihkan. Cadangan tidak memuat akun, PIN atau berkas ekstensi.
- **Pembaruan** dapat melanjutkan unduhan APK jika ada checksum yang cocok dan server mendukung permintaan sebagian. Saat mengganti versi ekstensi, aplikasi menyimpan satu versi sebelumnya untuk pemulihan lokal.

### Perbaikan katalog

Jika kategori kosong, aplikasi mencoba hingga tiga permintaan untuk memuat judul. Halaman berikutnya hanya diminta jika provider memberi tanda masih ada lanjutan. Gunakan **Coba lagi** pada kategori yang bermasalah atau **Cari judul** untuk mencari langsung. Sebagian provider tidak menyediakan beranda.

Katalog kecil yang berhasil dimuat dapat ditampilkan sementara dengan label **Katalog tersimpan** jika pemuatan ulang gagal. Simpanan ini hanya ada di memori, terpisah per profil dan provider, dan dipakai kembali paling lama sepuluh menit. Respons kosong pada awal katalog tidak lagi dihitung sebagai keberhasilan.

## Versi 2.0

**Pemutar Cinema** memisahkan judul di atas dari kontrol di bawah agar video tetap terlihat. Tahan **OK** saat kontrol tersembunyi atau tekan **Menu** untuk memilih Cinema, Glass, Classic, atau Lite. Tema tersimpan per profil. Gunakan Lite untuk mengurangi efek visual.

| Remote saat video diputar tanpa kontrol | Fungsi |
| --- | --- |
| OK | Putar atau jeda |
| ↑ | Audio dan subtitle dalam panel bawah. Classic langsung membuka subtitle. |
| ↓ | Tampilkan kontrol lengkap |
| ← atau → | Geser 10 detik. Tahan untuk mempercepat. |
| Back | Tutup panel aktif atau kembali |

Bahasa Indonesia diprioritaskan pada TV berbahasa Indonesia jika preferensi belum diatur. Pemutar juga mengenali label seperti *Sub Indo*. Ketersediaan trek mengikuti sumber video.

### Beranda dan pemutaran CloudStream

- **Detail film dan serial** menampilkan poster, tahun, sinopsis jika tersedia, serta progres episode. Pilih episode untuk melihat tautan yang disediakan ekstensi.
- **Lanjut nonton** menyimpan progres lokal per profil. Pilih judul lalu cari di provider aktif. Pencarian memeriksa halaman hasil pertama. Kecocokan lintas provider memakai judul, tipe, tahun, musim, dan episode. Jika tahun atau tipe tidak tersedia, aplikasi mencocokkan URL katalog. Perbedaan durasi antarversi film bisa menggeser posisi.
- **Atur beranda** untuk memindahkan kategori ke atas, menyembunyikannya, atau mengatur rotasi sorotan. Rotasi berhenti saat poster mendapat fokus dan saat penghemat data aktif.
- **Coba sumber lain jika gagal** memakai alternatif HTTP untuk film atau episode yang sama setelah pemulihan pemutar gagal. Setiap tautan dicoba terbatas. Matikan di Atur beranda jika ingin memilih sendiri.
- **Status provider** menampilkan waktu respons terakhir dalam milidetik. ✓ menunjukkan berhasil, ◷ menunjukkan lebih dari empat detik, dan ! menunjukkan gagal. Favorit tetap diprioritaskan. Riwayat keberhasilan dan kecepatan ekstensi memengaruhi urutan berikutnya.
- **Cadangkan katalog profil** menyimpan favorit, pilihan provider, tata letak kategori, pengaturan rotasi dan pemulihan sumber, judul serta progres ke JSON lokal. Simpan berkas secara pribadi. Pilih **Gabungkan dari cadangan** untuk memulihkan ke profil aktif. Nilai dengan kunci yang sama akan diganti. Ekstensi harus dipasang terpisah. Akun, PIN, daftar izin anak, dan tautan pemutaran tidak disalin. TV memerlukan pemilih dokumen Android.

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

## Fitur pengujian terbaru

- **Remote TV**. Lewati kolom URL dan filter dengan tombol arah. Tekan **OK** untuk mengetik. Tombol **Selesai** menyimpan teks dan mengembalikan fokus ke kolom. Pilih **Tambah repo** untuk mengirim shortcode.
- **Beranda provider** menampilkan latar dari judul yang disorot dan pemilih provider mengambang. Gulir ke bawah untuk berganti kategori. Dekati ujung baris untuk memuat lanjutan jika tersedia. Favorit, Keluarga, dan Untuk Anda menyaring judul yang sudah dimuat.
- **Pemutar** menampilkan pilihan audio dan subtitle di bawah video. Panel sumber, episode, dan bab terbuka di samping. Saat memutar dari CloudStream, menu sumber berisi alternatif dari provider untuk episode atau film yang sama selama sesi pemutaran.
- **CloudStream**. Tandai ekstensi terpasang sebagai **★ Favorit**. **★ Mix** mengambil halaman pertama dari maksimal delapan ekstensi favorit aktif (tiga di TV dengan RAM terbatas). **★ Cari bersama** mengirim judul hanya ke ekstensi tersebut. Pilih sumber alternatif dari hasil yang dikelompokkan. Simbol ✓ dan ! menunjukkan apakah permintaan terakhir selesai atau gagal. Sumber pemutaran bisa memiliki status berbeda.
- **Pembaruan**. Tombol **Auto** membutuhkan persetujuan untuk setiap repositori. Saat pemeriksaan berkala di awal aplikasi, hanya ekstensi yang sudah terpasang dan aktif dengan versi lebih baru yang diperbarui. Aktifkan hanya untuk sumber tepercaya.
- **Beranda provider**. Pilih poster untuk menandai favorit atau koleksi Keluarga. Filter berlaku pada kategori yang sudah dimuat. Keluarga adalah daftar pilihan manual. Pada profil yang sudah memiliki PIN, pilih **Mulai sesi anak** untuk membatasi pemilih pada judul Keluarga di halaman tersebut. Verifikasi PIN untuk keluar membutuhkan koneksi. Sesi ini tidak mengunci Android atau aplikasi lain. Untuk Anda mencocokkan jenis konten yang terakhir dipilih untuk diputar dari Beranda provider.
- **Pemutar internal**. Tekan **Menu** atau tombol biru untuk memilih jeda otomatis 15, 30, atau 60 menit, membaca durasi tonton bulanan lokal per profil, atau memuat subtitle SRT kedua di bagian atas. Gunakan berkas UTF-8 hingga satu juta karakter.
- **Tampilan → NuvCloudTV**. Atur mundur otomatis saat melanjutkan, nonaktifkan trailer otomatis di Beranda Modern dan prioritaskan hingga 720p pada video adaptif ExoPlayer, atau batasi cache gambar. Cadangkan dan pulihkan ketiga opsi ini lewat JSON. Akun, PIN, ekstensi, dan riwayat tidak disalin.
- **Remote HP**. Pilih Remote HP di panel yang sama. Gunakan jaringan privat tepercaya karena koneksi HTTP lokal tidak terenkripsi. Pindai QR sendiri lalu tutup dialog dengan OK di TV. Remote hanya mengendalikan jendela utama aplikasi, berakhir setelah 15 menit atau saat aplikasi masuk latar belakang, dan bisa dihentikan di pengaturan.

## Memasang APK Compact

1. Masuk ke GitHub dan buka [NuvCloudTV Compact](https://github.com/alfinzahalfin/NuvCloudTV/actions/workflows/nuvcloud-compact.yml). Pilih build terbaru yang berhasil dan masih memiliki artefak.
2. Di **Artifacts**, pilih `NuvCloudTV-ARM-compact` untuk fitur lengkap atau `NuvCloudTV-ARM-small` untuk ukuran lebih kecil, lalu ekstrak ZIP. Paket kecil menghilangkan pengenal suara untuk sinkronisasi subtitle berbasis audio. Pengaturan waktu manual dan SRT kedua tetap tersedia.
3. Pasang satu APK sesuai arsitektur sistem Android TV Anda.

| Sistem Android TV | APK |
| --- | --- |
| ARM 64-bit | `NuvCloudTV-arm64-v8a-compact.apk` atau `NuvCloudTV-arm64-v8a-small.apk` |
| ARM 32-bit | `NuvCloudTV-armeabi-v7a-compact.apk` atau `NuvCloudTV-armeabi-v7a-small.apk` |

Mulai revisi antarmuka kedua, Compact memakai ID `com.nuvcloud.tv` agar dapat dipasang bersama Nuvio TV. Data lokal dari ID lama tidak dipindahkan otomatis.

Compact menyediakan bahasa Indonesia dan Inggris. Artefak bertanda tangan permanen tersedia selama 30 hari. Jika Android menolak pemasangan karena tanda tangan APK uji lama berbeda, cadangkan data terlebih dahulu. Menghapus instalasi lama akan menghapus data lokal.

## Pembaruan langsung di TV

Buka **Pengaturan → Tentang** untuk memeriksa pembaruan. Jika tersedia di perangkat Anda, aktifkan **Pasang pembaruan secara otomatis** dan izinkan pemasangan dari NuvCloudTV saat diminta. Android dapat meminta konfirmasi lewat remote. Aplikasi memilih varian dan arsitektur yang sesuai, memeriksa checksum jika tersedia, lalu memeriksa nama paket, versi, dan tanda tangan.

Untuk pengelola, build Actions menghasilkan APK tanpa menerbitkan rilis. Agar TV menerima pembaruan, naikkan versi dan `versionCode`, gunakan kunci yang sama, gunakan tag tiga angka seperti `v2.0.0` untuk versi 2.0, lalu lampirkan keempat APK dengan nama di atas ke GitHub Release yang sesuai dengan kanal pengguna.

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

APK berada di `app/build/outputs/apk/full/release/`. Tambahkan `-PomitSpeechSync=true` untuk paket kecil. Hapus `-PcompactTv=true` untuk membangun seluruh pilihan bahasa, x86, dan APK universal. Untuk distribusi, gunakan kunci rilis sendiri secara konsisten.

## Asal proyek dan lisensi

NuvCloudTV merupakan fork independen dari [Nuvio TV](https://github.com/NuvioMedia/NuvioTV) dengan perubahan pada antarmuka, penggunaan memori, dan dukungan repositori ekstensi. Terima kasih kepada para kontributor proyek asal. Kode sumber tersedia di bawah [GNU GPL v3](LICENSE).

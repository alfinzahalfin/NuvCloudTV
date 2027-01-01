# Spesifikasi wajib NuvCloudTV

Dokumen ini menjadi acuan perubahan aplikasi dan rilis. Periksa persyaratan yang terkait dengan perubahan, lalu catat hasil uji beserta batasannya. Bedakan hasil pemeriksaan kode, pengujian emulator, dan pemutaran di TV fisik.

## Android TV dan tampilan

- Pertahankan dukungan Android 7.0 (API 24) dan perangkat ARM 32-bit serta 64-bit. Jaga agar aplikasi tetap dapat dipakai dengan remote tanpa layar sentuh atau mouse.
- Tempatkan pemilih provider di pojok kiri atas beranda, tepat di samping jam. Pastikan arah kanan menuju tab navigasi dan arah bawah menuju konten. Tampilkan nama aktif, indikator status dan daftar pilihan. Nama panjang tidak boleh menggeser kontrol lain.
- **Cari** dan **Pengaturan** wajib berupa teks tanpa ikon, termasuk padanan dalam bahasa lain.
- Pastikan fokus D-pad terlihat, tombol OK membuka pilihan yang disorot, dan Kembali mengembalikan fokus ke posisi semula. Periksa daftar kosong, pemuatan bertahap, teks panjang, serta tema yang didukung.
- Batasi pemakaian memori, cache dan pekerjaan paralel pada TV dengan RAM kecil. Batalkan pekerjaan yang sudah tidak relevan saat layar, profil atau provider berubah. Hindari operasi jaringan di thread UI.

## DNS dan pemisahan data

- Uji ganti DNS dan tombol Tes berulang kali. Tangani jaringan putus, timeout, respons HTTP gagal dan hasil DNS kosong tanpa menutup aplikasi. Bedakan hasil tes dari resolver yang sedang aktif.
- Pisahkan konfigurasi, riwayat dan progres tiap profil. Jangan bocorkan tautan bertanda tangan, token, cookie, header autentikasi atau kredensial penandatanganan melalui log, laporan diagnostik, commit maupun catatan rilis.

## Ekstensi, add-on dan plugin

- Pertahankan kompatibilitas CloudX (0751) dan PhiseRepo (864). Saat mengubah pemuat ekstensi, periksa juga add-on dan plugin lokal. Kegagalan satu sumber tidak boleh membatalkan hasil sumber lain atau menonaktifkan mode aman.
- Periksa kompatibilitas paket baru tanpa menjalankan kode ekstensi dalam tahap pemindaian. Laporkan API yang berpotensi hilang. Bedakan kegagalan DNS, timeout, API tidak kompatibel, tautan tidak didukung dan hasil kosong.
- Uji fungsi JSON CloudStream yang dipakai Moviebox/Netnaija dan PhiseRepo pada emulator. Periksa kembali setelah optimasi R8. Gunakan perintah berikut untuk tiap APK dan sertakan sampel ekstensi yang tersedia pada pemeriksaan kedua.

  ```text
  python scripts/check_cloud_compat.py APK --require-host-api
  python scripts/check_cloud_compat.py APK EKSTENSI_1.cs3 EKSTENSI_2.cs3
  ```

  Ganti argumen contoh dengan jalur berkas. Catat jumlah paket yang diperiksa dan nama paket dengan referensi yang belum terpenuhi. Pemeriksaan statis tidak menjamin pemutaran.

## Sumber dan pemutar

- Saat detail CloudStream atau Mix dibuka, muat metadata dahulu. Cari sumber hanya setelah Putar, Lanjutkan atau pilihan episode. Mode Cerdas menunggu pencarian selesai dan hanya memutar otomatis jika ada satu sumber. Mode Manual selalu meminta pilihan. Mode Otomatis memilih sumber dengan peringkat tertinggi.

- Tampilkan tautan secara bertahap, hilangkan duplikat, tampilkan jumlah dan sediakan pencarian ulang serta pilihan manual. Gunakan metadata sumber untuk label kualitas. Prioritaskan server yang berhasil dan batasi sementara percobaan ulang server gagal.
- Untuk cadangan otomatis, cocokkan identitas konten. Pada serial dan anime, periksa juga musim, episode dan jalur audio. Jika identitas meragukan, serahkan pilihan kepada pengguna.
- Pertahankan header yang dibutuhkan sumber, subtitle, posisi dan status jeda saat berpindah. Hormati pengaturan perpindahan otomatis. Hindari pengulangan sumber gagal dan batasi pembaruan tautan sementara.
- Saat terjadi `ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED`, periksa respons aktual dan jenis media. Bedakan HTML dari HLS, DASH, MP4, MKV, WebM dan MPEG-TS. Jangan memaksa HTML diputar sebagai video.
- Untuk regresi Netnaija, periksa **Harusnya Horror** dan **Roh Halu** dari detail hingga video mulai berjalan jika perangkat dan sumber tersedia. Catat secara eksplisit jika pengujian langsung belum dilakukan.

## Verifikasi dan rilis GitHub

1. Periksa perubahan dengan `git diff --check`. Jalankan pengujian yang relevan di alur **NuvCloudTV Compact** dan **Remote focus** untuk perubahan aplikasi. Periksa DNS, fokus remote, API ekstensi, isolasi plugin dan add-on, pemutar serta pemilihan APK.
2. Pastikan lint tidak menemukan error pada perubahan. Laporkan sisa temuan proyek secara terpisah. Perbaiki penyebab kegagalan tanpa menonaktifkan pengujian.
3. Gunakan ID `com.nuvcloud.tv`, sertifikat yang sama, versionCode yang meningkat dan nama `NuvCloudTV-universal-compact.apk` untuk Stabil dan Beta agar pembaruan mempertahankan profil. Stabil hanya boleh menerima rilis final, termasuk di Other Version dan instalasi otomatis. Batalkan tawaran lama saat berganti kanal. Beta boleh menerima prarilis maupun versi final yang lebih baru. Abaikan APK beta.1 dengan ID terpisah.
   Other Version hanya menawarkan versi lebih lama yang sesuai kanal, ABI dan edisi. Verifikasi APK sebelum ekspor. Jelaskan risiko kehilangan data dan perlunya cadangan di luar aplikasi. Jangan hapus aplikasi atau data secara otomatis.
4. Untuk rilis TV, terbitkan satu APK universal bertanda tangan dengan dukungan `arm64-v8a` dan `armeabi-v7a` serta pustaka pengenalan ucapan untuk kedua arsitektur. Pertahankan pemilihan edisi Small dan Compact untuk aset rilis lama.
5. Cocokkan identitas aplikasi, sertifikat dan SHA-256 tiap aset setelah unggah. Sertakan `SHA256SUMS.txt`, hasil pengujian dan keterbatasan yang diketahui. Pastikan sumber pada tag sesuai dengan build.
6. Terbitkan beta sebagai GitHub prerelease. Pastikan rilis stabil tetap menjadi Latest. Gunakan pengujian otomatis Full dan emulator untuk rilis GitHub. Verifikasi TV fisik bersifat opsional.

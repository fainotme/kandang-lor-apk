# Kandang Lor, aplikasi Android (rev2)

Pembungkus WebView untuk web pemantau kandang (`https://kdg-lor.eh-repot.my.id`). Logo KL dari APK lama.
Paket `id.kandanglor.monitor`, Android 7.0 ke atas. Tidak menggantikan APK PWABuilder lama (paket berbeda); keduanya bisa terpasang bersamaan.

## Isi
- Membuka web kandang (`/`, tampil 4 tab). Tanda masuk disimpan aplikasi 90 hari, terpisah dari Chrome.
- Belum masuk atau server tak terjangkau: halaman awal. Tempel tautan dari perintah `/web` di bot Telegram, cukup sekali.
- Mengetuk tautan `/web` di Telegram juga bisa dibuka di aplikasi ini (pilih "Kandang Lor").
- Dialog alert/konfirmasi halaman tampil sebagai dialog Android. Unduhan (Excel) masuk folder Download. Pilih berkas didukung.
- Tautan ke situs lain dibuka di aplikasi lain. Tombol Kembali menelusuri riwayat halaman.
- Perbaikan tampilan di server langsung terlihat tanpa membangun APK ulang.

## Membangun APK (GitHub Actions)
1. Buat repo privat baru, mis. `kandang-lor-apk`, unggah seluruh isi folder ini (termasuk `.github`).
2. Tab **Actions** > **Bangun APK Kandang Lor** > **Run workflow** (otomatis juga tiap `android/` berubah di cabang `main`).
3. Sekitar 5 menit kemudian unduh `kandang-lor.apk` dari cabang **apk** atau dari artefak `kandang-lor-apk`.
4. Pasang di HP (izinkan "instal dari sumber tidak dikenal"). Play Protect mungkin memperingatkan; pilih tetap pasang.

**Tanda tangan**: tanpa rahasia repo, tiap build memakai kunci sementara, sehingga versi berikutnya tidak bisa menimpa (copot dulu, lalu masuk ulang). Agar bisa menimpa: buat keystore sekali di komputer sendiri (alias `kandang`), isi rahasia repo `KEYSTORE_BASE64` dan `KEYSTORE_PASSWORD`. Simpan keystore dan sandinya di tempat aman, jangan diunggah ke repo atau chat.

## Status jujur
Kode Java lolos `javac` terhadap android.jar API 33 (memeriksa tipe, bukan perilaku). Halaman awal dilihat di Chrome ukuran HP. Belum dikompilasi dengan Gradle dan belum dijalankan di HP.

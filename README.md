# RD Finance Mobile — M0 & M1 (Local-First Core)

**Make sense of money.** | *Your money. Your data. Your control.*  
Pengembang: **Rahmat Darmawan, M.Ak., CMM.** | Ekosistem RD Nexus | https://finance.rahmatdarmawan.com

Build saat ini mencakup **Milestone M0 (Foundation)** dan **Milestone M1 (Core / P0)** sesuai `RD_Finance_Master_Blueprint_V1_fca885b7.md`. Seluruh fitur M2–M6 sengaja disembunyikan atau ditandai **Belum Tersedia** dan tidak memalsukan aksi.

---

## Ringkasan Fitur Terimplementasi (M0 & M1)

- **Database kosong nyata sejak awal** (`workspaces`, `accounts`, `transactions`, `postings` kosong tanpa data palsu). **Pratinjau Demo Terisolasi** berjalan murni di memori dan tidak pernah menyentuh database terenkripsi.
- **5 Jenis Workspace terisolasi**: Pribadi, Keluarga, Organisasi, Bisnis, Proyek (rekening, kategori, anggaran, dan buku besar sepenuhnya terpisah; transfer lintas workspace diblokir).
- **Rekening IDR & Kategori**: Tunai, Bank, E-Wallet, Aset Investasi. Saldo awal dicatat sebagai Ekuitas Saldo Awal (*bukan pendapatan*). Rekening yang memiliki histori transaksi diblokir dari penghapusan (hanya dapat diarsipkan).
- **Jurnal Seimbang (Double-Entry) & Atomik**: Seluruh nominal berupa integer Rupiah (`Long`) tanpa `Float`/`Double`. Pemasukan, Pengeluaran, Transfer Internal (beserta biaya transfer opsional terpisah), Refund, Edit (jurnal pembalik + revisi baru), dan Batalkan Transaksi (jurnal pembalik) ditulis secara atomik dalam transaksi Room.
- **Laporan Mode Kas & Anggaran Bulanan**: Grafik batang arus kas & donat kategori berbasis Compose `Canvas`, perbandingan anggaran vs aktual, serta indikator verifikasi `Total Debit = Total Kredit`.
- **Ekspor XLSX Asli via SAF**: File `.xlsx` OOXML 4 sheet (`Ringkasan`, `Transaksi`, `Rekening`, `Anggaran`) dengan format tanggal & angka bertipe, rumus Excel (`SUM`, `SUMIF`, pengurangan), dan sanitasi formula injection (`=`, `+`, `-`, `@`, `\t`, `\r`).
- **Backup & Restore Lokal Terenkripsi (`.rdfbackup`)**: Format portabel lintas perangkat dengan `PBKDF2WithHmacSHA256` (210.000 iterasi) + `AES/GCM/NoPadding` + AAD header + checksum `SHA-256` + pratinjau terverifikasi + snapshot pengaman lokal (terenkripsi Android Keystore) + restore atomik rollback-safe.
- **Enkripsi Database & App Lock**: SQLCipher AES-256 (`net.zetetic:sqlcipher-android:4.9.0`) dengan kunci acak 256-bit terbungkus `AndroidKeyStore`, `allowBackup="false"`, aturan eksklusi backup lengkap, dan App Lock (`BiometricPrompt` + fallback PIN 6 digit PBKDF2-SHA256 + backoff percobaan gagal). Aplikasi menerapkan *fail-closed* dan menolak turun ke database teks biasa jika enkripsi gagal.
- **Tentang Kami**: Memuat nama pengembang **Rahmat Darmawan, M.Ak., CMM.**, foto asli `res/drawable/developer_portrait.png`, narasi resmi blueprint, metadata versi build aktual, situs resmi, dan daftar lisensi pihak ketiga.
- **Antarmuka Cloud Masa Depan (Interface Only)**: `DriveBackupGateway` (M2) tetap sebagai interface + stub nonaktif.
- **Asisten Keuangan & Scan Struk Opsional (Firebase AI Logic & App Check)**: Tampilan editorial tenang untuk tanya jawab arus kas streaming, pencatatan dari kalimat bebas, serta pemindai struk nyata (**CameraX + Android Photo Picker**) yang mengonversi foto nota menjadi draf transaksi siap tinjau (`gemini-4-hydrogen` + failover otomatis `gemini-3.5-flash-lite`), tanpa API key di APK. Tidak pernah menulis otomatis ke buku besar.
- **Animasi Koin Masuk Dompet & Efek Suara**: Ilustrasi geometris dompet tanpa mata dengan koin-koin emas berjalan perlahan masuk ke dompet disertai efek suara *chime* lembut (dengan tombol bisu dan dukungan *Kurangi Animasi*).

---

## Versi Toolchain & Gradle

- Gradle Plugin (AGP): `9.1.1`
- Kotlin: `2.4.21` (Compose plugin & KSP `2.3.14`)
- `compileSdk` / `targetSdk`: `37` | `minSdk`: `24`
- Compose BOM: `2026.06.01`
- Room: `2.7.0` | SQLite: `2.5.0` | SQLCipher Android: `4.9.0`
- DataStore Preferences: `1.1.7` | Biometric: `1.1.0`
- Robolectric: `4.16.1` (dipin `@Config(sdk = [36])` pada test JVM)
- `applicationId`: `com.aistudio.rdfinance.krmdvp` | `namespace`: `com.example`
- `versionName`: `1.0.0` (`versionCode = 1`)

---

## Izin Android (`AndroidManifest.xml`)

- `android.permission.USE_BIOMETRIC` (normal permission, untuk App Lock biometrik)
- `android.permission.INTERNET` (normal permission, khusus untuk fitur opsional Asisten & pemindai struk via Firebase AI Logic setelah persetujuan pengguna; buku besar tetap 100% lokal SQLCipher)
- `android.permission.CAMERA` (runtime permission, hanya diminta saat membuka pemindai struk kamera; `android.hardware.camera` bersifat `required="false"`)
- Pemilihan foto dari galeri memakai **Android Photo Picker** tanpa izin penyimpanan luas (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` tidak digunakan).

---

## Skema Room (Versi 1) & Rencana Migrasi

Tabel utama: `workspaces`, `ledger_accounts`, `accounts`, `categories`, `journals`, `postings`, `transactions`, `budgets`, `budget_lines`, `audit_events`, `backup_manifests`.

Rencana migrasi:
1. Tidak pernah menggunakan `fallbackToDestructiveMigration()` pada data pengguna.
2. Setiap perubahan skema berikutnya (M2 Goals, M4 Projects/Wedding/RAB, dll.) wajib menambah objek `Migration(from, to)` eksplisit di `RdFinanceDatabase.ALL_MIGRATIONS` serta pengujian migrasi sebelum rilis.
3. `SCHEMA_VERSION` pada `manifest.json` file `.rdfbackup` divalidasi saat pemulihan agar versi backup yang lebih baru ditolak dengan aman.

---

## Perintah Build & Pengujian

```bash
# Kompilasi debug APK
./gradlew :app:assembleDebug

# Unit test JVM & Robolectric integration test
./gradlew :app:testDebugUnitTest
```

---

## Catatan Deviasi dari Blueprint

1. **`applicationId` / `namespace`**: Blueprint mengusulkan `com.rahmatdarmawan.rdfinance` untuk dikonfirmasi sebelum signing publik. Di lingkungan AI Studio ini, `namespace` dipertahankan `com.example` dan `applicationId` disetel unik menjadi `com.aistudio.rdfinance.krmdvp`.
2. **`minSdk`**: Blueprint mengusulkan `26`; template ini mempertahankan `minSdk = 24` dengan utilitas tanggal `Calendar`/`SimpleDateFormat` agar kompatibel penuh tanpa overhead desugaring.
3. **Izin `INTERNET` untuk RD AI Opsional**: Ditambahkan secara terbatas untuk menjalankan fitur opsional RD AI melalui Firebase AI Logic + App Check tanpa menyimpan `GEMINI_API_KEY` di APK. Database keuangan tetap 100% lokal terenkripsi (SQLCipher).
4. **Pengujian perangkat fisik / emulator**: Lingkungan build cloud ini tidak menyediakan emulator Android/ADB. Seluruh tes otomatis dijalankan via JVM + Robolectric (`sdk = 36`). Verifikasi SQLCipher native `.so`, `BiometricPrompt`, dan pembukaan `.xlsx` di Excel/Google Sheets pada perangkat nyata perlu dijalankan di Android Studio / HP fisik (lihat checklist di bawah).

---

## Checklist Langkah Berikutnya (Sebelum M2 & Pengujian Perangkat Nyata)

- [ ] Buka proyek di Android Studio & uji di perangkat Android nyata (min Android 8–15+)
- [ ] Verifikasi inisialisasi native SQLCipher AES-256 & Android Keystore (buat data → force-stop → buka ulang)
- [ ] Verifikasi `BiometricPrompt` & PIN 6 digit saat app di-background melewati timeout
- [ ] Ekspor `.xlsx` ke perangkat, buka di Microsoft Excel / LibreOffice / Google Sheets, cocokkan nilai & rumus
- [ ] Ekspor `.rdfbackup`, reinstall aplikasi di perangkat kedua/bersih, pulihkan dengan frasa sandi, pastikan saldo sama
- [ ] Konfirmasi package ID rilis publik (`com.rahmatdarmawan.rdfinance`), email kontak resmi, dan tautan kebijakan privasi
- [ ] Uji TalkBack, ukuran font besar, rotasi layar, dan kontras WCAG AA pada perangkat fisik
- [ ] Mulai Milestone M2: RD Goals, kalkulator Financial Lab, CSV/PDF, impor preview/rollback, dan Google Drive opsional

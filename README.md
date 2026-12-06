# EO Manager

Aplikasi Android manajemen operasional internal **Event Organizer (Single Organization)** yang dibangun dengan **Kotlin**, **Jetpack Compose**, **Material Design 3**, **MVVM**, **Firebase (Google Sign-In & Cloud Firestore)**, serta penyimpanan lokal **Room** untuk dukungan operasional offline.

---

## Fitur Utama

### 1. Event Planning & Management
- **Dashboard Operasional**: Ringkasan proyek aktif, progres tugas, ringkasan arus kas, kartu akses cepat **Live Rundown**, pusat notifikasi aktivitas tim, serta indikator status sinkronisasi (*Tersinkron / Menyinkronkan / Offline*).
- **Manajemen Acara & Klien**: Pencarian & filter status acara (`Planning`, `Persiapan`, `Berlangsung`, `Selesai`, `Arsip`), profil klien internal, kebutuhan & dokumentasi acara, serta aturan arsip otomatis untuk acara yang sudah memiliki transaksi (**BR-11**).
- **Inisialisasi Cepat**: Pengguna pertama yang masuk dengan akun Google otomatis menjadi **Owner** organisasi, dilengkapi tombol opsional **Muat Data Contoh** untuk langsung mencoba alur kerja.

### 2. Team & Event Operations
- **Live Rundown Control (Mode Gelap Ruang Kontrol)**:
  - Dua mode operasional: **Mode Persiapan** dan **Live Mode** (otomatis beralih ke tema *Dark Control Room* berkontras tinggi).
  - Kontrol cepat status kegiatan (`Upcoming`, `In Progress`, `Completed`, `Delayed`, `Skipped`).
  - Pelacakan revisi & riwayat perubahan (*append-only* audit trail) serta status antrean sinkronisasi lokal yang transparan saat koneksi terputus.
- **Manajemen Tim & Hak Akses (RBAC)**: 4 peran operasional internal — **Owner**, **Event Manager**, **Staff/Crew**, dan **Finance**.
- **Manajemen Tugas & Checklist**: Pembagian tugas per acara, prioritas, tenggat waktu, checklist progres, serta pembatasan pembaruan khusus penerima tugas (**BR-03**).
- **Technical Meeting**: Pencatatan jadwal, peserta, keputusan rapat, dan *action items*.

### 3. Financial & Resource Management
- **Anggaran & Transaksi**: Pencatatan pemasukan dan pengeluaran per acara, lampiran foto bukti transaksi melalui **Android Photo Picker** (tanpa izin penyimpanan luas), serta aturan audit wajib (**BR-10**) untuk revisi pengeluaran berstatus *Disetujui/Lunas*.
- **Laporan & Grafik**: Grafik perbandingan Anggaran vs Pemasukan vs Pengeluaran per acara serta ringkasan operasional tim.
- **Vendor Internal & Inventaris**: Pengelolaan direktori vendor internal (tanpa akun login vendor), kontrak vendor per acara, dan inventaris peralatan beserta kondisi & ketersediaannya.

---

## Matriks Hak Akses

| Modul | Owner | Event Manager | Staff / Crew | Finance |
| --- | :---: | :---: | :---: | :---: |
| Dashboard | Penuh | Penuh | Penuh | Penuh |
| Manajemen Acara | Penuh | Penuh | Terbatas | Terbatas |
| Manajemen Tim | Penuh | Terbatas | — | — |
| Manajemen Tugas | Penuh | Penuh | Terbatas | — |
| Live Rundown | Penuh | Penuh | Terbatas | — |
| Technical Meeting | Penuh | Penuh | Terbatas | — |
| Vendor & Inventaris | Penuh | Penuh | Terbatas | Terbatas |
| Keuangan & Laporan | Penuh | Terbatas | — | Penuh |

---

## Unduh & Install APK (Publik)

File APK tersedia secara publik melalui **GitHub Releases** (tanpa perlu login akun GitHub) dan otomatis diperbarui setiap kali ada push ke branch `main`:

- **Unduh Langsung APK Terbaru:** [`EO-Manager-debug.apk`](https://github.com/mumtazalmuttaqi/event_org/releases/latest/download/EO-Manager-debug.apk)
- **Halaman Semua Rilis:** [GitHub Releases](https://github.com/mumtazalmuttaqi/event_org/releases)

### Cara Install di Android
1. Unduh file **`EO-Manager-debug.apk`** melalui tautan di atas langsung dari browser HP Android Anda.
2. Buka file APK yang sudah terunduh.
3. Jika muncul peringatan keamanan, aktifkan izin **Install unknown apps** untuk browser/pengelola file Anda, lalu tekan **Install**.

> **Catatan:** Pastikan repositori GitHub ini bersifat **Public** agar tautan GitHub Releases dapat diunduh bebas oleh siapa saja. Workflow `.github/workflows/android-apk.yml` akan otomatis membangun dan mempublikasikan rilis begitu Anda melakukan push.

---

## Build & Install Lokal (Developer)

### Prasyarat
- Android Studio terbaru dengan **JDK 21** dan **Android SDK 36**
- Perangkat Android (Android 7.0 / API 24 ke atas) atau Android Emulator dengan Google Play Services (untuk Google Sign-In)

### Langkah Build
1. Clone repositori:
   ```bash
   git clone https://github.com/mumtazalmuttaqi/event_org.git
   cd event_org
   ```
2. Pastikan `debug.keystore` tersedia di root proyek (untuk menjaga kecocokan SHA-1 Google Sign-In, dekode dari `debug.keystore.base64`):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
3. Build Debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
   File APK akan tersedia di `app/build/outputs/apk/debug/app-debug.apk`.
4. Install langsung ke perangkat Android yang terhubung via USB Debugging:
   ```bash
   ./gradlew installDebug
   ```

---

## Arsitektur & Teknologi

- **Bahasa & UI**: Kotlin, Jetpack Compose, Material Design 3 (Clean Light + Dark Live Rundown)
- **Arsitektur**: MVVM, StateFlow, Adaptive Layout (`NavigationBar` & `NavigationRail`)
- **Backend**: Firebase Authentication (Jetpack Credential Manager Google Sign-In), Cloud Firestore + Zero-Trust `firestore.rules`
- **Penyimpanan Lokal**: Room Database (cache offline & antrean sinkronisasi)
- **Pengujian Aturan Keamanan**: `firestore.test.js` (7 skenario pengujian RBAC & business rules)

<p align="center">
  <img src="assets/banner.jpg" alt="Intercom Banner" width="100%" />
</p>

# RouteUp — Intercom Bluetooth Offline untuk Turing

**RouteUp** adalah aplikasi *intercom* Android (Kotlin & Jetpack Compose) yang dirancang khusus untuk kebutuhan **turing** dan perjalanan berkelompok. Aplikasi ini memungkinkan komunikasi suara *full-duplex* dua arah secara **offline** menggunakan **Bluetooth Classic (RFCOMM)**—tetap terhubung dengan rekan turing meski melintasi jalur tanpa sinyal seluler atau internet, cukup dengan **TWS** atau *headset* Bluetooth di dalam helm.

---

## Fitur Utama

- **Panggilan Suara Full-Duplex Tanpa Sinyal**
  Ngobrol dua arah secara bersamaan (*real-time*) dengan rekan turing langsung melalui koneksi Bluetooth Classic RFCOMM, tanpa bergantung pada jaringan seluler atau kuota internet.
- **Kompresi Audio Opus & Jitter Buffer**
  Menggunakan codec **Opus** (16 kHz, frame 20 ms) melalui library *Concentus* dengan dukungan *Jitter Buffer* adaptif dan *Packet Loss Concealment* (PLC) untuk menjaga suara tetap jernih di tengah derau angin dan fluktuasi sinyal saat berkendara.
- **Dukungan TWS / Headset Helm & Audio Routing Otomatis**
  Mengelola perutean audio secara otomatis ke perangkat TWS/Bluetooth (`SCO` untuk Android < 12 dan `setCommunicationDevice` untuk Android 12+), serta opsi fallback ke speaker perangkat.
- **Berbagi & Kontrol Musik di Perjalanan**
  Dilengkapi modul kontrol musik (`MusicController`, `MusicCodec`, `MusicDecoder`) untuk menemani perjalanan turing sambil tetap terhubung di saluran intercom.
- **Pengaturan Suara**
  Layar pengaturan audio (`SoundScreen`) untuk menyesuaikan preferensi suara dan perangkat output.
- **Diagnostik Real-Time**
  Memantau status koneksi, estimasi latensi (*RTT/2 + jitter buffer*), persentase paket hilang (*packet loss*), dan log aktivitas koneksi secara langsung.
- **Foreground Service Stabil**
  Berjalan di latar belakang menggunakan `CallService` (tipe `microphone` & `connectedDevice`) lengkap dengan notifikasi aktif dan tombol **Putus** cepat.

---

## Struktur Kode Sumber

```text
app/src/main/java/com/example/intercom/
├── transport/          # Lapisan transportasi data Bluetooth
│   ├── Transport.kt
│   ├── BluetoothRfcommTransport.kt  # Koneksi server/client & auto-reconnect
│   ├── Framing.kt                   # Framing paket 2-byte length-prefix
│   └── Packet.kt                    # Tipe paket (AUDIO, PING, PONG, dll.)
├── audio/              # Pemrosesan & perutean audio
│   ├── AudioEngine.kt               # Pipeline mic -> Opus -> kirim & terima -> decode -> speaker
│   ├── OpusCodec.kt                 # Wrapper Concentus Opus encoder/decoder
│   ├── JitterBuffer.kt              # Penyangga paket audio untuk meredam jitter
│   ├── AudioRouter.kt               # Routing audio ke TWS/Bluetooth/Speaker
│   ├── MusicCodec.kt
│   └── MusicDecoder.kt
├── call/               # Manajemen status panggilan & statistik
│   └── CallController.kt
├── music/              # Kontrol pemutaran & berbagi musik
│   └── MusicController.kt
├── service/            # Foreground service untuk panggilan aktif
│   └── CallService.kt
├── data/               # Penyimpanan preferensi perangkat pasangan
│   └── PairStore.kt
├── ui/                 # Antarmuka pengguna (Jetpack Compose Dark Theme)
│   ├── AppNav.kt
│   ├── MainViewModel.kt
│   ├── PairingScreen.kt
│   ├── CallScreen.kt
│   ├── MusicScreen.kt
│   ├── SoundScreen.kt
│   ├── DiagnosticsScreen.kt
│   ├── Components.kt
│   └── theme/Theme.kt
├── IntercomApp.kt
├── MainActivity.kt
└── Permissions.kt
```

---

## Persyaratan Sistem

- **Android Studio**: Koala atau versi lebih baru
- **Minimum SDK**: Android 10 (API Level 29)
- **Perangkat Uji**: 2 unit HP Android fisik (fitur Bluetooth Classic tidak dapat dijalankan pada emulator)
- **Aksesori**: Disarankan menggunakan TWS atau *headset* Bluetooth pada masing-masing perangkat

---

## Cara Menggunakan

### 1. Build & Instalasi
1. Clone repositori ini:
   ```bash
   git clone https://github.com/WibawaNindy/RouteUp.git
   ```
2. Buka folder proyek di **Android Studio**.
3. Biarkan Gradle melakukan *sync* dan mengunduh dependensi yang diperlukan.
4. Hubungkan dua perangkat Android fisik melalui kabel USB (dengan *USB Debugging* aktif), lalu jalankan (*Run*) aplikasi ke kedua perangkat.

### 2. Persiapan Perangkat
1. Aktifkan **Bluetooth** di kedua HP.
2. Lakukan *pairing* Bluetooth antara HP A dan HP B terlebih dahulu melalui pengaturan Bluetooth bawaan Android.
3. Hubungkan **TWS** ke masing-masing HP (opsional, namun sangat disarankan untuk pengalaman *full-duplex* terbaik tanpa *echo*).
4. Buka aplikasi **RouteUp** di kedua HP dan berikan semua izin yang diminta (Bluetooth, Mikrofon, Notifikasi).

### 3. Memulai Panggilan
- **Pada HP A**: Pilih perangkat pasangan dari daftar, lalu tekan tombol **"Tunggu Panggilan"**.
- **Pada HP B**: Pilih perangkat pasangan yang sama, lalu tekan tombol **"Mulai Panggilan"**.
- Setelah terhubung, aplikasi akan otomatis masuk ke layar panggilan aktif dan komunikasi suara dua arah siap digunakan.

---

## Catatan Teknis

- **Indikator Sinyal BT**: Pada Bluetooth Classic yang sudah terhubung, Android tidak menyediakan pembacaan RSSI secara langsung melalui API publik. Indikator kualitas sinyal (Bagus / Sedang / Buruk) dihitung berdasarkan kombinasi nilai *Round-Trip Time* (RTT) dan tingkat kehilangan paket (*packet loss*).
- **Perhitungan Latensi**: Nilai latensi yang ditampilkan pada layar Diagnostik merupakan hasil dari `RTT / 2 + jitter buffer`, belum termasuk *delay* internal perangkat keras TWS (umumnya berkisar 30–100 ms tergantung chipset TWS).

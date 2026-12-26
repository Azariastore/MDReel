# MonoReel

**Pemutar video lokal vertikal bergaya TikTok**

MonoReel adalah aplikasi Android untuk memutar video yang tersimpan di perangkat Anda dalam format vertikal (9:16), dengan pengalaman swipe mirip TikTok / Instagram Reels. Semua video diputar secara lokal — tanpa server, tanpa akun, tanpa iklan.

---

## Fitur Utama

### Pemutaran Video
- Swipe vertikal antar video (gaya feed TikTok)
- Kontrol pemutaran lengkap: play/pause, seek, kecepatan (0.5x – 2x)
- Mute / unmute
- Like & Favorit (disimpan lokal)
- Bagikan video ke aplikasi lain (WhatsApp, Telegram, dll.)
- Salin nama file
- Hapus video (dengan konfirmasi sistem MediaStore / All Files Access)

### Manajemen Folder
- Tambah folder melalui **Storage Access Framework (SAF)**
- Filter video berdasarkan folder
- Filter durasi (semua / pendek / panjang)
- Refresh otomatis saat kembali ke aplikasi

### Lainnya
- Mode tema (sistem / terang / gelap)
- Desain monokrom lembut, minimalis
- Cek update dari GitHub Releases (opsional)
- Install APK update langsung dari dalam aplikasi

---

## Screenshot / Preview

> (Tambahkan screenshot di folder `docs/` atau `screenshots/` jika diinginkan)

---

## Persyaratan

| Item | Nilai |
|------|--------|
| Min SDK | 24 (Android 7.0) |
| Target SDK | 37 |
| Bahasa | Kotlin + Jetpack Compose |
| Arsitektur | Single Activity, ViewModel, Room, DataStore |

---

## Build & Instalasi

### Prasyarat
- JDK 17 atau 21
- Android SDK (compileSdk 37)
- Gradle Wrapper (sudah termasuk di repo)

### Build Debug

```bash
./gradlew :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

### Build Release (Signed)

Pastikan file keystore dan environment variable sudah disiapkan:

```bash
export KEYSTORE_PATH=./my-upload-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password

./gradlew :app:assembleRelease
# atau bundle untuk Play Store
./gradlew :app:bundleRelease
```

### Build Otomatis via GitHub Actions

Workflow `.github/workflows/android-release.yml` akan membangun APK + AAB yang sudah ditandatangani.

1. Buat keystore dengan alias `upload`
2. Encode keystore ke Base64 → secret `KEYSTORE_BASE64`
3. Tambahkan secret `STORE_PASSWORD` dan `KEY_PASSWORD`
4. Push tag `v*` atau jalankan workflow secara manual

Lihat panduan lengkap di [`GITHUB_RELEASE.md`](GITHUB_RELEASE.md).

---

## Struktur Project (Ringkas)

```
MDReel/
├── app/
│   ├── src/main/
│   │   ├── java/com/example/
│   │   │   ├── MainActivity.kt
│   │   │   ├── MonoReelApplication.kt
│   │   │   ├── data/          # Room, Repository, Model
│   │   │   ├── ui/            # Compose screens, components, theme
│   │   │   └── ...
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts
├── .github/workflows/android-release.yml
├── .env.example
├── GITHUB_RELEASE.md
└── README.md
```

---

## Izin yang Digunakan

| Izin | Fungsi |
|------|--------|
| `READ_MEDIA_VIDEO` | Membaca video dari MediaStore (Android 13+) |
| `READ_EXTERNAL_STORAGE` | Kompatibilitas Android ≤ 12 |
| `MANAGE_EXTERNAL_STORAGE` (opsional) | Hapus file lebih mudah tanpa dialog per-file |
| `INTERNET` | Cek update dari GitHub Releases |
| `REQUEST_INSTALL_PACKAGES` | Install APK update dari dalam app |

---

## Lisensi

Belum ditentukan. Silakan sesuaikan sesuai kebutuhan Anda (MIT, Apache-2.0, atau proprietary).

---

## Catatan

- Aplikasi ini **100% offline** untuk pemutaran video. Fitur update hanya membutuhkan internet saat memeriksa rilis baru.
- Video yang ditampilkan berasal dari folder yang Anda pilih atau dari MediaStore.
- Desain mengikuti prinsip minimalis monokrom.

---

Dibuat dengan Jetpack Compose · Media3 (ExoPlayer) · Room · DataStore

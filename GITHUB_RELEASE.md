# Panduan Build & Release GitHub Actions — MonoReel

Workflow `.github/workflows/android-release.yml` otomatis membangun **APK Release** dan **AAB Release** yang sudah ditandatangani (*signed*) setiap kali Anda mendorong tag versi `v*` atau menjalankannya secara manual.

## 1. Buat Upload Keystore (sekali saja)

Pastikan **`-alias upload`** karena konfigurasi signing pada `app/build.gradle.kts` menggunakan alias `upload`.

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

## 2. Ubah Keystore ke Base64

- **Linux / macOS:**
  ```bash
  base64 -w 0 my-upload-key.jks > keystore.b64   # Linux
  base64 -i my-upload-key.jks | tr -d '\n' > keystore.b64  # macOS
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Content -NoNewline keystore.b64
  ```

> Jangan pernah mengunggah file `my-upload-key.jks` atau `keystore.b64` ke GitHub.

## 3. Tambahkan GitHub Secrets

Buka repository GitHub Anda → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**, lalu tambahkan:

| Nama Secret | Isi |
| --- | --- |
| `KEYSTORE_BASE64` | Isi teks satu baris dari `keystore.b64` |
| `STORE_PASSWORD` | Password keystore Anda |
| `KEY_PASSWORD` | Password key alias `upload` |

## 4. Jalankan Build & Release

- **Otomatis lewat Tag Versi:**
  ```bash
  git tag v1.0.0
  git push origin v1.0.0
  ```
  APK (`MonoReel-v1.0.0.apk`) dan AAB (`MonoReel-v1.0.0.aab`) akan otomatis dibuat dan dilampirkan ke **GitHub Releases**.
- **Manual lewat GitHub Actions:**
  Buka tab **Actions** → pilih **Android Build & Release** → **Run workflow** (isi `release_tag` seperti `v1.0.0` jika ingin sekalian menerbitkan Release).

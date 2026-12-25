# DroidPostman

[![Release](https://img.shields.io/badge/release-v0.7.0%2B12-D84E1B?style=flat-square)](https://github.com/ogibinedi/droidpostman/releases/tag/v0.7.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--34)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/ogibinedi/droidpostman)
[![Java](https://img.shields.io/badge/Java-11%20pure-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://github.com/ogibinedi/droidpostman)
[![Architecture](https://img.shields.io/badge/architecture-Clean%20%2B%20DRY-1E2430?style=flat-square)](https://github.com/ogibinedi/droidpostman)
[![Build](https://img.shields.io/badge/build-aapt2%20%2B%20javac%20%2B%20d8-4B5563?style=flat-square)](build.sh)
[![APK Size](https://img.shields.io/badge/APK-109%20KB-098658?style=flat-square)](https://github.com/ogibinedi/droidpostman/releases/latest)
[![Zero Dependencies](https://img.shields.io/badge/dependencies-0-0451A5?style=flat-square)](https://github.com/ogibinedi/droidpostman)
[![License: MIT](https://img.shields.io/badge/license-MIT-A31515?style=flat-square)](LICENSE)

Klien REST API ala Postman untuk Android. Ditulis dengan **Java murni** (tanpa AndroidX, tanpa Kotlin, tanpa library pihak ketiga), memakai **Clean Architecture** dan prinsip **DRY**. APK dibangun langsung di Termux dengan `aapt2` + `javac` + `d8`, jadi ukurannya tetap sangat kecil (~109 KB).

[![Download Latest APK](https://img.shields.io/badge/Download_APK-v0.7.0%2B12_(109_KB)-D84E1B?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ogibinedi/droidpostman/releases/latest/download/DroidPostman-v0.7.0+12.apk)
&nbsp;
[![All Releases](https://img.shields.io/badge/All_Releases-GitHub-1E2430?style=for-the-badge&logo=github&logoColor=white)](https://github.com/ogibinedi/droidpostman/releases)

- Package: `com.icl.droidpostman`
- Repository: `https://github.com/ogibinedi/droidpostman`
- Versi aplikasi: **0.7.0** (build `12`, lihat [CHANGELOG.md](CHANGELOG.md))
- Author: **Igoy Creative Lab.**
- Lisensi: [MIT](LICENSE)

## Screenshot

| Request (`GET /api/health`) | Response JSON (`GET /api/tasks`) | Collections | History | Environment |
| :---: | :---: | :---: | :---: | :---: |
| ![Request](docs/screenshots/main.png) | ![Response](docs/screenshots/request.png) | ![Collections](docs/screenshots/collection.png) | ![History](docs/screenshots/history.png) | ![Environment](docs/screenshots/env.png) |

## Fitur

- **Request builder**: multi-tab request (hingga 10 tab paralel), method (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`), URL (query params aman untuk fragment `#`), headers (toggle secret `Key`/`Txt`), body (`none`, `JSON`, `Text`, `Form urlencoded` berbentuk tabel, `Multipart form-data` dengan lampiran file via Storage Access Framework), assertions per request (`status`, `time`, `body contains`, `json $.path`), tombol **Cancel** untuk membatalkan request yang sedang berjalan, serta simpan draft otomatis lintas recreate/restart
- **Auth & keamanan lokal**: Bearer Token, Basic Auth, API Key, helper **OAuth 2.0** (`client_credentials`, `password`, `refresh_token`), nilai secret otomatis disamarkan dengan toggle `Show secret value`, peringatan konfirmasi sebelum kirim lewat `http://` non-lokal termasuk host spoofed & header `Authorization` manual, stripping kredensial saat redirect lintas origin/downgrade ke HTTP, dan **enkripsi AES-256-GCM at-rest lewat Android Keystore** untuk token Auth, header sensitif, draft, cookies persisten, & variabel Environment bertanda `Key`
- **Opsi request**: timeout koneksi/baca per request (detik), toggle follow HTTP redirect (301/302/303/307/308), **Cookie Jar** otomatis dengan opsi persistensi terenkripsi lintas restart (`Expires`, `Max-Age`, `Secure`), serta pengaturan **Proxy HTTP/HTTPS**, custom CA (`.pem`), dan opsi opt-in self-signed SSL untuk staging
- **cURL**: impor request dari perintah cURL (`Import cURL`, mendukung flag singkat gabungan seperti `-sX POST`, `--resolve`, dan peringatan `@file`) dan salin request sebagai perintah cURL (`Copy cURL`, variabel environment sudah disubstitusi)
- **Response viewer**: badge status berwarna, waktu (ms), ukuran, peringatan otomatis jika terpotong (>5 MB), tab `Body`/`Headers`/`Preview` (preview HTML default `SANDBOX` aman tanpa JS/jaringan, dengan toggle switch opt-in `Full` ber-guardrail konfirmasi untuk memuat CSS/JS memakai final URL sebagai `baseURL`; serta preview gambar `image/*` lengkap dengan resolusi px), toggle `Pretty`/`Raw`, pencarian teks di body/headers (`Find`, highlight kuning + jumlah kecocokan), simpan response ke file `.json`/`.html`/`.txt`/biner lossless (gambar, PDF, ZIP, dll. via SAF), formatter JSON khusus (urutan key & escaped slash terjaga), syntax highlighting JSON bergaya Postman Light di panel putih, dan salin body/headers
- **Collections**: buat, rename, duplicate, cari/filter, hapus collection; **Collection Runner** (`Run`) berurutan dengan hasil pass/fail per assertion; impor & ekspor format **Postman Collection v2.1** (folder bersarang penuh, warisi `auth` collection/folder, impor variabel collection, dan opsi export **exclude/include secrets**)
- **History**: otomatis menyimpan maks. 100 request terakhir, cari/filter URL atau method, hapus satu atau semua
- **Environment variables**: banyak environment, satu aktif, substitusi `{{nama_variabel}}` di URL, params, headers, auth, body, dan form/multipart text; tandai variabel sebagai secret (`Key`/`Txt`), serta import/export Environment JSON (opsi exclude/include secrets atau **terenkripsi passphrase** `DPENC:v1:` PBKDF2 + AES-256-GCM)
- **About app & In-app updater**: versi, build number, tanggal build, package name, author, teks lisensi MIT, serta cek update otomatis dari **GitHub Releases**, download APK lewat HTTPS dengan progres, dan install langsung tanpa membuka browser (menggunakan `ApkFileProvider` bawaan tanpa AndroidX)

## Tech stack

| Bagian | Pilihan |
| --- | --- |
| Bahasa | Java 11 (release target), JDK 21 di Termux |
| UI | Android framework view (programmatic), tema Material Light + dark header & code viewer putih |
| HTTP | `HttpURLConnection` (manual redirect loop, streaming multipart) |
| JSON | `org.json` bawaan Android + `JsonFormatter` & `JsonHighlighter` |
| File I/O | Storage Access Framework (`ACTION_OPEN_DOCUMENT`, `ACTION_CREATE_DOCUMENT`) |
| Penyimpanan | File JSON lokal + enkripsi secret `AES-256-GCM` (`AndroidKeyStore`) + `SharedPreferences` |
| Build & Signing | `aapt2`, `javac`, `d8`, `zipalign`, `apksigner` + JKS keystore |
| SDK | minSdk 26, targetSdk 34 |

## Struktur direktori

```
droid-postman/
├── AndroidManifest.xml
├── version.properties           # sumber tunggal VERSION_NAME & VERSION_CODE
├── keystore.properties.example  # contoh konfigurasi signing JKS
├── LICENSE                      # MIT License (Igoy Creative Lab.)
├── res/
│   ├── drawable/ic_launcher_bg.xml, ic_launcher_fg.xml
│   ├── mipmap-anydpi-v26/ic_launcher.xml
│   └── values/styles.xml
├── src/com/icl/droidpostman/
│   ├── domain/                  # aturan bisnis, tanpa dependensi Android
│   │   ├── model/
│   │   ├── repository/          # interface
│   │   ├── gateway/             # interface HTTP, FileSource, CollectionCodec
│   │   └── usecase/             # SendRequest, VariableResolver, RequestAssembler,
│   │                            # JsonFormatter, CurlParser, CurlBuilder, ExportCurl, ImportCollection
│   ├── data/                    # implementasi repository, HTTP multipart, Postman v2.1 codec
│   ├── di/                      # AppContainer (composition root)
│   └── presentation/            # MainActivity, screens, UI helpers (Ui, Tabs, JsonHighlighter, KeyValueEditor, Dialogs)
├── tools/                       # android.jar, droidpostman.jks (tidak di-commit)
├── examples/
│   └── restapi-lab/             # contoh API CRUD (Hono + SQLite + Vite/Bootstrap 5)
├── docs/
│   └── screenshots/             # screenshot UI aplikasi
├── build.sh
├── PRD.md
├── PROGRESS.md
└── CHANGELOG.md
```

Aturan dependensi: `presentation` → `domain` ← `data`. Lapisan `domain` tidak boleh mengimpor `android.*`.

## Versioning & Build

Versi diatur di [version.properties](version.properties):

```properties
VERSION_NAME=0.7.0
VERSION_CODE=12
```

Saat `./build.sh` dijalankan:
1. Membaca `version.properties`, membuat `BuildConfig.java`, dan menanam `versionCode`/`versionName` ke APK.
2. Jika `keystore.properties` atau `tools/droidpostman.jks` belum ada, keduanya dibuat otomatis dengan password acak (`chmod 600`).
3. Menandatangani APK memakai keystore JKS dan memverifikasi dengan `apksigner verify`.
4. Menghasilkan `DroidPostman-v<VERSION_NAME>+<VERSION_CODE>.apk` (~109 KB) dan menyalinnya ke `~/storage/downloads/` (bila tersedia).

> **Penting:** Jangan commit `tools/droidpostman.jks`, `*.keystore`, atau `keystore.properties` ke Git (sudah masuk `.gitignore`). Simpan cadangan keduanya di tempat aman agar update APK berikutnya tetap memakai signature yang sama.

Prasyarat di Termux: `pkg install openjdk-21 aapt aapt2 d8 apksigner zipalign python`, lalu salin `android.jar` (Android SDK Platform API 34) ke `tools/android.jar`.

```bash
bash scripts/test.sh   # test JVM domain + integration test HTTP mock server
./build.sh             # compile, sign JKS, dan salin APK ke Downloads
```

Install lewat file manager dari `Download/DroidPostman-v0.7.0+12.apk`, `termux-open`, atau `adb install`.

## Contoh API untuk Pengujian

Folder [examples/restapi-lab](examples/restapi-lab/README.md) berisi monorepo TypeScript (`Hono` + `SQLite` `node:sqlite` + `Vite` + `Bootstrap 5` + `Font Awesome`) dengan operasi CRUD lengkap untuk langsung diuji dari DroidPostman (`http://localhost:3000/api/tasks`) maupun browser (`http://localhost:5173`).

Panduan lengkap uji CRUD (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, validasi, Bearer auth, dan cURL siap import) ada di [examples/restapi-lab/CRUD_GUIDE.md](examples/restapi-lab/CRUD_GUIDE.md).

```bash
cd examples/restapi-lab
npm install
npm run dev
```

## Dokumen

- [PRD.md](PRD.md): kebutuhan produk
- [PROGRESS.md](PROGRESS.md): status pengerjaan
- [CHANGELOG.md](CHANGELOG.md): riwayat perubahan
- [LICENSE](LICENSE): lisensi MIT

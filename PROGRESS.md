# Progress

Terakhir diperbarui: 2026-12-25 (v0.1.0+1)

Legenda: [x] selesai, [~] sedang dikerjakan, [ ] belum

## Setup & Release Engineering
- [x] Cek toolchain Termux (aapt2, javac, d8, zipalign, apksigner tersedia)
- [x] Salin `android.jar` ke `tools/`
- [x] Rename package ke `com.icl.droidpostman`
- [x] Versioning tunggal lewat `version.properties` (`0.1.0` / build `1`) + auto-generate `BuildConfig.java`
- [x] Signing keystore JKS (`tools/droidpostman.jks` + `keystore.properties`, ter-gitignore) + `keystore.properties.example`
- [x] Lisensi MIT (`LICENSE`, author: `Igoy Creative Lab.`)
- [x] `build.sh` menyalin APK ke `~/storage/downloads/`
- [x] README, PRD, PROGRESS, CHANGELOG

## Domain
- [x] Model: `KeyValue` (dengan `file`), `AuthType`, `BodyType` (`MULTIPART`), `ApiRequest` (`form`, `timeoutSec`, `followRedirects`), `ApiResponse`, `PreparedRequest`, `RequestCollection`, `Environment`
- [x] Interface: `CollectionRepository`, `HistoryRepository`, `EnvironmentRepository`, `HttpGateway`, `FileSource`, `CollectionCodec`
- [x] Use case: `VariableResolver`, `RequestAssembler`, `SendRequestUseCase`, `JsonFormatter`, `CurlParser`, `CurlBuilder`, `ExportCurlUseCase`, `ImportCollectionUseCase`

## Data
- [x] `FileRepository<T>` (basis generik)
- [x] Repository collection, history, environment
- [x] `JsonMapper` (termasuk `form`, `timeoutSec`, `followRedirects`, `file`)
- [x] `HttpUrlConnectionGateway` (streaming multipart, timeout kustom, follow redirect manual)
- [x] `AndroidFileSource` (SAF `ContentResolver`)
- [x] `PostmanCollectionCodec` (import/export v2.1)

## Presentation
- [x] Theme & launcher icon baru (`res/values/styles.xml`, `res/drawable/ic_launcher.xml`)
- [x] Widget bersama: `Ui`, `Tabs`, `KeyValueEditor` (dukungan file), `JsonHighlighter`, `Dialogs` (termasuk `about` + MIT License)
- [x] `MainActivity` (header bar, env chip, About, SAF `FilePickerHost`)
- [x] `RequestScreen` (Import/Copy cURL, Form tabel, Multipart file, Options, JSON highlight, Pretty/Raw)
- [x] `CollectionsScreen` (Import/Export Postman v2.1, Rename collection)
- [x] `HistoryScreen` (card polish, jumlah item)
- [x] `EnvironmentScreen` (card polish, badge ACTIVE)

## Verifikasi
- [x] Test JVM domain (`JsonFormatter`, `VariableResolver`, `RequestAssembler`, `CurlParser`, `CurlBuilder`) lulus
- [x] Build APK `DroidPostman-v0.1.0+1.apk` sukses (61 KB)
- [x] `apksigner verify --print-certs` lolos (JKS `CN=DroidPostman, O=Igoy Creative Lab., C=ID`)
- [x] `aapt2 dump badging` mengonfirmasi `com.icl.droidpostman`, `versionCode='1'`, `versionName='0.1.0'`
- [ ] Uji manual di perangkat (GET/POST/PATCH/DELETE ke `restapi-lab`, multipart upload, cURL import/export, Postman v2.1 import/export, About dialog)

## Catatan
- Repository GitHub: `git@github.com:ogibinedi/droidpostman.git` (`.gitignore` mengecualikan `tools/android.jar`, `*.jks`, `*.keystore`, `keystore.properties`, `*.apk`, `build/`, `node_modules/`, `dist/`, dan `*.db*`).
- Contoh API CRUD + Web UI tersedia di `examples/restapi-lab/`.
- Ukuran APK: v0.1.0+1 (`com.icl.droidpostman`) = 61 KB.
- Package direset ke `com.icl.droidpostman` sebagai rilis awal v0.1.0 (build 1); prototipe lama `com.droidpostman` di HP bisa di-uninstall manual.

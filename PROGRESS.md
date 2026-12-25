# Progress

Terakhir diperbarui: 2026-12-25 (v0.6.3+11)

Legenda: [x] selesai, [~] sedang dikerjakan, [ ] belum

## Setup & Release Engineering
- [x] Cek toolchain Termux (aapt2, javac, d8, zipalign, apksigner tersedia)
- [x] Salin `android.jar` ke `tools/` (ter-gitignore)
- [x] Package ID `com.icl.droidpostman`
- [x] Versioning tunggal lewat `version.properties` (`0.6.3` / build `11`) + auto-generate `BuildConfig.java`
- [x] Signing keystore JKS (`tools/droidpostman.jks` + `keystore.properties`, ter-gitignore) + `keystore.properties.example`
- [x] Lisensi MIT (`LICENSE`, author: `Igoy Creative Lab.`)
- [x] `build.sh` menyalin APK ke `~/storage/downloads/`
- [x] GitHub Actions CI (`.github/workflows/ci.yml`) — siap aktif saat kuota reset Jan 2027
- [x] Contoh API CRUD + Web UI (`examples/restapi-lab/`)
- [x] README, PRD, PROGRESS, CHANGELOG, dan screenshot UI (`docs/screenshots/`)

## Domain
- [x] Model: `KeyValue` (dengan `file` & `secret`), `AuthType`, `BodyType` (`MULTIPART`), `ApiRequest` (`form`, `timeoutSec`, `followRedirects`), `ApiResponse` (`url`, `rawBytes`, `truncated`, `isBinary`), `AppUpdate`, `PreparedRequest` (`sensitiveHeaders`), `RequestCollection` (`variables`), `Environment`
- [x] Interface: `CollectionRepository`, `HistoryRepository`, `EnvironmentRepository`, `HttpGateway` (`Cancellation`), `FileSource`, `CollectionCodec` (`includeSecrets`), `EnvironmentCodec`, `CookieJar`, `UpdateChecker`, `SecretCipher`
- [x] Use case: `VariableResolver`, `RequestAssembler` (`isInsecureAuth`, `isLocalHost`, fragment `#`), `SendRequestUseCase`, `JsonFormatter`, `CurlParser` (`parseDetailed`), `CurlBuilder`, `ExportCurlUseCase`, `ImportCollectionUseCase`, `VersionComparator`

## Data
- [x] `FileRepository<T>` (basis generik, backup `*.corrupt-*.bak`, cegah overwrite saat `IOException`)
- [x] Repository collection, history, environment + `RequestDraftStore` (draft terenkripsi)
- [x] `JsonMapper` (termasuk `form`, `timeoutSec`, `followRedirects`, `file`, `secret`, auto-encrypt header sensitif, `variables`)
- [x] `HttpUrlConnectionGateway` (streaming multipart, timeout kustom, follow redirect manual + strip kredensial lintas origin, deteksi biner & truncated >5 MB, pembatalan koneksi, CookieJar)
- [x] `InMemoryCookieJar` (domain, path, Secure, Max-Age=0)
- [x] `AndroidFileSource` (SAF `ContentResolver`)
- [x] `PostmanCollectionCodec` (import/export v2.1)
- [x] `JsonEnvironmentCodec` (import/export Environment JSON, opsi exclude secrets)
- [x] `GitHubUpdateChecker`, `ApkDownloader` (HTTPS + validasi header ZIP/APK), `ApkFileProvider` (read-only `ContentProvider`)
- [x] `AndroidKeystoreCipher` (enkripsi secret at-rest AES-256-GCM + migrasi otomatis dari plaintext lama)

## Presentation
- [x] Theme & adaptive launcher icon (`res/values/styles.xml`, `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_bg.xml`, `ic_launcher_fg.xml`)
- [x] Widget bersama: `Ui`, `Tabs`, `KeyValueEditor` (file & secret mask), `JsonHighlighter` (Postman Light), `Dialogs` (`choices`, `about`, MIT License)
- [x] `MainActivity` (header bar, env chip, About, SAF `FilePickerHost.saveFile`)
- [x] `RequestScreen` (Import/Copy cURL, Form tabel, Multipart file, Options + Cookie Jar, masking secret Auth, peringatan HTTP non-lokal, response `Body`/`Headers`/`Preview` HTML sandbox & gambar, Find/Save/Copy/Pretty/Raw)
- [x] `CollectionsScreen` (Import/Export Postman v2.1, Rename, Duplicate, Search, tanpa subtitle URL duplikat)
- [x] `HistoryScreen` (Search, jumlah item, hapus satuan/semua)
- [x] `EnvironmentScreen` (Import/Export JSON, secret toggle, badge ACTIVE)

## Verifikasi
- [x] Test JVM permanen (`scripts/test.sh` → 90 domain + 27 HTTP gateway assertions lulus = 117 assertion)
- [x] Build APK `DroidPostman-v0.6.3+11.apk` sukses (89 KB)
- [x] `apksigner verify` lolos (JKS `CN=DroidPostman, O=Igoy Creative Lab., C=ID`)
- [x] `aapt2 dump badging` mengonfirmasi `com.icl.droidpostman`, `versionCode='11'`, `versionName='0.6.3'`, `REQUEST_INSTALL_PACKAGES`
- [x] Uji install & update in-app di perangkat (v0.6.0+8, ~81 KB, berjalan baik tanpa error)
- [ ] Uji manual v0.6.3+11 di perangkat (Cancel, draft persist saat ganti dark mode, import/export Postman auth & secrets, save PDF/ZIP)

## Milestone Berikutnya (Backlog v0.7.0+)
- [ ] Dukungan proxy HTTP/HTTPS & custom CA / opsi self-signed SSL untuk server staging
- [ ] Persistent Cookie Jar (opsional simpan antar sesi)
- [ ] Export/import Environment langsung terenkripsi dengan passphrase opsional
- [ ] Folder bersarang penuh saat import/export Postman Collection v2.1
- [ ] Collection Runner sederhana & assertion status/JSON path
- [ ] Multi-tab request & OAuth 2.0 flow
- [ ] Flavor rilis Play Store terpisah (tanpa `REQUEST_INSTALL_PACKAGES` + target API terbaru)

## Catatan
- Repository GitHub: `git@github.com:ogibinedi/droidpostman.git` (SHA-256). Tag release di-push manual selama kuota GitHub Actions belum reset (awal Jan 2027).
- Ukuran APK: v0.1.0+1 = 61 KB, v0.2.0+2 = 65 KB, v0.3.0+3 = 69 KB, v0.4.0+4 = 73 KB, v0.4.1+5 = 73 KB, v0.5.0+6 = 81 KB, v0.5.1+7 = 81 KB, v0.6.0+8 = 81 KB, v0.6.1+9 = 89 KB, v0.6.2+10 = 89 KB, v0.6.3+11 = 89 KB.

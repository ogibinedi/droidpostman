# Changelog

Format mengikuti [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/) dan [SemVer](https://semver.org/lang/id/).

## [Unreleased]

## [0.7.3] - 2026-12-25

### Changed
- **Transisi tab halus di semua navigasi tab:** `Tabs` kini memiliki indikator bar aktif yang bergeser mulus (`translationX` + ease-out `DecelerateInterpolator`) serta transisi warna label (`ArgbEvaluator`). Helper bersama `Ui.animateTabEnter(...)` menerapkan animasi fade + slide terarah berbasis GPU pada tab request (`Params`/`Headers`/`Auth`/`Body`/`Opts`), tab response (`Body`/`Headers`/`Preview`, indikator ikut tersinkron saat berpindah multi-tab), dan navigasi bawah (`Request`/`Collections`/`History`/`Env`). Keempat layar utama kini dipasang sekali dengan `VISIBLE`/`GONE` (tanpa `removeAllViews()`) sehingga perpindahan layar instan dan posisi scroll tetap terjaga.
- Versi dinaikkan ke `0.7.3` (`versionCode=15`) di `version.properties` dan `AndroidManifest.xml`.

## [0.7.2] - 2026-12-25

### Fixed
- Memperbaiki ANR / freeze saat startup dan saat tambah/pindah/tutup tab request: `AndroidKeystoreCipher` kini meng-cache `SecretKey` di memori agar tidak melakukan IPC `KeyStore.load(null)` + `getEntry(...)` berulang kali pada setiap nilai terenkripsi, `FileEnvironmentRepository` meng-cache daftar environment di memori (invalidasi saat `save`/`delete`), dan `RequestScreen.load()` tidak lagi memanggil `onEnvChanged.run()` setiap aksi tab.
- Memperbesar area sentuh tombol tutup tab (`×`, min 28×28dp dengan ripple) dan mengikat klik tab/tutup ke referensi `TabState` (bukan indeks statis) agar ketukan cepat berulang tidak salah menutup tab atau memicu indeks usang.

### Changed
- Versi dinaikkan ke `0.7.2` (`versionCode=14`) di `version.properties` dan `AndroidManifest.xml`.

## [0.7.1] - 2026-12-25

### Fixed
- Memperbaiki force close saat menambah/berpindah/menutup tab request: `tabStrip.removeAllViews()` kini ditunda lewat `tabStrip.post(...)` agar tidak menghapus view anak di dalam `OnClickListener`-nya sendiri, tidak lagi dipanggil dua kali dalam satu aksi, tidak lagi memanggil `collect()` saat render chip tab, memakai `FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)` pada `HorizontalScrollView`, dan memakai `RippleDrawable` + `singleLine` yang rapi.
- Menjaga semua pembacaan `Spinner.getSelectedItemPosition()` lewat `safeIndex(...)` dan null-safety di `RequestScreen.load(...)` agar tidak memicu `ArrayIndexOutOfBoundsException` / `NullPointerException` sebelum layout selesai.
- Memperluas penanganan error saat startup pada `RequestDraftStore`, `PersistentCookieJar`, dan restore draft di `MainActivity` agar kegagalan decrypt Keystore / state rusak tidak membuat aplikasi gagal terbuka / stuck di logo.
- Menambahkan perekam crash lokal ringan (`last_crash.txt`) di `MainActivity` yang menampilkan dialog stack trace (dengan tombol **Copy**) saat aplikasi dibuka kembali setelah force close.

### Changed
- Versi dinaikkan ke `0.7.1` (`versionCode=13`) di `version.properties` dan `AndroidManifest.xml`.

## [0.7.0] - 2026-12-25

### Added
- **Persistent Cookie Jar (opsional):** `PersistentCookieJar` menyimpan cookies secara opsional lintas restart aplikasi di `cookies.json` (nilai cookie terenkripsi via `AndroidKeystoreCipher`), dengan toggle `Persist cookies across restarts (encrypted)` di tab `Opts`. `InMemoryCookieJar` kini juga mendukung atribut `Expires` (RFC 1123) serta `snapshot()`/`restore()`.
- **Dukungan Proxy HTTP/HTTPS & Custom CA / self-signed SSL:** `NetworkConfig` dan `FileNetworkSettingsStore` menyimpan pengaturan proxy (host/port), opsi opt-in `Allow self-signed / insecure SSL` untuk server staging, serta import sertifikat CA custom (`.pem`) yang digabung dengan trust store sistem di `HttpUrlConnectionGateway`. Tersedia lewat tombol `Proxy & SSL…` di tab `Opts`.
- **Export/Import Environment terenkripsi dengan passphrase:** `PassphraseCrypto` (PBKDF2-HMAC-SHA256 100.000 iterasi + AES-256-GCM, format `DPENC:v1:...`) ditambahkan ke `EnvironmentScreen` (`Save/Copy encrypted (passphrase)` dan deteksi otomatis saat import).
- **Folder bersarang penuh Postman v2.1:** `ApiRequest.folder` menyimpan path folder bersarang (mis. `"Auth / V2"`), ditampilkan sebagai header folder di `CollectionsScreen`, ikut dicari di filter, disimpan di `JsonMapper`, dan di-export kembali sebagai hierarki `item` bersarang penuh oleh `PostmanCollectionCodec`.
- **Collection Runner & Assertion sederhana:** `AssertionEvaluator` (parser JSON ringan bebas dependensi `org.json`) mendukung aturan `status`, `time`, `body contains`, dan `json $.path` (`exists`, `==`, `!=`, `contains`); `CollectionRunner` menjalankan seluruh request dalam collection secara berurutan dengan tombol `Run` dan tampilan pass/fail langsung di `CollectionsScreen` serta field `Assertions` per request di tab `Opts`.
- **Multi-tab request & OAuth 2.0 flow:** `RequestScreen` kini mendukung hingga 10 tab request paralel (lengkap dengan state response per tab, tombol `+` dan tutup `×`), serta helper `OAuth2TokenHelper` (`Get OAuth 2.0 Token…` di panel `Auth`) untuk alur `client_credentials`, `password`, dan `refresh_token` yang langsung mengisi Bearer token.

### Fixed
- `RequestAssembler.maskSecrets` & `isSensitiveFieldName` kini juga menutupi nama camelCase/varian (`refreshToken`, `accessToken`, `clientSecret`, `idToken`, `authToken`, `apiKey`, `x-api-key`, `x-auth-token`, `pwd`, `passcode`, `otp`, `pin`) serta nilai secret berupa angka pada JSON (diganti `null` agar JSON tetap valid) saat export `exclude secrets`.

### Changed
- Test suite diperluas menjadi **149 assertion** (`120` domain + `29` HTTP gateway).
- Versi dinaikkan ke `0.7.0` (`versionCode=12`) di `version.properties` dan `AndroidManifest.xml`.

## [0.6.3] - 2026-12-25

### Fixed
- `RequestAssembler.maskSecrets` kini memakai possessive quantifier `(?:[^"\\]++|\\.)*+` untuk mencegah `StackOverflowError` pada nilai secret JSON yang sangat panjang, serta mencocokkan awal teks (`^|[?&]`) agar secret di awal body teks seperti `password=abc&user=x` ikut ter-mask saat export `exclude secrets`.

### Changed
- Test suite diperluas menjadi **117 assertion** (`90` domain + `27` HTTP gateway).
- Versi dinaikkan ke `0.6.3` (`versionCode=11`) di `version.properties` dan `AndroidManifest.xml`.

## [0.6.2] - 2026-12-25

### Security
- Memperluas deteksi header sensitif (`RequestAssembler.isSensitiveHeaderName`) dengan `X-API-Key`, `API-Key`, `ApiKey`, dan `X-Auth-Token` sehingga header manual tanpa tanda `Key` ikut di-strip saat redirect lintas origin, di-mask saat export `exclude secrets`, dan terenkripsi at-rest.
- Memperketat export Postman v2.1 (`exclude secrets`) dengan `RequestAssembler.isSensitiveFieldName` & `maskSecrets`: ikut mengosongkan nilai sensitif (`password`, `passwd`, `secret`, `client_secret`, `token`, `access_token`, `refresh_token`, `api_key`, `apikey`, `api-key`) pada URL raw, query params, form/multipart, variabel collection, serta body JSON/teks.

### Fixed
- `PostmanCollectionCodec` kini mengimpor auth Postman tipe `apikey` dengan `"in": "query"` sebagai query param bertanda `secret=true` (bukan header).
- `CollectionsScreen` kini menerima callback `onEnvChanged` dari `MainActivity` sehingga chip `Env:` langsung diperbarui dan environment baru dari variabel collection langsung aktif meski sebelumnya sudah ada environment aktif.

### Changed
- Test suite diperluas menjadi **115 assertion** (`88` domain + `27` HTTP gateway).
- Versi dinaikkan ke `0.6.2` (`versionCode=10`) di `version.properties` dan `AndroidManifest.xml`.

## [0.6.1] - 2026-12-25

### Security
- Redirect lintas origin atau downgrade `https://` ke `http://` di `HttpUrlConnectionGateway` kini menghapus header `Authorization`, `Proxy-Authorization`, `Cookie`, serta header API key/secret (`PreparedRequest.sensitiveHeaders`); redirect `301`/`302`/`303` `POST`→`GET` juga menghapus `Content-Type`/`Content-Length`.
- Validasi host lokal (`RequestAssembler.isLocalHost`) diperketat ke IPv4/IPv6 valid (`localhost`, `0.0.0.0`, `::1`, `127.0.0.0/8`, `10.0.0.0/8`, `192.168.0.0/16`, `172.16.0.0/12`) agar host seperti `http://10.evil.com` dan `http://localhost.evil.com` tetap memicu peringatan HTTP dan default ke `https://`. Peringatan HTTP kini juga aktif untuk header `Authorization`/`Proxy-Authorization` manual.
- Export collection Postman v2.1 (`CollectionCodec`/`PostmanCollectionCodec`/`CollectionsScreen`) kini menawarkan opsi **exclude secrets** atau **include secrets** lewat file maupun clipboard (menghapus token Bearer, password Basic, value API key, header sensitif, dan field `secret=true`).
- Tombol toggle secret `Key`/`Txt` (`headers.setSecretsEnabled(true)`) kini diaktifkan di tab `Headers`, dan `JsonMapper` otomatis mengenkripsi header `Authorization`, `Proxy-Authorization`, dan `Cookie` di `history.json`, `collections.json`, dan draft meski tidak ditandai manual.

### Fixed
- `FileRepository` tidak lagi diam-diam menganggap JSON rusak sebagai kosong lalu menimpanya: file yang gagal di-parse (`JSONException`) di-backup otomatis ke `*.corrupt-<timestamp>.bak`, dan kegagalan baca (`IOException`) memblokir overwrite agar data tidak hilang.
- Response biner selain gambar (PDF, ZIP, octet-stream, audio, video, font) kini dideteksi lewat `ApiResponse.isBinary()`, melewati decode UTF-8, dan disimpan secara lossless via `picker.saveBytes(...)` dengan ekstensi MIME yang sesuai.
- Response melebihi batas 5 MB kini ditandai `ApiResponse.truncated=true` (mendeteksi tepat di batas byte lewat peek 1 byte) dan menampilkan peringatan `truncated (>5 MB)` di UI serta saat menyimpan.
- `CurlParser` kini memproses flag singkat gabungan seperti `-sX POST` / `-sSLXPUT` dengan benar, menambahkan `--resolve` dan opsi curl bernilai umum lainnya ke `WITH_VALUE`, serta menonaktifkan placeholder dan menampilkan dialog peringatan untuk `-F file=@...`, `-d @file`, dan `--json @file`.
- `RequestAssembler.buildUrl` kini menyisipkan query params sebelum fragment `#...` (mis. `/p?q=1#top`), bukan sesudahnya.
- `PostmanCollectionCodec` kini mewarisi `auth` level collection dan folder (mendukung `inherit` dan `noauth`), mempertahankan variabel collection (`RequestCollection.variables`), serta menawarkan impor variabel collection sebagai Environment.

### Added
- Tombol **Cancel** saat request sedang berjalan menggunakan `HttpGateway.Cancellation` yang memanggil `HttpURLConnection.disconnect()` agar koneksi langsung dibatalkan.
- Persistensi draft request terenkripsi (`RequestDraftStore`) dan penyimpanan tab aktif via `onPause`/`onSaveInstanceState` sehingga draft tidak hilang saat Activity dibuat ulang (misalnya ganti dark mode) atau aplikasi dibuka kembali.

### Changed
- Test suite diperluas menjadi **107 assertion** (`81` domain + `26` HTTP gateway).
- Memperbarui `examples/restapi-lab`: nomor urut tabel `No` (tanpa menampilkan ID database), kolom `sortOrder` dengan tombol naik/turun dan arah urut `asc`/`desc`, fitur multiple delete (`POST /api/tasks/bulk-delete`), serta custom popup konfirmasi Bootstrap 5.
- Versi dinaikkan ke `0.6.1` (`versionCode=9`) di `version.properties` dan `AndroidManifest.xml`.

## [0.6.0] - 2026-12-25

### Added
- **Enkripsi secret lokal at-rest (`AndroidKeyStore` AES-256-GCM):**
  - `SecretCipher` (domain interface) & `AndroidKeystoreCipher` (kunci 256-bit alias `droidpostman_secret_v1`, random 12-byte IV, prefix `enc:v1:`).
  - `JsonMapper` dan repository (`FileCollectionRepository`, `FileHistoryRepository`, `FileEnvironmentRepository`) otomatis mengenkripsi token Bearer, password Basic, value API Key, dan variabel Environment bertanda `Key` (`secret=true`).
  - Data lama plaintext tetap terbaca tanpa kehilangan data dan otomatis terenkripsi pada penyimpanan berikutnya.
- **Integration test HTTP mock server:** `test/com/icl/droidpostman/data/HttpGatewayTest.java` (JDK `com.sun.net.httpserver.HttpServer`, 15 assertion) menguji `POST` JSON + Bearer, `Set-Cookie` replay, redirect disabled/followed + final URL, binary image `rawBytes`, dan timeout.

### Changed
- `scripts/test.sh` kini menjalankan `DomainTest` (54 assertion) dan `HttpGatewayTest` (15 assertion) = **69 assertion**.
- Versi dinaikkan ke `0.6.0` (`versionCode=8`) di `version.properties` dan `AndroidManifest.xml`.

### Added
- Menambahkan panduan penggunaan CRUD lengkap di `examples/restapi-lab/CRUD_GUIDE.md` (setup environment, `GET`/`POST`/`PUT`/`PATCH`/`DELETE`, validasi `400`, Bearer auth, cURL siap import, dan tabel status code) beserta tautan dari README.

## [0.5.1] - 2026-12-25

### Fixed
- Memperbaiki scroll pada tab `Preview` HTML (`WebView` di dalam `ScrollView` luar) dengan `requestDisallowInterceptTouchEvent(true)` agar halaman panjang bisa di-scroll ke bawah maupun ke samping dengan mulus baik di mode `SANDBOX` maupun `FULL PREVIEW`.

### Changed
- Tinggi viewport preview HTML ditingkatkan dari `360dp` ke `460dp`, scrollbar vertikal diaktifkan, dan pinch-to-zoom diaktifkan tanpa tombol zoom mengambang.
- Versi dinaikkan ke `0.5.1` (`versionCode=7`) di `version.properties` dan `AndroidManifest.xml`.

## [0.5.0] - 2026-12-25

### Added
- **In-app Update Checker & Installer** di dialog `About`:
  - `AppUpdate`, `UpdateChecker`, `VersionComparator` (perbandingan SemVer + suffix `+build`).
  - `GitHubUpdateChecker` mengecek rilis terbaru dari `repos/ogibinedi/droidpostman/releases/latest`.
  - `ApkDownloader` mengunduh APK khusus lewat `https://` (batas 20 MB, progres persen, dan validasi magic bytes ZIP/APK `PK\x03\x04`).
  - `ApkFileProvider` (`ContentProvider` read-only bawaan tanpa AndroidX, `exported="false"`, canonical path check khusus `cacheDir/updates/*.apk`) dan izin `REQUEST_INSTALL_PACKAGES` untuk langsung memicu installer Android.
  - Jika izin "install unknown apps" belum aktif, otomatis membuka halaman pengaturan aplikasi lalu siap di-install dengan satu ketukan.
- Unit test `VersionComparator` di `DomainTest` (total 54 assertion).

### Changed
- Versi dinaikkan ke `0.5.0` (`versionCode=6`) di `version.properties` dan `AndroidManifest.xml`.

## [0.4.1] - 2026-12-25

### Added
- Toggle switch **`Full`** di tab `Preview` HTML untuk memuat CSS, gambar, dan JavaScript memakai final URL request (`ApiResponse.url`) sebagai `baseURL`.
- **Guardrail keamanan:**
  - Default tetap **`SANDBOX`** (CSS/JS & jaringan eksternal diblokir).
  - Dialog peringatan konfirmasi muncul sebelum mengaktifkan `Full preview`.
  - Otomatis reset kembali ke `SANDBOX` setiap mengirim request baru atau menekan `New`.
  - `allowFileAccess=false`, `allowContentAccess=false`, `MIXED_CONTENT_NEVER_ALLOW`, serta `WebViewClient` tetap memblokir navigasi `file://` dan `content://` meski mode `Full` aktif.

### Changed
- `HttpUrlConnectionGateway` menyimpan final URL (setelah redirect) ke `ApiResponse.url`.
- Versi dinaikkan ke `0.4.1` (`versionCode=5`) di `version.properties` dan `AndroidManifest.xml`.

## [0.4.0] - 2026-12-25

### Added
- **Response Preview tab (`Preview`):**
  - Preview **HTML** (`text/html` atau body `<!doctype html>`/`<html>`) di `WebView` ter-sandbox (`javaScriptEnabled=false`, `allowFileAccess=false`, `allowContentAccess=false`, `blockNetworkLoads=true`), otomatis di-destroy saat Activity ditutup.
  - Preview **gambar** (`image/*`) langsung dari `ApiResponse.rawBytes` via `BitmapFactory`, lengkap dengan informasi resolusi piksel dan MIME type.
- Simpan file biner lossless (`FilePickerHost.saveBytes`) sehingga tombol `Save` menyimpan gambar `.png`/`.jpg`/`.webp`/`.gif` dan halaman `.html` tanpa korupsi UTF-8.
- Unit test deteksi `ApiResponse.isImage()` dan `isHtml()` di `DomainTest` (total 46 assertion).
- Menambahkan badge label tech stack (release, Android API, Java 11, Clean + DRY, aapt2/javac/d8, ukuran APK, zero dependencies, MIT) dan tombol Download APK terbaru di `README.md`.

### Changed
- `HttpUrlConnectionGateway` menyimpan `rawBytes` pada `ApiResponse` dan melewati decode UTF-8 untuk response gambar.
- Versi dinaikkan ke `0.4.0` (`versionCode=4`) di `version.properties` dan `AndroidManifest.xml`.

## [0.3.0] - 2026-12-25

### Added
- **Cookie Jar otomatis:** `CookieJar` / `InMemoryCookieJar` menyimpan dan mengirim ulang header `Cookie` per domain/path (mendukung `Domain`, `Path`, `Secure`, `Max-Age=0`), plus tombol `Cookies (N)` di tab `Opts` untuk melihat dan menghapus cookies.
- **Pencarian di response:** tombol `Find` membuka kotak pencarian di response card dengan highlight kuning (`#FEF08A`) dan jumlah kecocokan (berfungsi di JSON ber-highlight, raw body, maupun headers).
- **Simpan response ke file:** tombol `Save` di bar response menyimpan body/headers ke `.json` atau `.txt` lewat SAF (`FilePickerHost.saveFile`).
- **Adaptive icon:** `res/mipmap-anydpi-v26/ic_launcher.xml` dengan layer `ic_launcher_bg.xml` dan `ic_launcher_fg.xml`.
- Unit test `InMemoryCookieJar` ditambahkan ke `DomainTest` (total 41 assertion).
- Menambahkan 5 screenshot UI di `docs/screenshots/` (`main.png`, `request.png`, `collection.png`, `history.png`, `env.png`) dan galeri screenshot di `README.md`.

### Changed
- `CollectionsScreen`: menyembunyikan subtitle URL duplikat ketika request tidak memiliki nama khusus.
- `FilePickerHost.saveJsonFile` digeneralisasi menjadi `saveFile(name, content, mimeType)` untuk dipakai bersama oleh export collection, export environment, dan simpan response (DRY).
- Versi dinaikkan ke `0.3.0` (`versionCode=3`) di `version.properties` dan `AndroidManifest.xml`.

## [0.2.0] - 2026-12-25

### Added
- **Keamanan:** masking nilai secret di panel Auth (toggle `Show secret value`), flag `secret` pada variabel Environment (`Key`/`Txt` toggle di `KeyValueEditor`, disimpan di `environments.json`), dan dialog peringatan konfirmasi sebelum mengirim auth credentials lewat `http://` non-lokal (`RequestAssembler.isInsecureAuth`).
- **Import/Export Environment:** `EnvironmentCodec` / `JsonEnvironmentCodec` mendukung format Postman Environment JSON & DroidPostman JSON lewat file (SAF) atau clipboard, dengan opsi **exclude secrets** (direkomendasikan) atau include secrets.
- **Alur kerja:** kotak pencarian/filter live di `CollectionsScreen` dan `HistoryScreen`, serta tombol **Dup** untuk menduplikasi request di dalam collection.
- **Test & CI:** test suite JVM permanen di `test/com/icl/droidpostman/domain/usecase/DomainTest.java`, skrip `scripts/test.sh` (33 assertion), dan workflow GitHub Actions `.github/workflows/ci.yml` (domain tests + `examples/restapi-lab` typecheck/test/build).
- Menambahkan contoh proyek API CRUD + Web UI di `examples/restapi-lab/` (Hono + SQLite `node:sqlite` + Vite + Bootstrap 5 + Font Awesome CDN) untuk pengujian langsung dengan DroidPostman.
- Menambahkan aturan `.gitignore` untuk `node_modules/`, `dist/`, `*.db*`, dan `.env`.

### Changed
- Versi dinaikkan ke `0.2.0` (`versionCode=2`) di `version.properties` dan `AndroidManifest.xml`.
- Merapikan dialog pilihan import/export ke helper bersama `Dialogs.choices(...)` (DRY).

## [0.1.0] - 2026-12-25

Rilis awal dengan package ID `com.icl.droidpostman` (build `1`).

### Added
- Request builder: method (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`), URL, query params, headers, body (`none`, `JSON`, `Text`, `Form urlencoded` berbentuk tabel, `Multipart form-data` dengan lampiran file via Storage Access Framework).
- Auth: Bearer Token, Basic Auth, API Key.
- Opsi request di tab `Opts`: timeout kustom (detik) dan toggle follow HTTP redirects (manual loop, maks. 10 hop).
- Import dari cURL (`CurlParser`) dan Copy sebagai cURL (`CurlBuilder`).
- Collections: buat, rename, simpan, buka, hapus, serta Import/Export **Postman Collection v2.1** (`PostmanCollectionCodec`) lewat file JSON atau teks clipboard.
- History otomatis (maks. 100 request), hapus satuan atau semua.
- Environment variables dengan substitusi `{{var}}` di URL, params, headers, auth, body, dan form/multipart text.
- Response viewer: badge status berwarna, waktu (ms), ukuran, tab `Body`/`Headers`, `JsonFormatter` (urutan key & escaped slash terjaga), `JsonHighlighter` bergaya Postman Light (latar putih `#FFFFFF`, key `#A31515`, string `#0451A5`, number `#098658`, boolean/null `#005CC5`, tanda baca `#334155`), toggle `Pretty`/`Raw`, horizontal scroll, dan salin body/headers.
- UI Material Light dengan app bar gelap (`#1E2430`), chip environment aktif, kartu putih ber-border, tombol `borderlessButtonStyle` oranye berkontras tinggi (`#D84E1B`) tanpa baseline clipping, tema `res/values/styles.xml`, dan launcher icon `res/drawable/ic_launcher.xml`.
- Dialog `About` berisi versi, build number, tanggal build, package `com.icl.droidpostman`, author (`Igoy Creative Lab.`), dan teks lengkap lisensi MIT.
- Versioning tunggal via `version.properties` dengan auto-generate `BuildConfig.java`, signing keystore JKS (`tools/droidpostman.jks` + `keystore.properties`, ter-gitignore), `keystore.properties.example`, dan `build.sh` (auto-copy APK ke `~/storage/downloads/`).
- Clean Architecture (domain, data, presentation) dalam Java murni tanpa library eksternal.
- Dokumen proyek (`README.md`, `PRD.md`, `PROGRESS.md`, `CHANGELOG.md`), `LICENSE` (MIT, `Copyright (c) 2026 Igoy Creative Lab.`), dan `.gitignore`.

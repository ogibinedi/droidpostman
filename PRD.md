# PRD: DroidPostman

## 1. Latar belakang
Developer yang bekerja dari HP (misalnya lewat Termux) butuh cara cepat menguji REST API tanpa membuka laptop. Postman tidak punya klien Android yang ringan. DroidPostman mengisi celah itu.

## 2. Tujuan
- Menguji endpoint REST langsung dari Android.
- APK kecil, dibangun tanpa Gradle dan tanpa AndroidX.
- Kode mudah dirawat: Clean Architecture dan DRY.

## 3. Non-goal (versi awal)
- Sinkronisasi cloud atau akun pengguna
- WebSocket, GraphQL, gRPC
- Scripting pre-request atau test runner otomatis
- OAuth 2.0 / Digest / AWS Signature

## 4. Pengguna
Developer backend dan mobile yang ingin memverifikasi API di perangkat.

## 5. Kebutuhan fungsional

| ID | Kebutuhan | Prioritas | Status |
| --- | --- | --- | --- |
| F1 | Pilih method HTTP dan isi URL | P0 | v0.1.0 |
| F2 | Edit query params (key, value, on/off) | P0 | v0.1.0 |
| F3 | Edit headers (key, value, on/off) | P0 | v0.1.0 |
| F4 | Body: none, JSON, text, form urlencoded (tabel), multipart form-data (file) | P0 | v0.1.0 |
| F5 | Auth: none, Bearer, Basic, API Key | P0 | v0.1.0 |
| F6 | Kirim request di background thread, UI tidak freeze | P0 | v0.1.0 |
| F7 | Tampilkan status, pesan, waktu (ms), ukuran, headers, body | P0 | v0.1.0 |
| F8 | Pretty-print + syntax highlighting JSON, toggle Pretty/Raw | P1 | v0.1.0 |
| F9 | Salin body/headers response | P1 | v0.1.0 |
| F10 | History otomatis, maks. 100 item, bisa dihapus satuan/semua | P0 | v0.1.0 |
| F11 | Collections: buat, rename, simpan request, buka, hapus | P0 | v0.1.0 |
| F12 | Environment: banyak environment, satu aktif, variabel `{{var}}` | P0 | v0.1.0 |
| F13 | Error jaringan ditampilkan jelas (timeout, DNS, SSL, redirect loop) | P0 | v0.1.0 |
| F14 | Import dari cURL & Copy sebagai cURL | P1 | v0.1.0 |
| F15 | Import/Export Postman Collection v2.1 (file JSON atau teks) | P1 | v0.1.0 |
| F16 | Opsi request: timeout kustom & toggle follow redirects | P1 | v0.1.0 |
| F17 | Dialog About (versi, build number, package, author, lisensi MIT) | P1 | v0.1.0 |
| F18 | Masking secret (Auth & Environment) dan peringatan HTTP non-lokal | P0 | v0.2.0 |
| F19 | Import/Export Environment JSON (opsi exclude secrets) | P1 | v0.2.0 |
| F20 | Search/filter di Collections & History, duplicate request di Collections | P1 | v0.2.0 |
| F21 | Test suite JVM permanen (`test/`, `scripts/test.sh`) & GitHub Actions CI | P1 | v0.2.0 |
| F22 | Cookie Jar otomatis per sesi (domain, path, Secure, Max-Age=0, lihat & hapus) | P1 | v0.3.0 |
| F23 | Pencarian teks di body/headers response (highlight + jumlah kecocokan) | P1 | v0.3.0 |
| F24 | Simpan response body/headers ke file `.json`/`.txt` via SAF | P1 | v0.3.0 |
| F25 | Adaptive launcher icon (`mipmap-anydpi-v26`) | P2 | v0.3.0 |
| F26 | Tab Preview response untuk HTML (`SANDBOX` default + toggle opt-in `Full` ber-guardrail) dan gambar (`image/*`) + save biner | P1 | v0.4.1 |
| F27 | Cek update otomatis dari GitHub Releases, download HTTPS & install APK langsung di dialog About | P1 | v0.5.0 |
| F28 | Enkripsi secret at-rest dengan Android Keystore (AES-256-GCM) + migrasi otomatis data lama | P0 | v0.6.0 |
| F29 | Integration test `HttpUrlConnectionGateway` dengan mock HTTP server lokal (JDK `HttpServer`) | P1 | v0.6.0 |

## 6. Kebutuhan non-fungsional
- Ukuran APK di bawah 200 KB (v0.1.0: 61 KB).
- Package ID: `com.icl.droidpostman`.
- Tanpa dependensi eksternal selain SDK Android.
- Data tersimpan lokal, tidak dikirim ke mana pun.
- Cleartext HTTP diizinkan agar server lokal bisa diuji.
- Signing menggunakan keystore JKS lokal (tidak di-commit).
- Versi & build number dikelola dari satu file `version.properties`.
- Timeout default 30 detik (dapat diubah per request).
- Respons dibatasi 5 MB di memori, maks. 10 redirect.

## 7. Arsitektur
Tiga lapisan:
- **domain**: model, interface repository & gateway (`HttpGateway`, `FileSource`, `CollectionCodec`), dan use case (`SendRequestUseCase`, `VariableResolver`, `RequestAssembler`, `JsonFormatter`, `CurlParser`, `CurlBuilder`, `ExportCurlUseCase`, `ImportCollectionUseCase`).
- **data**: `HttpUrlConnectionGateway` (multipart + manual redirect), `AndroidFileSource`, `PostmanCollectionCodec`, repository berbasis file JSON (`FileRepository<T>`).
- **presentation**: `MainActivity` (header app bar + navigasi bawah + SAF `FilePickerHost`), `RequestScreen`, `CollectionsScreen`, `HistoryScreen`, `EnvironmentScreen`, dan widget bersama (`Ui`, `Tabs`, `KeyValueEditor`, `JsonHighlighter`, `Dialogs`).

## 8. Alur utama
1. Pengguna mengisi request (atau mengimpor dari cURL / collection), lalu menekan Send.
2. `VariableResolver` mengganti `{{var}}` dari environment aktif (kecuali URI file multipart).
3. `RequestAssembler` menyusun URL final, header auth, form/multipart body, dan opsi timeout/redirect.
4. Gateway mengirim request, mengembalikan `ApiResponse`.
5. Request asli (sebelum variabel diganti) masuk history.
6. Response JSON diformat oleh `JsonFormatter` dan diberi warna oleh `JsonHighlighter`.

## 9. Kriteria penerimaan
- GET ke API publik/lokal menampilkan badge status 200 dan JSON rapi berwarna.
- POST JSON / Form tabel / Multipart file terkirim dengan header yang benar.
- Variabel `{{base_url}}` terganti sesuai environment aktif.
- Import/export Postman v2.1 dan cURL berjalan dua arah.
- APK v0.1.0 (`com.icl.droidpostman`) ter-build lewat `build.sh` dan lolos `apksigner verify` dengan sertifikat JKS.

# Panduan Penggunaan REST API CRUD (`restapi-lab`)

Panduan langkah demi langkah menguji seluruh operasi CRUD (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`), filter/paging, validasi error, dan autentikasi Bearer menggunakan **DroidPostman** maupun `curl`.

---

## 1. Menjalankan Server

```bash
cd examples/restapi-lab
npm install
npm run dev
```

Dua server akan berjalan:
- **REST API:** `http://localhost:3000`
- **Web UI (cek hasil di browser):** `http://localhost:5173`

> Saat database `data.db` masih kosong, server otomatis membuat **5 data task contoh**.

---

## 2. Setup Environment di DroidPostman (Disarankan)

1. Buka tab **Env** → tekan **+ New environment**.
2. Beri nama `Local`.
3. Tambahkan variabel:
   - Key: `base_url` | Value: `http://localhost:3000`
   - *(Opsional, untuk tes auth)* Key: `api_token` | Value: `secret` → tekan tombol **Txt** agar berubah jadi **Key** (tersamar).
4. Simpan, lalu ketuk baris `Local` hingga badge berubah menjadi **ACTIVE**.

Setelah aktif, kamu bisa memakai `{{base_url}}/api/tasks` di tab **Request**.

---

## 3. Struktur Data Task

| Field | Tipe | Wajib | Keterangan |
| --- | --- | --- | --- |
| `id` | integer | otomatis | ID unik (autoincrement) |
| `title` | string | ya (POST/PUT) | Maks. 120 karakter, tidak boleh kosong |
| `description` | string | tidak | Default `""`, maks. 2000 karakter |
| `status` | string | tidak | `todo` (default), `doing`, atau `done` |
| `priority` | integer | tidak | `1` (Low), `2` (Normal, default), `3` (High) |
| `sortOrder` | integer | tidak | Urutan list (≥ 0). Jika kosong saat POST, otomatis `MAX + 1` |
| `createdAt` | string | otomatis | ISO timestamp UTC |
| `updatedAt` | string | otomatis | ISO timestamp UTC |

Format response sukses:
- List: `{ "data": [...], "meta": { "total": 5, "limit": 20, "offset": 0 } }`
- Item: `{ "data": { ... } }`

Format response error (`400`, `401`, `404`, `500`):
```json
{
  "error": {
    "code": "validation_error",
    "message": "Invalid request",
    "details": { "title": "Must be a non-empty string" }
  }
}
```

---

## 4. Operasi CRUD Lengkap

Semua perintah `curl` di bawah bisa langsung ditempel ke tombol **Import cURL** di DroidPostman.

### 4.1 Health Check (`GET`)
Mengecek apakah server aktif dan apakah write auth sedang menyala.

- **Method:** `GET`
- **URL:** `{{base_url}}/api/health`
- **Expected:** `200 OK`

```bash
curl 'http://localhost:3000/api/health'
```

Contoh response:
```json
{
  "data": {
    "status": "ok",
    "time": "2026-12-25T05:54:05.675Z",
    "authRequiredForWrites": false
  }
}
```

---

### 4.2 List Tasks + Search, Filter & Paging (`GET`)
Mengambil daftar task (diurutkan dari ID terbaru).

- **Method:** `GET`
- **URL:** `{{base_url}}/api/tasks`
- **Query Params (opsional, tab `Params`):**
  - `q` — cari kata kunci di `title` atau `description`
  - `status` — filter `todo`, `doing`, atau `done`
  - `dir` — arah urutan `sortOrder`: `asc` (atas → bawah, default) atau `desc` (bawah → atas)
  - `limit` — jumlah item per halaman (`1`–`100`, default `20`)
  - `offset` — mulai dari index ke-N (default `0`)
- **Expected:** `200 OK`

```bash
curl 'http://localhost:3000/api/tasks?status=todo&limit=2&offset=0'
```

Mencari kata kunci:
```bash
curl 'http://localhost:3000/api/tasks?q=DroidPostman'
```

---

### 4.3 Detail Satu Task (`GET`)
- **Method:** `GET`
- **URL:** `{{base_url}}/api/tasks/1`
- **Expected:** `200 OK` (atau `404 Not Found` jika ID tidak ada)

```bash
curl 'http://localhost:3000/api/tasks/1'
```

Uji ID tidak ditemukan:
```bash
curl 'http://localhost:3000/api/tasks/99999'
```

---

### 4.4 Create Task (`POST`)
- **Method:** `POST`
- **URL:** `{{base_url}}/api/tasks`
- **Body:** pilih tab `Body` → `JSON`
- **Expected:** `201 Created` + header response `Location: /api/tasks/<id>`

```json
{
  "title": "Belajar REST API dengan DroidPostman",
  "description": "Uji POST JSON dan highlight",
  "status": "todo",
  "priority": 3
}
```

cURL siap import:
```bash
curl -X POST 'http://localhost:3000/api/tasks' \
  -H 'Content-Type: application/json' \
  -d '{"title":"Belajar REST API dengan DroidPostman","description":"Uji POST JSON dan highlight","status":"todo","priority":3}'
```

---

### 4.5 Uji Validasi Error (`POST` invalid → `400`)
Kirim payload tidak valid untuk melihat respons error per field:

```bash
curl -X POST 'http://localhost:3000/api/tasks' \
  -H 'Content-Type: application/json' \
  -d '{"title":"","status":"salah","priority":9}'
```

- **Expected:** `400 Bad Request` dengan `error.details.title`, `error.details.status`, dan `error.details.priority`.

---

### 4.6 Replace Penuh (`PUT`)
Mengganti seluruh field editable task. `title` wajib diisi; field lain yang tidak dikirim akan kembali ke default.

- **Method:** `PUT`
- **URL:** `{{base_url}}/api/tasks/1`
- **Body:** tab `Body` → `JSON`
- **Expected:** `200 OK`

```json
{
  "title": "Task 1 (diupdate via PUT)",
  "description": "Seluruh field diganti",
  "status": "doing",
  "priority": 2
}
```

cURL siap import:
```bash
curl -X PUT 'http://localhost:3000/api/tasks/1' \
  -H 'Content-Type: application/json' \
  -d '{"title":"Task 1 (diupdate via PUT)","description":"Seluruh field diganti","status":"doing","priority":2}'
```

---

### 4.7 Update Sebagian (`PATCH`)
Mengubah satu atau beberapa field saja tanpa menimpa field lainnya.

- **Method:** `PATCH`
- **URL:** `{{base_url}}/api/tasks/1`
- **Body:** tab `Body` → `JSON`
- **Expected:** `200 OK`

```json
{
  "status": "done"
}
```

cURL siap import:
```bash
curl -X PATCH 'http://localhost:3000/api/tasks/1' \
  -H 'Content-Type: application/json' \
  -d '{"status":"done"}'
```

---

### 4.8 Delete Task (`DELETE`)
Menghapus task berdasarkan ID.

- **Method:** `DELETE`
- **URL:** `{{base_url}}/api/tasks/1`
- **Expected:** `204 No Content` (body kosong)

```bash
curl -X DELETE 'http://localhost:3000/api/tasks/1'
```

Setelah dihapus, `GET /api/tasks/1` akan mengembalikan `404 Not Found`.

### 4.9 Hapus Banyak Task (`POST /api/tasks/bulk-delete`)
Menghapus beberapa task sekaligus dalam satu transaksi SQLite (1–100 ID unik).

```bash
curl -X POST 'http://localhost:3000/api/tasks/bulk-delete' \
  -H 'Content-Type: application/json' \
  -d '{"ids":[1,2]}'
```

- **Expected:** `200 OK` dengan `{ "data": { "deleted": 2 } }`.

---

## 5. Uji Autentikasi Bearer (Opsional)

Jalankan API dengan environment variable `API_TOKEN`:

```bash
API_TOKEN=secret npm run dev -w @restapi-lab/api
```

Perilaku:
- `GET /api/health` dan `GET /api/tasks` tetap bisa diakses tanpa token (`200`).
- `POST`, `PUT`, `PATCH`, `DELETE` **tanpa token** mengembalikan `401 Unauthorized`.
- Tambahkan di tab **Auth** DroidPostman → pilih **Bearer Token** → isi `{{api_token}}` (atau `secret`) → ulangi `POST`, harus `201 Created`.

```bash
curl -X POST 'http://localhost:3000/api/tasks' \
  -H 'Authorization: Bearer secret' \
  -H 'Content-Type: application/json' \
  -d '{"title":"Dengan Bearer token"}'
```

---

## 6. Cek Hasil di Browser & Tab Preview

- **Browser:** buka `http://localhost:5173/`, lalu tekan tombol **Refresh** setelah melakukan `POST`/`PUT`/`PATCH`/`DELETE` di DroidPostman.
- **Tab Preview DroidPostman:** coba `GET http://localhost:5173/` → buka tab **Preview** → aktifkan switch **Full** (setujui dialog konfirmasi) untuk melihat tampilan Bootstrap & Vite lengkap langsung di dalam aplikasi.

---

## 7. Ringkasan Status Code

| Status | Arti |
| --- | --- |
| `200 OK` | `GET`, `PUT`, `PATCH` berhasil |
| `201 Created` | `POST` berhasil membuat task baru |
| `204 No Content` | `DELETE` berhasil (tanpa body) |
| `400 Bad Request` | Payload JSON rusak atau validasi field gagal |
| `401 Unauthorized` | `API_TOKEN` aktif tetapi Bearer token hilang/salah |
| `404 Not Found` | Route atau ID task tidak ditemukan |
| `500 Internal Server Error` | Error tak terduga di server |

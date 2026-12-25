# REST API Lab

Monorepo kecil untuk menguji klien REST seperti DroidPostman. Berisi API CRUD (Hono + SQLite) dan frontend (Vite + Bootstrap 5). Versi: **0.1.0** (lihat [CHANGELOG.md](CHANGELOG.md)).

## Tech stack

| Bagian | Pilihan |
| --- | --- |
| Runtime | Node.js 26 (npm workspaces) |
| API | Hono 5, `@hono/node-server`, TypeScript |
| Database | SQLite lewat `node:sqlite` bawaan Node (tanpa library native) |
| Frontend | Vite 8, TypeScript, Bootstrap 5.3 (npm), Font Awesome 7.3.1 (CDN) |
| Test | `node:test` + `tsx` |

## Struktur

```
restapi-lab/
├── apps/
│   ├── api/src/
│   │   ├── domain/            # entity, interface repository, error
│   │   ├── application/       # TaskService, validasi input
│   │   ├── infrastructure/    # repository SQLite, seed
│   │   ├── interfaces/        # Hono app (route, error handler, auth)
│   │   └── main.ts            # composition root
│   └── web/src/
│       ├── api.ts             # klien fetch
│       ├── ui/                # list, form, toast, helper DOM
│       └── main.ts
└── package.json
```

Arah dependensi API: `interfaces` → `application` → `domain` ← `infrastructure`.

## Menjalankan

```bash
npm install
npm run dev        # API :3000 dan web :5173
npm test           # test API
npm run typecheck
npm run build
```

Environment API: `PORT` (3000), `DB_PATH` (`data.db`), `API_TOKEN` (kosong = tanpa auth). Jika `API_TOKEN` diisi, POST/PUT/PATCH/DELETE butuh header `Authorization: Bearer <token>`; GET tetap terbuka. Frontend memakai `VITE_API_TOKEN` untuk token itu.

Data contoh (5 task) dibuat otomatis saat database masih kosong.

## Endpoint

| Method | Path | Keterangan | Sukses |
| --- | --- | --- | --- |
| GET | `/api/health` | Cek server | 200 |
| GET | `/api/tasks?q=&status=&dir=&limit=&offset=` | Daftar, cari, filter, urut (`asc`/`desc` by `sortOrder`), paging (limit 1–100) | 200 |
| GET | `/api/tasks/:id` | Detail | 200 |
| POST | `/api/tasks` | Buat (`title` wajib; `sortOrder` opsional, auto-append) | 201 + `Location` |
| PUT | `/api/tasks/:id` | Ganti penuh (`title` wajib) | 200 |
| PATCH | `/api/tasks/:id` | Ubah sebagian (termasuk `sortOrder`) | 200 |
| DELETE | `/api/tasks/:id` | Hapus satu task | 204 |
| POST | `/api/tasks/bulk-delete` | Hapus banyak task (`{ "ids": [1, 2] }`) | 200 |

Body task: `title` (maks. 120), `description` (maks. 2000), `status` (`todo`, `doing`, `done`), `priority` (1–3), `sortOrder` (integer ≥ 0).

Bentuk respons: `{ "data": ..., "meta": { total, limit, offset } }`. Error: `{ "error": { "code", "message", "details" } }` dengan status 400, 401, 404, atau 500.

## Skenario uji di DroidPostman

Panduan lengkap langkah demi langkah (setup Environment, semua perintah `GET`/`POST`/`PUT`/`PATCH`/`DELETE` + cURL siap import, validasi `400`, dan Bearer auth) ada di [CRUD_GUIDE.md](CRUD_GUIDE.md).

Ringkasnya, karena aplikasi berjalan di HP yang sama, pakai `http://localhost:3000`.

1. GET `localhost:3000/api/tasks` lalu tambah param `status=todo` dan `limit=2`.
2. POST `/api/tasks`, body JSON `{"title":"Dari HP","priority":3}`, harus 201.
3. POST dengan `{"title":""}`, harus 400 dengan `details.title`.
4. PATCH `/api/tasks/1` dengan `{"status":"done"}`.
5. DELETE `/api/tasks/1`, harus 204 tanpa body.
6. Environment `base_url = http://localhost:3000`, lalu pakai `{{base_url}}/api/tasks`.
7. Jalankan API dengan `API_TOKEN=secret npm run dev -w @restapi-lab/api`, lalu uji tulis tanpa token (401) dan dengan Bearer `secret` (201).

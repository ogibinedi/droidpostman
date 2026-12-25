# Changelog

Format mengikuti [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/) dan [SemVer](https://semver.org/lang/id/).

## [Unreleased]

### Added
- Kolom `sort_order` / `sortOrder` di SQLite & API (termasuk migrasi otomatis untuk `data.db` lama), query param `dir=asc|desc`, dan endpoint `POST /api/tasks/bulk-delete`.
- Web UI: kolom nomor urut **`No`** (menggantikan tampilan ID database agar tetap rapi saat ada item dihapus), kolom **`Order`** dengan tombol naik/turun (`↑`/`↓`), dropdown arah urutan (**Top → Bottom** / **Bottom → Top**), input **`Order`** di form modal, checkbox **multiple delete** dengan bulk action bar, dan **custom modal konfirmasi Bootstrap 5** (menggantikan `window.confirm` bawaan browser).

## [0.1.0] - 2026-12-25

### Added
- Tombol refresh menampilkan ikon berputar dan toast saat dipencet.
- API CRUD `tasks` dengan Hono dan SQLite (`node:sqlite`), Clean Architecture (domain, application, infrastructure, interfaces).
- Pencarian, filter status, dan paging pada daftar task.
- Validasi input dengan pesan error per field, format error JSON seragam.
- Auth Bearer opsional untuk operasi tulis lewat `API_TOKEN`.
- Seed data contoh saat database kosong.
- Frontend Vite + TypeScript + Bootstrap 5.3, Font Awesome 7.3.1 via CDN: list, cari, filter, paging, form modal, tandai selesai, hapus, toast.
- Test API (`node:test`): CRUD, validasi, auth.

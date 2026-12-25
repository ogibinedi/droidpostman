# Changelog

Format mengikuti [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/) dan [SemVer](https://semver.org/lang/id/).

## [Unreleased]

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

# Workout & Running Tracker

Aplikasi **Workout & Running Tracker** adalah aplikasi kebugaran terpadu berbasis Android (Jetpack Compose) yang dirancang untuk memantau dua pilar aktivitas fisik utama: latihan beban (*strength training*) dan lari (*endurance running*).

Pengguna mencatat latihan beban per split (**Push**, **Pull**, **Leg**, **Core**) beserta set, repetisi, dan beban, menyimpan **Personal Best (PB)** tiap gerakan, serta mencatat PB lari untuk jarak **5K**, **10K**, **21K**, dan **42K** beserta *pace*-nya.

- **Pengembang:** Ilham Fadhilah (`20200140100`)
- **Mata kuliah:** Pengembangan Aplikasi Mobile 2026
- **Dosen pengampu:** Haris Setyawan, S.T., M.Eng.
- **Nama repo:** `0100_WorkoutRunningTracker`
- **Desain Figma:** https://www.figma.com/design/2hlye6yfWcwbaAC8pp1Fwq

## Struktur Proyek

```text
0100_WorkoutRunningTracker/
├── android/            Aplikasi Android (Jetpack Compose, MVVM, Navigation Compose, Retrofit)
├── backend/            REST API Node.js + Express + MySQL (JWT + Refresh Token)
└── docker-compose.yml  MySQL 8.4 untuk lingkungan pengembangan
```

## Cara Menjalankan

1. **Database + Backend API**
   ```bash
   docker compose up -d                  # MySQL 8.4 di port 3307, schema otomatis dibuat
   cd backend && cp .env.example .env && npm install && npm run seed && npm start
   ```
   Seed membuat 20 gerakan global dan akun admin demo: `admin@fitlog.app` / `admin12345`.
2. **Aplikasi Android**
   Buka folder `android/` di Android Studio lalu jalankan di emulator. Emulator mengakses API di `http://10.0.2.2:3100/`. Untuk perangkat fisik, ubah `ApiConfig.BASE_URL` pada `android/app/src/main/java/com/fitlog/app/data/Api.kt` ke IP komputer pada jaringan Wi-Fi yang sama.

## Pemetaan ke Pedoman Project Akhir

| Persyaratan | Implementasi |
|---|---|
| Authentication (login, register, JWT, Refresh Token) | `backend/src/routes/auth.js` (access token 15 menit, refresh token dirotasi & disimpan sebagai hash SHA-256). Di Android: `TokenAuthenticator` menukar refresh token otomatis saat 401. |
| Authorization (role) | Peran `user` dan `admin`. Menu dan layar **Pustaka Gerakan** hanya untuk `admin` (UI disembunyikan + guard di `AppNav.kt` + verifikasi peran di server). |
| Navigasi dan Routing | Hanya Navigation Compose (`ui/nav/AppNav.kt`), 1 `MainActivity`. |
| State Management | MVVM: setiap layar memiliki `ViewModel` + `StateFlow`; UI Compose hanya mengamati state. |
| ≥ 4 Entitas Data saling terhubung | 7 tabel (`users`, `refresh_tokens`, `exercises`, `workout_sessions`, `session_sets`, `personal_records`, `run_records`) terhubung foreign key (`ON DELETE CASCADE`). |
| ≥ 5 Fitur CRUDS penuh | Pustaka Gerakan, Sesi Latihan, Set per Sesi, Rekor Gerakan (PB), dan Rekor Lari (Create, Read, Update, Delete, Search). |
| REST API Integration + JSON | Retrofit + OkHttp + Gson ke backend Express sendiri. |
| Database (bukan Room) | MySQL 8.4 (tanpa Room). |
| File Storage | Ekspor/impor backup JSON (`filesDir/backups/`) dan foto profil (`filesDir/avatar.jpg`) pada `data/FileStorage.kt`. |
| UI/UX | Jetpack Compose murni, tema gelap dengan token warna sesuai desain Figma. |

## Status Fitur (update tiap minggu)

- [x] Minggu 1: setup proyek, tema, desain Figma
- [x] Minggu 2: skema MySQL, autentikasi API
- [x] Minggu 3: CRUDS backend
- [x] Minggu 4: data layer Android
- [x] Minggu 5: login dan register
- [x] Minggu 6: beranda, latihan, catat sesi
- [x] Minggu 7: rekor gerakan dan lari
- [x] Minggu 8: profil, admin, finalisasi

## Catatan

- Saat set baru melampaui PB, PB gerakan tersebut diperbarui otomatis oleh server (`bumpPersonalRecord`).
- PB lari dihitung dari waktu tercepat per jarak (`GET /runs/best`) beserta *pace* otomatis per km.
- Cleartext HTTP hanya diizinkan pada lingkungan pengembangan (`network_security_config.xml`).

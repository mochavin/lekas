# Lekas

Aplikasi to-do Android yang minimalis. Tambah tugas dengan bahasa semi-natural (Inggris & Indonesia), lihat di widget home screen, dan dapat pengingat tepat waktu.

## Fitur

- **Tambah cepat dengan bahasa natural.** Kata kunci tanggal/jam disorot langsung saat diketik.

  | Ketik | Hasil |
  |---|---|
  | `beli susu tom` / `besok` | besok |
  | `rapat tod 15:00` / `hari ini jam 3 sore` | hari ini 15:00 |
  | `bayar listrik fri` / `jumat 19.00` | Jumat terdekat |
  | `demo next fri` / `jumat depan` | Jumat minggu depan |
  | `laporan 25/12`, `25 des`, `dec 25` | tanggal itu |
  | `cek email in 2d`, `telpon in 2h`, `3 jam lagi` | relatif dari sekarang |
  | `gym every mon 6:30`, `setiap hari`, `tiap hari kerja` | tugas berulang |
  | `lusa`, `minggu depan`, `next week` | lusa / Senin depan |

- **Tampilan:** Hari ini (termasuk yang terlambat), Akan datang (per hari), Inbox (tanpa tanggal), Selesai (riwayat).
- **Geser** ke kanan = pindah ke besok, ke kiri = hapus. Semua aksi bisa **Urungkan**.
- **Widget home screen**: ketuk judul untuk ganti tampilan, centang langsung, tombol + membuka tambah cepat tanpa masuk aplikasi.
- **Pengingat** per tugas (tepat waktu s/d 1 hari sebelum) dengan tombol *Selesai* / *Tunda 10 mnt*, plus **ringkasan pagi**.
- **Riwayat selesai** tidak dihapus otomatis (bisa diatur 7 hari s/d 1 tahun).
- **Tema** terang/gelap/ikut sistem dan **warna aksen** yang bisa dipilih di Pengaturan.

## Mengganti / menambah warna aksen

Semua warna aksen ada di satu file: [`AccentColor.kt`](app/src/main/java/app/lekas/ui/theme/AccentColor.kt).
Setiap warna punya nilai untuk tema terang dan gelap. Tambah satu baris di sana dan warna itu otomatis muncul di Pengaturan, aplikasi, dan widget.

## Build

Setiap push ke `main` di-build oleh GitHub Actions (unit test + APK release). APK bisa diunduh dari tab **Actions → run terbaru → Artifacts**. Push tag `v*` (mis. `v0.1.0`) juga membuat **Release** berisi APK.

APK ditandatangani dengan kunci yang disimpan di secrets `KEYSTORE_BASE64` / `KEYSTORE_PASSWORD`, jadi versi baru bisa langsung di-install menimpa versi lama.

Build lokal (butuh JDK 17 dan Android SDK):

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Struktur

```
app/src/main/java/app/lekas/
  data/        Room (Task, DAO), repository + undo, pengaturan (DataStore)
  domain/      QuickParser (bahasa natural), pengulangan, format tanggal, pengelompokan daftar
  ui/          Compose: layar utama, tambah cepat, edit, pengaturan, tema
  reminders/   Alarm pengingat, notifikasi, ringkasan pagi
  widget/      Widget home screen (Glance)
design/        Mockup HTML interaktif
```

Minimum Android 12 (API 31).

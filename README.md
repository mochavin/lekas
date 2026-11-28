# Lekas

Aplikasi to-do Android yang minimalis. Tambah tugas dengan bahasa semi-natural (Inggris & Indonesia), lihat di widget home screen, dan dapat pengingat tepat waktu.

<p align="center">
  <img src="docs/media/demo.gif" width="300" alt="Demo: tambah tugas dengan bahasa natural, centang, pindah tampilan, ganti aksen">
</p>

<p align="center"><a href="docs/media/demo.mp4">Video lengkap (MP4)</a></p>

## Tampilan

Semua gambar di bawah adalah screenshot asli dari build debug yang dijalankan di emulator Android 14 (Pixel 6) oleh GitHub Actions ([`screenshots.yml`](.github/workflows/screenshots.yml), skrip [`scripts/screenshots.py`](scripts/screenshots.py)). Tugas diketik lewat kolom tambah cepat, sama seperti pengguna biasa.

| Hari ini | Akan datang | Tambah cepat |
|:---:|:---:|:---:|
| <img src="docs/media/01-today.png" width="250"> | <img src="docs/media/02-upcoming.png" width="250"> | <img src="docs/media/03-quick-add.png" width="250"> |
| Tugas hari ini, berulang (⟲) dan terlambat (merah) | Dikelompokkan per hari | `fri` dan `19:00` disorot dan langsung dikenali |

| Edit tugas | Inbox | Selesai |
|:---:|:---:|:---:|
| <img src="docs/media/04-edit.png" width="250"> | <img src="docs/media/05-inbox.png" width="250"> | <img src="docs/media/07-done.png" width="250"> |
| Tanggal cepat, jam, ulang, pengingat | Tugas tanpa tanggal | Riwayat tidak dihapus otomatis |

| Widget | Edit dari widget | Pengaturan | Mode gelap |
|:---:|:---:|:---:|:---:|
| <img src="docs/media/09-widget.png" width="190"> | <img src="docs/media/10-widget-edit.png" width="190"> | <img src="docs/media/06-settings.png" width="190"> | <img src="docs/media/08-dark.png" width="190"> |
| Ketuk judul untuk ganti tampilan | Langsung di home screen | Tema, ukuran teks, aksen, bahasa | Ikut sistem |

Untuk memperbarui gambar: **Actions → Screenshots → Run workflow**, lalu unduh artifact `media` ke `docs/media/`.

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

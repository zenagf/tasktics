# Projek Ambabo

Ambabo adalah game JavaFX semi-idle. Centang tugas yang sudah selesai untuk mendapat stok, lalu bangun pertahanan sebelum memulai wave. Menara dan progres tersimpan untuk battle berikutnya.

## Jalankan di Windows

Gunakan PowerShell dan JDK 25. Launcher mengunduh modul JavaFX saat pertama kali dijalankan.

    ./asset-pipeline/test_app/Run-TestApp.ps1
    ./asset-pipeline/test_app/Run-TestApp.ps1 -VerifyGame

Pilih **Wilayah baru** untuk mulai. **Lanjutkan** memuat simpanan sebelumnya. Launcher juga menerima opsi **-Inspect** untuk asset inspector dan **-Verify** untuk pemeriksaan combat serta aset lama.

## Build alpha Windows

Jalankan perintah ini dari folder proyek untuk membuat paket Windows x64 yang menyertakan Java runtime:

    ./asset-pipeline/test_app/Build-Windows.ps1

File ZIP dibuat di `dist/`. Jalankan **Projek Ambabo.exe** setelah mengekstraknya. Build membutuhkan JDK 25 dan koneksi internet untuk mengambil JavaFX saat pertama kali dibuat.

## Simpanan

Aplikasi menyimpan progres di folder `.ambabo` dalam direktori home pengguna. Jika ditutup saat battle, **Lanjutkan** kembali ke persiapan wave yang sama. Simpanan yang rusak disalin sebelum wilayah baru dibuat.

- [GDD](docs/GDD.md)
- [Matriks fitur dan pengujian](docs/traceability.md)
- [Pipeline sprite](asset-pipeline/README.md)
- [Materi PBO](materi-kelas/README.md)

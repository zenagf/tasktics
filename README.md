# Tasktics

Tasktics adalah game JavaFX semi-idle. Centang tugas yang sudah selesai untuk mendapat stok, lalu bangun pertahanan sebelum memulai wave. Menara dan progres tersimpan untuk battle berikutnya.

## Jalankan di Windows

Gunakan PowerShell dan JDK 25. Launcher mengunduh modul JavaFX pada pemakaian pertama.

    ./asset-pipeline/test_app/Run-TestApp.ps1
    ./asset-pipeline/test_app/Run-TestApp.ps1 -VerifyGame

Pilih **Wilayah baru** untuk mulai. **Lanjutkan** memuat simpanan sebelumnya. Launcher juga menerima opsi **-Inspect** untuk asset inspector dan **-Verify** untuk pemeriksaan combat serta aset lama.

## Build rilis Windows

Butuh JDK 25 dan [Inno Setup 6](https://jrsoftware.org/isinfo.php). Compiler C# bawaan Windows dipakai untuk versi portable.

    ./asset-pipeline/test_app/Build-Windows.ps1

Hasilnya ada di `dist/`:

- `Tasktics-<versi>-alpha-setup.exe` memasang game untuk pengguna saat ini tanpa hak admin.
- `Tasktics-<versi>-alpha-portable.exe` langsung jalan. Pembukaan pertama mengekstrak game ke `%LOCALAPPDATA%\Tasktics`.

Versi diatur lewat `-AppVersion`, misalnya `-AppVersion 0.1.2`. Builder menjalankan pemeriksaan game sebelum dan sesudah dikemas.

## Simpanan

Aplikasi menyimpan progres di `~/.tasktics/territory.properties`. Jika file itu belum ada, **Lanjutkan** memuat progres dari `~/.ambabo/territory.properties`. Perubahan berikutnya disimpan ke folder `.tasktics`.

Jika aplikasi ditutup saat battle, **Lanjutkan** kembali ke persiapan wave yang sama. Simpanan yang rusak disalin sebelum wilayah baru dibuat.

- [GDD](docs/GDD.md)
- [Matriks fitur dan pengujian](docs/traceability.md)
- [Pipeline sprite](asset-pipeline/README.md)
- [Materi PBO](materi-kelas/README.md)

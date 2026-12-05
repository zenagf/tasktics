# Tasktics

Tasktics adalah game JavaFX semi-idle. Centang tugas yang sudah selesai untuk mendapat stok, lalu bangun pertahanan sebelum memulai wave. Menara dan progres tersimpan untuk battle berikutnya.

## Jalankan di Windows

Butuh JDK 25. Klik dua kali `Run-Tasktics.bat`, atau jalankan dari terminal:

    .\Run-Tasktics.bat
    .\Run-Tasktics.bat -VerifyGame

Launcher mengunduh modul JavaFX pada pemakaian pertama. File `.bat` memanggil `Run-Tasktics.ps1`, jadi tidak terhalang aturan skrip PowerShell.

Pilih **Wilayah baru** untuk mulai. **Lanjutkan** memuat simpanan sebelumnya. Launcher juga menerima opsi **-Inspect** untuk asset inspector dan **-Verify** untuk pemeriksaan combat serta aset lama.

## Struktur kode

Semua kelas ada di package `tasktics`.

| Folder | Isi |
| --- | --- |
| `src/main/java/tasktics` | Kode game. `TaskticsApp` titik masuk, `TaskticsView` dan `Board` tampilan, `Game` dan `WaveManager` battle, `Task` dan `TaskManager` to-do list, `SaveManager` simpanan. |
| `src/main/resources` | CSS, tabel sprite, sprite game, dan lisensi aset Kenney serta Quaternius. Sprite dirender dari model 3D dengan pipeline Blender di branch `archive/asset-pipeline`. |
| `src/check/java/tasktics` | Pemeriksaan otomatis yang dijalankan `-Verify` dan `-VerifyGame`. Ikut dikemas agar exe bisa diuji. |
| `packaging` | Skrip installer dan launcher portable. |

Hasil compile dan cache JavaFX masuk ke `build/`.

## Build rilis Windows

Butuh JDK 25 dan [Inno Setup 6](https://jrsoftware.org/isinfo.php). Compiler C# bawaan Windows dipakai untuk versi portable.

    .\Build-Windows.bat

Hasilnya ada di `dist/`:

- `Tasktics-<versi>-alpha-setup.exe` memasang game untuk pengguna saat ini tanpa hak admin.
- `Tasktics-<versi>-alpha-portable.exe` langsung jalan. Pembukaan pertama mengekstrak game ke `%LOCALAPPDATA%\Tasktics`.

Versi diatur lewat `-AppVersion`, misalnya `-AppVersion 0.1.2`. Builder menjalankan pemeriksaan game sebelum dan sesudah dikemas.

## Simpanan

Aplikasi menyimpan progres di `~/.tasktics/territory.properties`. Jika file itu belum ada, **Lanjutkan** memuat progres dari `~/.ambabo/territory.properties`. Perubahan berikutnya disimpan ke folder `.tasktics`.

Jika aplikasi ditutup saat battle, **Lanjutkan** kembali ke persiapan wave yang sama. Simpanan yang rusak disalin sebelum wilayah baru dibuat.

- [GDD](docs/GDD.md)
- [Matriks fitur dan pengujian](docs/traceability.md)

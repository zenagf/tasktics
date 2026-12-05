# GDD Tasktics

Tasktics adalah game tower defense semi-idle untuk proyek Java OOP. Pemain menyelesaikan tugas nyata, menandainya selesai, lalu memakai hadiahnya untuk mempertahankan satu peta.

## Asal rancangan

| Sumber | Isi |
| --- | --- |
| Diagram GDD awal, hlm. 1 | Checklist vertikal dengan kategori Clean, Assignment, dan Pribadi. Centang menambah stok. Target tugas berupa saran. Peta melebar ketika wave dimulai. Musuh yang sampai ke base memicu lima soal matematika. Base digambarkan sebagai candi. |
| PoC di tempSprint | Sudah ada sprite, jalur prosedural, penempatan, combat otomatis, pengingat sebelum wave, dan kuis. Riwayat dan stok hilang ketika aplikasi ditutup. Main ulang mengisi ulang stok dari checklist. Wave berhenti di tiga. |
| MVP ini | Tugas, hadiah, tower, dan wave disimpan lokal. Peta persiapan menjadi layar utama wilayah. Battle bisa diulang tanpa mengisi kembali hadiah. |

## Aturan permainan

1. Buat tugas dengan nama dan kategori. Deskripsi, kriteria selesai, tanggal, dan jam tenggat tersedia. Jam menggunakan zona waktu perangkat. Pemain melaporkan penyelesaian sendiri.
2. Selesai memberi satu stok sesuai kategori. Stok hanya diberikan jika tugas sudah tercatat minimal sepuluh menit sebelum dicentang, dan paling banyak lima stok per hari. Stok yang sudah dipakai tetap menghabiskan jatah hari itu walau tugasnya dibuka lagi atau dihapus. Target lima dihitung dari tanggal penyelesaian hari ini. Hadiah tersedia selama tugas masih selesai dan belum dibelanjakan. Koreksi setelah habis dipakai boleh dilakukan. Status sudah dipakai tetap melekat pada ID tugas, termasuk setelah ganti kategori atau memulai ulang wave.
3. Kebersihan memberi ranjau sekali pakai di jalan. Tugas kuliah membangun tower multisasaran. Pribadi membangun tower yang mengikuti satu target sampai mati atau keluar dari jangkauan. Tower permanen bisa dipindah gratis antar-slot kosong. Upgrade memakai stok kategori tower, dengan level maksimum 3 dan biaya sebesar level saat ini. Satu tower Pribadi level 1 tersedia gratis saat mulai wilayah.
4. Pemain bisa memilih Ganti peta saat persiapan. Menara pindah ke slot yang setara dan ranjau ke titik jalan kosong. Wave, tugas, stok, dan level menara tetap terbawa. Wave dimulai atas pilihan pemain. Wave 1 datang dari kiri, wave 2 dari kanan, lalu musuh memakai kedua sisi. Jumlah, interval spawn, HP, dan campuran musuh ditentukan oleh WaveManager dengan batas agar pertarungan tetap singkat. Combat berjalan otomatis. Perubahan pertahanan dilakukan saat persiapan. Tugas yang lewat tenggat dan belum selesai ikut masuk wave berikutnya sebagai musuh kuat bernama tugas itu, paling banyak tiga. Menyelesaikan tugasnya sebelum wave dimulai menghapus musuh itu.
5. Musuh pertama yang mencapai base memicu pertahanan darurat. Permainan berhenti selama lima soal. Minimal tiga benar menghalau musuh itu. Jika gagal, base kehilangan dua HP. Musuh berikutnya langsung mengurangi satu HP per musuh.
6. Menang membuka wave berikutnya. Kalah mengulang wave yang sama. Keduanya mempertahankan task, tower, dan stok. Ranjau yang sudah meledak hilang saat hasil battle dicatat. Base mulai lagi dengan enam HP.
7. Aplikasi menyimpan perubahan persiapan dan hasil battle. Menutup aplikasi di tengah battle kembali ke checkpoint persiapan yang sama. Progres tidak berubah selama aplikasi tertutup. Simpanan yang gagal dibaca disalin sebelum pemain memilih wilayah baru.

## Layar

Beranda membuka peta persiapan saat pemain memilih Wilayah baru atau Lanjutkan. Progres tugas, arah masuk, dan tombol Mulai wave berada di atas peta. Stok serta navigasi berada di bawah peta. Tugas, Riwayat, Panduan, dan Menara tampil sebagai panel di atas peta. Tema Sunlit Tabletop dipakai di seluruh layar. Selama pertempuran, peta melebar dengan HUD wave, HP, Tugas, dan Jeda. Membuka Tugas menjeda wave. Centang tugas untuk langsung menyimpan progres dan mendapat stok yang bisa dipakai saat persiapan berikutnya, termasuk saat mengulang wave. Kuis dan hasil tampil sebagai dialog. Kontrol memakai teks dan sprite yang sudah ada. Sprite base yang ada dipakai sementara sampai ada model candi yang sesuai.

## Keputusan terbuka

Balancing wave panjang dan biaya upgrade masih perlu playtest. Peta memakai empat slot tower yang sudah divalidasi pipeline. MVP menyimpan satu wilayah dan tidak memiliki sinkronisasi lintas perangkat.

# Matriks fitur Tasktics

| Kebutuhan | Implementasi | Pemeriksaan |
| --- | --- | --- |
| Daftar tugas, kriteria, tenggat, dan riwayat | ID UUID, penyunting tugas, koreksi, konfirmasi hapus, riwayat per tanggal | TaskticsCheck menjalankan form, navigasi, dan koreksi. CampaignCheck memeriksa detail setelah reload. |
| Target harian opsional | Hitungan berdasarkan tanggal lokal penyelesaian. Tombol Mulai wave tetap tersedia. | CampaignCheck membedakan hari ini dari kemarin. TaskticsCheck menguji pengingat dan Langsung main. |
| Satu hadiah per tugas | Inventory memakai stok dari tugas selesai yang belum dibelanjakan. Status belanja bertahan saat koreksi, ubah kategori, retry, dan restart. | CampaignCheck menguji koreksi, ganti kategori, dan reload. TaskticsCheck menguji kontrol setelah retry. |
| Stok tidak bisa dicentang asal | Tugas baru memberi stok setelah berumur 10 menit. Maksimal 5 stok per hari. Membuka kembali tugas yang belum dibelanjakan mengembalikan jatahnya. | CampaignCheck menguji jeda, batas harian, dan simpanan lama. TaskticsCheck menguji pesan Terlalu cepat. |
| Tugas telat ikut menyerang | Tugas lewat tenggat yang belum selesai menjadi musuh bernama di wave berikutnya, maksimal 3. Menyelesaikannya sebelum wave menghapus musuh itu. | CampaignCheck memeriksa urutan, batas, dan HP musuh telat. |
| Tiga tipe pertahanan | Slot rumput untuk dua menara, ranjau di jalan. Menara tunggal mempertahankan target. | CampaignCheck menolak lokasi ilegal dan bentrok. TaskticsCheck menempatkan ranjau dan menara. CombatCheck memeriksa slot serta proyektil pipeline. |
| Persiapan dan pembangunan wilayah | Menara starter gratis, pindah ke slot kosong, dan upgrade memakai stok sesuai kategori | CampaignCheck dan TaskticsCheck mencoba perpindahan serta upgrade. |
| Progression berkelanjutan | WaveManager menentukan jumlah, interval, rute, campuran, dan HP musuh. Menang membuka wave berikutnya. | CampaignCheck menyelesaikan empat wave dan memuat wave 5 dari simpanan. |
| Kuis pertahanan darurat | Lima soal, ambang 3 benar, satu sesi per wave, jeda combat | TaskticsCheck menjawab kelima soal. CampaignCheck memeriksa bahwa kebocoran lanjutan mengurangi HP. |
| Menang, kalah, dan checkpoint | SaveManager menyimpan perubahan persiapan serta hasil. Kalah mempertahankan daftar, stok, menara, dan nomor wave. | TaskticsCheck mencoba kalah, retry, lalu menang. CampaignCheck memeriksa berkas korup dan salinannya. |
| Tugas saat wave | Panel Tugas menjeda wave dan langsung menyimpan penyelesaian tugas. Stok tersedia saat persiapan berikutnya. | TaskticsCheck memeriksa posisi musuh, HP, simpanan tugas, dan stok saat retry. |
| GUI dan ukuran jendela | Kontrol JavaFX, panel persiapan terpisah dari tugas, peta memenuhi area battle | TaskticsCheck menjalankan navigasi dan menghasilkan screenshot, termasuk ukuran minimum. |
| Aset dan proyeksi | Sprite serta Canvas lama dipakai kembali. Base masih memakai aset sementara. | CombatCheck memeriksa pemetaan, slot, combat, dan reset asset inspector. |

## Tangkapan layar

- [Beranda](screenshots/01-beranda.png)
- [Tugas](screenshots/02-tugas.png)
- [Persiapan](screenshots/03-persiapan.png)
- [Battle](screenshots/04-battle.png)
- [Kuis](screenshots/05-kuis.png)
- [Hasil](screenshots/06-hasil.png)
- [Riwayat](screenshots/07-riwayat.png)
- [Persiapan di layar kecil](screenshots/09-persiapan-kecil.png)
- [Pengingat tugas telat](screenshots/12-pengingat-telat.png)
- [Musuh dari tugas telat](screenshots/13-musuh-telat.png)

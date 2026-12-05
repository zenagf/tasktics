package tasktics;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

final class Terrain {
    static final int TEPI = 256;

    static Image build(Road peta, Sprites kumpulanAset) {
        double lebarPetak = Road.PIKSEL_TIMUR;
        double tinggiPetak = Road.PIKSEL_SELATAN;
        double atapRumput = Road.TINGGI_RUMPUT * Road.PIKSEL_TINGGI;
        Canvas kanvas = new Canvas((Road.JUMLAH_KOLOM - 1) * lebarPetak + 2 * TEPI,
            Math.ceil((Road.JUMLAH_BARIS - 1) * tinggiPetak) + 2 * TEPI);
        GraphicsContext konteksGambar = kanvas.getGraphicsContext2D();

        for (int baris = 0; baris < Road.JUMLAH_BARIS; baris++) {
            for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                Sprites.Sprite gambar = kumpulanAset.get(peta.tile(kolom, baris));
                WritableImage petak = new WritableImage(gambar.pixels().getPixelReader(),
                    (int) gambar.pixels().getWidth(), (int) gambar.pixels().getHeight());
                int kiri = (int) Math.round(gambar.anchorX() - lebarPetak / 2);
                int kanan = (int) Math.round(gambar.anchorX() + lebarPetak / 2);
                int atas = (int) Math.round(gambar.anchorY() - tinggiPetak / 2 - atapRumput);
                int bawah = (int) Math.round(gambar.anchorY() + tinggiPetak / 2);

                // Tutup tepi transparan hanya di sisi yang bertemu petak lain.
                if (baris > 0) {
                    seal(petak, kiri + 2, atas - 2, kanan - 2, atas + (int) Math.ceil(atapRumput) + 2);
                }
                if (kolom > 0) {
                    seal(petak, kiri - 2, atas, kiri + 2, bawah - 1);
                }
                if (kolom + 1 < Road.JUMLAH_KOLOM) {
                    seal(petak, kanan - 2, atas, kanan + 2, bawah - 1);
                }
                konteksGambar.drawImage(petak, TEPI + Math.round(kolom * lebarPetak) - gambar.anchorX(),
                    TEPI + Math.round(baris * tinggiPetak) - gambar.anchorY());
            }
        }

        SnapshotParameters pengaturan = new SnapshotParameters();
        pengaturan.setFill(Color.TRANSPARENT);
        WritableImage medan = kanvas.snapshot(pengaturan, null);
        seal(medan, (int) Math.ceil(TEPI - lebarPetak / 2) + 1,
            (int) Math.ceil(TEPI - tinggiPetak / 2 - atapRumput) + 1,
            (int) Math.floor(TEPI + (Road.JUMLAH_KOLOM - 0.5) * lebarPetak) - 1,
            (int) Math.floor(TEPI + (Road.JUMLAH_BARIS - 0.5) * tinggiPetak) - 1);
        return medan;
    }

    private static void seal(WritableImage gambar, int kiri, int atas, int kanan, int bawah) {
        PixelReader pembaca = gambar.getPixelReader();
        PixelWriter penulis = gambar.getPixelWriter();
        for (int y = atas; y < bawah; y++) {
            for (int x = kiri; x < kanan; x++) {
                Color warna = pembaca.getColor(x, y);
                if (warna.getOpacity() > 0 && warna.getOpacity() < 1) {
                    penulis.setColor(x, y, Color.color(warna.getRed(), warna.getGreen(), warna.getBlue()));
                }
            }
        }
    }
}

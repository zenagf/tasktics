package tasktics;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

final class Sprites {
    private final HashMap<String, Sprite> daftarGambar = new HashMap<>();

    Sprites(File folderAset, File tabel) throws IOException {
        BufferedReader pembaca = new BufferedReader(new FileReader(tabel));
        try {
            String baris;
            while ((baris = pembaca.readLine()) != null) {
                if (!baris.isEmpty() && !baris.startsWith("#")) {
                    String[] dataBaris = baris.split("\\|");
                    daftarGambar.put(dataBaris[0], new Sprite(new File(folderAset, dataBaris[1]), dataBaris));
                }
            }
        } finally {
            pembaca.close();
        }
    }

    Sprite get(String kunci) {
        Sprite gambar = daftarGambar.get(kunci);
        if (gambar == null) {
            throw new IllegalArgumentException("Missing sprite: " + kunci);
        }
        return gambar;
    }

    Sprite animation(String musuh, String aksi, String arah) {
        return get(musuh + "/" + aksi + "/" + arah);
    }

    static Image open(File berkas) {
        Image gambarPng = new Image(berkas.toURI().toString());
        if (gambarPng.isError()) {
            throw new IllegalArgumentException("Cannot open " + berkas, gambarPng.getException());
        }
        return gambarPng;
    }

    static final class Sprite {
        private final Image gambarPng;
        private final int patokanX;
        private final int patokanY;
        private final int lebar;
        private final int tinggi;
        private final int jumlahKolom;
        private final int jumlahFrame;
        private final double waktuPerFrame;
        private final double tengahX;
        private final double tengahY;
        private final int batasAtasGambar;

        Sprite(File berkas, String[] dataBaris) {
            patokanX = Integer.parseInt(dataBaris[2]);
            patokanY = Integer.parseInt(dataBaris[3]);
            lebar = Integer.parseInt(dataBaris[4]);
            tinggi = Integer.parseInt(dataBaris[5]);
            jumlahKolom = Integer.parseInt(dataBaris[6]);
            jumlahFrame = Integer.parseInt(dataBaris[7]);
            waktuPerFrame = Double.parseDouble(dataBaris[8]);
            tengahX = Double.parseDouble(dataBaris[9]);
            tengahY = Double.parseDouble(dataBaris[10]);
            batasAtasGambar = Integer.parseInt(dataBaris[11]);
            gambarPng = open(berkas);
        }

        int frameCount() { return jumlahFrame; }
        Image pixels() { return gambarPng; }
        int anchorX() { return patokanX; }
        int anchorY() { return patokanY; }
        double duration() { return jumlahFrame * waktuPerFrame; }
        int topFromAnchor() { return batasAtasGambar - patokanY; }

        int frameAt(double waktu, boolean berulang) {
            int indeks = (int) (waktu / waktuPerFrame);
            return berulang ? indeks % jumlahFrame : Math.min(indeks, jumlahFrame - 1);
        }

        void draw(GraphicsContext konteksGambar, double x, double y, int nomorFrame) {
            int sumberX = nomorFrame % jumlahKolom * lebar;
            int sumberY = nomorFrame / jumlahKolom * tinggi;
            konteksGambar.drawImage(gambarPng, sumberX, sumberY, lebar, tinggi, x - patokanX, y - patokanY, lebar, tinggi);
        }

        void drawFlying(GraphicsContext konteksGambar, double x, double y, double sudut) {
            konteksGambar.save();
            konteksGambar.translate(x, y);
            konteksGambar.rotate(sudut);
            konteksGambar.drawImage(gambarPng, -tengahX, -tengahY);
            konteksGambar.restore();
        }
    }
}

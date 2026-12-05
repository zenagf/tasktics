package tasktics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

final class Board extends Canvas {
    private static final double SETENGAH_LEBAR_SLOT = 45;
    private static final double SETENGAH_TINGGI_SLOT = 17;
    private final Sprites kumpulanAset;
    private final ArrayList<DrawItem> hiasan = new ArrayList<>();
    private Road peta;
    private Placement penempatan;
    private Image medan;
    private double skala = 1;
    private double awalX;
    private double awalY;
    private int indeksSlot;
    private List<Game.Site> targets = List.of();
    private Game.Defense defense;
    private int targetIndex;
    private Game.Site hovered;

    Board(Sprites kumpulanAset) {
        this.kumpulanAset = kumpulanAset;
        setAccessibleText("Peta Tasktics. Pilih slot dengan tombol arah, lalu tekan Enter untuk pasang tower.");
        setFocusTraversable(true);
    }

    void setMap(Game permainan) {
        peta = permainan.road();
        setTargets(null, List.of());
        penempatan = permainan.placement();
        medan = Terrain.build(peta, kumpulanAset);
        indeksSlot = 0;
        hiasan.clear();
        for (int baris = 0; baris < Road.JUMLAH_BARIS; baris++) {
            for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                String kode = penempatan.decoration(kolom, baris);
                if (kode != null) {
                    hiasan.add(new DrawItem(kumpulanAset.get(kode), kolom, baris, Road.TINGGI_RUMPUT, 0, null));
                }
            }
        }
        hiasan.add(new DrawItem(kumpulanAset.get("tower_square_build_e"),
            peta.baseColumn(), Road.BARIS_BASE, Road.TINGGI_JALUR, 0, null));
    }

    Point2D slotCenter(Placement.Slot slot) {
        return mapPoint(slot.posisiKolom, slot.posisiBaris, Road.TINGGI_RUMPUT);
    }

    Point2D mapPoint(double kolom, double baris, double tinggi) {
        return new Point2D(awalX + Road.screenX(kolom) * skala,
            awalY + Road.screenY(baris, tinggi) * skala);
    }

    Placement.Slot slotAt(double x, double y) {
        for (int indeks = 0; indeks < penempatan.slotCount(); indeks++) {
            Placement.Slot slot = penempatan.slot(indeks);
            Point2D tengah = slotCenter(slot);
            if (Math.abs(x - tengah.getX()) <= SETENGAH_LEBAR_SLOT * skala
                    && Math.abs(y - tengah.getY()) <= SETENGAH_TINGGI_SLOT * skala) {
                return slot;
            }
        }
        return null;
    }

    Placement.Slot selectedSlot() {
        return penempatan.slotCount() == 0 ? null : penempatan.slot(indeksSlot);
    }

    void moveSlot(int arah) {
        int jumlah = penempatan.slotCount();
        for (int langkah = 0; langkah < jumlah; langkah++) {
            indeksSlot = (indeksSlot + arah + jumlah) % jumlah;
            if (!selectedSlot().isOccupied()) {
                return;
            }
        }
    }

    void setTargets(Game.Defense selected, List<Game.Site> sites) {
        if (defense != selected || !targets.equals(sites)) {
            targetIndex = 0;
            hovered = null;
        }
        defense = selected;
        targets = sites;
    }

    Game.Site targetAt(double x, double y) {
        for (Game.Site site : targets) {
            Point2D center = siteCenter(site);
            if (Math.abs(x - center.getX()) <= 46 * skala && Math.abs(y - center.getY()) <= 27 * skala) {
                return site;
            }
        }
        return null;
    }

    Point2D siteCenter(Game.Site site) {
        double height = defense == Game.Defense.CLEAN ? peta.height(site.x(), site.y()) : Road.TINGGI_RUMPUT;
        return mapPoint(site.x(), site.y(), height);
    }

    void hover(Game.Site site) { hovered = site; }

    void moveTarget(int direction) {
        if (!targets.isEmpty()) {
            targetIndex = Math.floorMod(targetIndex + direction, targets.size());
        }
    }

    Game.Site selectedTarget() { return targets.isEmpty() ? null : targets.get(targetIndex); }

    void drawGame(Game game, boolean battle) {
        draw(game, true, -1, null, 0, false, true, battle);
    }

    void draw(Game permainan, boolean ikutJalur, int pilihan, Sprites.Sprite gambarAnimasi, int nomorFrame,
              boolean tampilkanPatokan) {
        draw(permainan, ikutJalur, pilihan, gambarAnimasi, nomorFrame, tampilkanPatokan, false, false);
    }

    private void draw(Game permainan, boolean ikutJalur, int pilihan, Sprites.Sprite gambarAnimasi, int nomorFrame, boolean tampilkanPatokan, boolean gameView, boolean battle) {
        double lebar = getWidth();
        double tinggi = getHeight();
        if (lebar < 100 || tinggi < 100) {
            return;
        }
        GraphicsContext konteksGambar = getGraphicsContext2D();
        if (gameView) {
            konteksGambar.clearRect(0, 0, lebar, tinggi);
        } else {
            konteksGambar.setFill(Color.web("#e5e8df"));
            konteksGambar.fillRect(0, 0, lebar, tinggi);
        }
        // Ruang vertikal mencakup tower di baris teratas dan label di bawah base.
        double batasAtas = -161;
        double batasBawah = Road.screenY(Road.BARIS_BASE + 0.55, 0) + 25;
        double ruangVertikal = tinggi - 34;
        skala = Math.min((lebar - 56) / (Road.JUMLAH_KOLOM * Road.PIKSEL_TIMUR), ruangVertikal / (batasBawah - batasAtas));
        awalX = (lebar - (Road.JUMLAH_KOLOM - 1) * Road.PIKSEL_TIMUR * skala) / 2;
        awalY = (tinggi - (batasBawah - batasAtas) * skala) / 2 - batasAtas * skala;
        konteksGambar.save();
        konteksGambar.translate(awalX, awalY);
        konteksGambar.scale(skala, skala);
        konteksGambar.drawImage(medan, -Terrain.TEPI, -Terrain.TEPI);
        if (!gameView) {
            drawRoutes(konteksGambar, permainan);
        } else if (battle) {
            drawActiveRoutes(konteksGambar, permainan);
        }

        for (Game.Site site : permainan.mines()) {
            double x = Road.screenX(site.x());
            double y = Road.screenY(site.y(), peta.height(site.x(), site.y()));
            konteksGambar.save();
            konteksGambar.translate(x, y);
            konteksGambar.scale(0.83, 0.83);
            kumpulanAset.get(Game.Defense.CLEAN.sprite).draw(konteksGambar, 0, 0, 0);
            konteksGambar.restore();
        }

        ArrayList<DrawItem> daftarObjek = new ArrayList<>(hiasan);
        for (Game.Tower tower : permainan.towers()) {
            daftarObjek.add(new DrawItem(kumpulanAset.get(tower.gambar), tower.kolom, tower.baris, Road.TINGGI_RUMPUT, 0, null));
        }
        if (ikutJalur) {
            for (int indeks = 0; indeks < permainan.enemies().length; indeks++) {
                Game.Enemy musuh = permainan.enemy(indeks);
                if (!musuh.isVisible()) {
                    continue;
                }
                Road.Point titik = musuh.position();
                Sprites.Sprite gambarPng = kumpulanAset.animation(musuh.kode, musuh.action(), titik.arah);
                int frameGambar = indeks == pilihan ? nomorFrame : gambarPng.frameAt(musuh.animationTime(), musuh.isAlive());
                daftarObjek.add(new DrawItem(gambarPng, titik.kolom, titik.baris, peta.height(titik.kolom, titik.baris), frameGambar, musuh));
            }
        } else {
            daftarObjek.add(new DrawItem(gambarAnimasi, peta.baseColumn(), peta.mergeRow() + 0.92, Road.TINGGI_JALUR, nomorFrame, null));
        }
        Collections.sort(daftarObjek);
        for (DrawItem objek : daftarObjek) {
            double x = Road.screenX(objek.kolom);
            double y = Road.screenY(objek.baris, objek.tinggi);
            if (objek.musuh != null) {
                konteksGambar.setGlobalAlpha(objek.musuh.opacity());
            }
            objek.gambar.draw(konteksGambar, x, y, objek.nomorFrame);
            if (objek.musuh != null && objek.musuh.isAlive()) {
                double atas = y + objek.gambar.topFromAnchor() - 11;
                drawHealth(konteksGambar, x, atas, objek.musuh);
                if (objek.musuh.tugas != null) {
                    drawTaskTag(konteksGambar, objek.musuh.tugas, x, atas - 24);
                }
            }
            konteksGambar.setGlobalAlpha(1);
        }
        if (ikutJalur) {
            for (Game.Projectile peluru : permainan.projectiles()) {
                drawProjectile(konteksGambar, peluru);
            }
        }
        if (tampilkanPatokan) {
            drawAnchors(konteksGambar, daftarObjek, ikutJalur);
        }
        if (gameView) {
            drawTargets(konteksGambar);
        } else if (!permainan.isFinished()) {
            drawSlots(konteksGambar);
        }
        drawLabel(konteksGambar, "Base", Road.screenX(peta.baseColumn()),
            Road.screenY(Road.BARIS_BASE + 0.55, 0), gameView);
        konteksGambar.restore();
    }

    private void drawTargets(GraphicsContext graphics) {
        graphics.save();
        Game.Site focused = isFocused() ? selectedTarget() : null;
        for (Game.Site site : targets) {
            boolean keyboardFocus = site.equals(focused);
            double height = defense == Game.Defense.CLEAN ? peta.height(site.x(), site.y()) : Road.TINGGI_RUMPUT;
            double x = Road.screenX(site.x());
            double y = Road.screenY(site.y(), height);
            graphics.setFill(Color.web("#23332B"));
            graphics.fillOval(x - 33, y - 17, 66, 34);
            graphics.setStroke(Color.web(site.equals(hovered) ? "#FFB56E" : "#FFFFFF"));
            graphics.setLineWidth(keyboardFocus ? 4 : 2);
            graphics.strokeOval(x - 27, y - 11, 54, 22);
            if (keyboardFocus) {
                graphics.setStroke(Color.web("#23332B"));
                graphics.setLineWidth(4);
                graphics.strokeOval(x - 40, y - 23, 80, 46);
            }
        }
        graphics.restore();
    }

    private void drawSlots(GraphicsContext konteksGambar) {
        konteksGambar.save();
        konteksGambar.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        konteksGambar.setTextAlign(TextAlignment.CENTER);
        for (int indeks = 0; indeks < penempatan.slotCount(); indeks++) {
            Placement.Slot slot = penempatan.slot(indeks);
            if (slot.isOccupied()) {
                continue;
            }
            double x = Road.screenX(slot.posisiKolom);
            double y = Road.screenY(slot.posisiBaris, Road.TINGGI_RUMPUT);
            boolean aktif = isFocused() && indeks == indeksSlot;
            konteksGambar.setFill(Color.web(aktif ? "#214533" : "#eff5e6"));
            konteksGambar.fillRoundRect(x - SETENGAH_LEBAR_SLOT, y - SETENGAH_TINGGI_SLOT,
                SETENGAH_LEBAR_SLOT * 2, SETENGAH_TINGGI_SLOT * 2, 8, 8);
            konteksGambar.setStroke(Color.web("#214533"));
            konteksGambar.setLineWidth(2);
            konteksGambar.setLineDashes(6, 4);
            konteksGambar.strokeRoundRect(x - SETENGAH_LEBAR_SLOT, y - SETENGAH_TINGGI_SLOT,
                SETENGAH_LEBAR_SLOT * 2, SETENGAH_TINGGI_SLOT * 2, 8, 8);
            konteksGambar.setFill(Color.web(aktif ? "#ffffff" : "#214533"));
            konteksGambar.fillText("Slot " + slot.nomor, x, y + 5);
        }
        konteksGambar.restore();
    }

    private void drawRoutes(GraphicsContext konteksGambar, Game permainan) {
        drawActiveRoutes(konteksGambar, permainan);
        double y = Road.screenY(-0.84, Road.TINGGI_RUMPUT);
        boolean kiriAktif = permainan.isRouteActive(Road.KIRI);
        boolean kananAktif = permainan.isRouteActive(Road.KANAN);
        drawLabel(konteksGambar, kiriAktif ? "Kiri aktif" : "Kiri", Road.screenX(0.12), y, kiriAktif);
        drawLabel(konteksGambar, kananAktif ? "Kanan aktif" : "Kanan", Road.screenX(Road.JUMLAH_KOLOM - 1.12), y, kananAktif);
    }

    private void drawActiveRoutes(GraphicsContext konteksGambar, Game permainan) {
        boolean kiriAktif = permainan.isRouteActive(Road.KIRI);
        boolean kananAktif = permainan.isRouteActive(Road.KANAN);
        if (kiriAktif) {
            drawRoute(konteksGambar, Road.KIRI, 0.12, peta.mergeDistance(Road.KIRI));
        }
        if (kananAktif) {
            drawRoute(konteksGambar, Road.KANAN, 0.12, peta.mergeDistance(Road.KANAN));
        }
        if (kiriAktif || kananAktif) {
            drawRoute(konteksGambar, Road.KIRI, peta.mergeDistance(Road.KIRI), peta.length(Road.KIRI) - 0.25);
        }
    }

    private void drawRoute(GraphicsContext konteksGambar, int jalur, double awal, double akhir) {
        konteksGambar.save();
        konteksGambar.setLineDashes(11, 8);
        konteksGambar.beginPath();
        int jumlahSegmen = (int) Math.ceil((akhir - awal) / 0.1);
        for (int indeks = 0; indeks <= jumlahSegmen; indeks++) {
            Road.Point titik = peta.position(jalur, awal + (akhir - awal) * indeks / jumlahSegmen);
            double x = Road.screenX(titik.kolom);
            double y = Road.screenY(titik.baris, peta.height(titik.kolom, titik.baris));
            if (indeks == 0) {
                konteksGambar.moveTo(x, y);
            } else {
                konteksGambar.lineTo(x, y);
            }
        }
        konteksGambar.setStroke(Color.web("#72412e"));
        konteksGambar.setLineWidth(5);
        konteksGambar.stroke();
        konteksGambar.setStroke(Color.web("#fff3b3"));
        konteksGambar.setLineWidth(2.3);
        konteksGambar.stroke();
        konteksGambar.restore();
    }

    private void drawLabel(GraphicsContext konteksGambar, String teks, double x, double y, boolean aktif) {
        konteksGambar.save();
        konteksGambar.setFill(Color.web(aktif ? "#2A3546" : "#eef2e7"));
        konteksGambar.fillRoundRect(x - 46, y, 92, 25, 8, 8);
        konteksGambar.setFill(Color.web(aktif ? "#F1F5F9" : "#344239"));
        konteksGambar.setFont(Font.font("Segoe UI", FontWeight.BOLD, 14));
        konteksGambar.setTextAlign(TextAlignment.CENTER);
        konteksGambar.fillText(teks, x, y + 17);
        konteksGambar.restore();
    }

    private void drawProjectile(GraphicsContext konteksGambar, Game.Projectile peluru) {
        Road.Point sasaran = peluru.destination();
        double awalX = Road.screenX(peluru.tower.kolom);
        double awalY = Road.screenY(peluru.tower.baris, Road.TINGGI_RUMPUT + 1);
        double akhirX = Road.screenX(sasaran.kolom);
        double akhirY = Road.screenY(sasaran.baris, peta.height(sasaran.kolom, sasaran.baris) + peluru.sasaran.tinggiSasaran);
        double kemajuan = peluru.progress();
        double lengkung = peluru.tower.tinggiLengkung * Road.PIKSEL_TINGGI;
        double x = awalX + (akhirX - awalX) * kemajuan;
        double y = awalY + (akhirY - awalY) * kemajuan - lengkung * 4 * kemajuan * (1 - kemajuan);
        double sudut = 0;
        if (peluru.tower.jenisPeluru.equals("weapon_ammo_arrow")) {
            double arahY = akhirY - awalY - lengkung * 4 * (1 - 2 * kemajuan);
            // The exported arrow points down before rotation.
            sudut = Math.toDegrees(Math.atan2(arahY, akhirX - awalX)) - 90;
        }
        kumpulanAset.get(peluru.tower.jenisPeluru).drawFlying(konteksGambar, x, y, sudut);
    }

    private void drawTaskTag(GraphicsContext konteksGambar, String tugas, double x, double y) {
        String teks = tugas.length() > 18 ? tugas.substring(0, 17).strip() + "…" : tugas;
        konteksGambar.save();
        Font font = Font.font("Segoe UI", FontWeight.BOLD, 13);
        konteksGambar.setFont(font);
        var ukuran = new javafx.scene.text.Text(teks);
        ukuran.setFont(font);
        double lebar = ukuran.getLayoutBounds().getWidth() + 16;
        konteksGambar.setFill(Color.web("#B3462F"));
        konteksGambar.fillRoundRect(x - lebar / 2, y, lebar, 20, 6, 6);
        konteksGambar.setFill(Color.web("#FFF9F3"));
        konteksGambar.setTextAlign(TextAlignment.CENTER);
        konteksGambar.fillText(teks, x, y + 14.5);
        konteksGambar.restore();
    }

    private void drawHealth(GraphicsContext konteksGambar, double x, double y, Game.Enemy musuh) {
        konteksGambar.setFill(Color.web("#263229"));
        konteksGambar.fillRect(x - 23, y, 46, 7);
        konteksGambar.setFill(Color.web(musuh.tugas != null ? "#D9583F" : "#e9a466"));
        konteksGambar.fillRect(x - 22, y + 1, 44.0 * musuh.health() / musuh.nyawaMaks, 5);
    }

    private void drawAnchors(GraphicsContext konteksGambar, ArrayList<DrawItem> daftarObjek, boolean ikutJalur) {
        for (int baris = 0; baris < 5; baris++) {
            for (int kolom = 0; kolom < 7; kolom++) {
                boolean diJalur = peta.isRoadTile(kolom, baris);
                double tinggi = diJalur ? peta.height(kolom, baris) : Road.TINGGI_RUMPUT;
                mark(konteksGambar, Road.screenX(kolom), Road.screenY(baris, tinggi), 4);
            }
        }
        if (!ikutJalur) {
            mark(konteksGambar, Road.screenX(peta.baseColumn()), Road.screenY(peta.mergeRow() + 0.92, Road.TINGGI_JALUR), 11);
        }
        for (DrawItem objek : daftarObjek) {
            if (objek.musuh != null && objek.musuh.opacity() > 0) {
                mark(konteksGambar, Road.screenX(objek.kolom), Road.screenY(objek.baris, objek.tinggi), 11);
            }
        }
    }

    private void mark(GraphicsContext konteksGambar, double x, double y, int ukuran) {
        for (int lapis = 0; lapis < 2; lapis++) {
            konteksGambar.setLineWidth(lapis == 0 ? 3 : 1);
            konteksGambar.setStroke(lapis == 0 ? Color.web("#1b2420") : Color.web("#faf6d9"));
            konteksGambar.strokeLine(x - ukuran, y, x + ukuran, y);
            konteksGambar.strokeLine(x, y - ukuran, x, y + ukuran);
        }
    }

    private static final class DrawItem implements Comparable<DrawItem> {
        final Sprites.Sprite gambar;
        final double kolom;
        final double baris;
        final double tinggi;
        final int nomorFrame;
        final Game.Enemy musuh;

        DrawItem(Sprites.Sprite gambar, double kolom, double baris, double tinggi, int nomorFrame, Game.Enemy musuh) {
            this.gambar = gambar;
            this.kolom = kolom;
            this.baris = baris;
            this.tinggi = tinggi;
            this.nomorFrame = nomorFrame;
            this.musuh = musuh;
        }

        @Override
        public int compareTo(DrawItem lain) {
            return Double.compare(baris, lain.baris);
        }
    }
}

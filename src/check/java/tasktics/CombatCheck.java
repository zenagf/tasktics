package tasktics;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.stage.Stage;

// The -Verify launcher runs these checks. The game normally starts directly from TaskticsApp.
final class CombatCheck {
    static void run(TaskticsApp aplikasi, Stage jendela, File previews) {
        try {
            checkMaps(aplikasi);
            checkPlacement(aplikasi);
            checkBattle(aplikasi);
            checkWaves(aplikasi);

            Scene layar = jendela.getScene();
            ComboBox<?> pilihanAksi = (ComboBox<?>) layar.lookup("#action-choice");
            CheckBox ikutiJalur = (CheckBox) layar.lookup("#follow-road");
            ikutiJalur.fire();
            require(!pilihanAksi.isDisabled(), "Manual inspection still enables the animation picker");
            pilihanAksi.getSelectionModel().select(1);
            require("Idle".equals(pilihanAksi.getValue()), "Manual idle selection");
            ikutiJalur.fire();
            require(pilihanAksi.isDisabled(), "Follow road uses the combat animation");
            checkPlacementControls(aplikasi, layar, previews);
            captureWaves(aplikasi, layar, previews);

            Button tombolPutar = (Button) layar.lookup(".play-button");
            require("Ulangi".equals(tombolPutar.getText()), "Completed waves offer replay");
            Road petaAwal = aplikasi.game().road();
            tombolPutar.fire();
            require(aplikasi.game().wave() == 1 && aplikasi.game().baseHealth() == Game.NYAWA_BASE_MAKS,
                "Replay starts at wave one with full base health");
            require(aplikasi.game().road() == petaAwal, "Replay keeps the current map");
            require(aplikasi.game().towers().size() == 2, "Replay keeps the player's towers");
            advanceToWave(aplikasi.game(), 2);
            Button tombolPeta = (Button) layar.lookup("#new-map");
            tombolPeta.fire();
            Game permainanBaru = aplikasi.game();
            require(!petaAwal.sameLayout(permainanBaru.road()) && permainanBaru.road().seed() != petaAwal.seed(),
                "Map Baru generates a different layout");
            require(permainanBaru.wave() == 1 && permainanBaru.baseHealth() == Game.NYAWA_BASE_MAKS
                    && permainanBaru.projectiles().isEmpty() && permainanBaru.towers().isEmpty(),
                "Map Baru resets wave, base, projectiles and placements");
            require(((Label) layar.lookup("#wave-status")).getText().contains("Seed " + permainanBaru.road().seed() + " "),
                "The visible seed follows the generated map");
            placeDefense(permainanBaru);
            advanceToWave(permainanBaru, 3);
            for (int langkah = 0; langkah < 125; langkah++) {
                permainanBaru.update(16);
            }
            aplikasi.refresh();
            capture(layar, new File(previews, "preview_procedural_b.png"));
            System.out.println("Verified seeded decorations, safe build slots, mouse placement, combat, waves and map resets.");
            Platform.exit();
        } catch (Exception | AssertionError galat) {
            galat.printStackTrace();
            System.exit(1);
        }
    }

    private static void checkBattle(TaskticsApp aplikasi) {
        Game permainan = aplikasi.newGame(new Road(1000));
        permainan.update(16);
        require(permainan.projectiles().isEmpty() && permainan.towers().isEmpty(), "No shots before the player builds");
        require(permainan.placeTower(Road.approachColumn(Road.KIRI), permainan.road().entryRow(Road.KIRI) + 1, "Meriam"),
            "Place the left tower");
        for (int langkah = 0; langkah < 120 && permainan.projectiles().isEmpty(); langkah++) {
            permainan.update(16);
        }
        require(permainan.projectiles().size() == 1, "The left tower fires at a passing enemy");
        require(permainan.projectiles().get(0).tower.jenisPeluru.equals("weapon_ammo_cannonball"),
            "The shot uses the exported cannonball");
        Game.Enemy sasaran = permainan.projectiles().get(0).sasaran;
        require(sasaran.health() == sasaran.nyawaMaks, "Launch applies no damage");
        permainan.update(100);
        require(sasaran.health() == sasaran.nyawaMaks, "Early flight applies no damage");
        for (int langkah = 0; langkah < 60 && sasaran.health() == sasaran.nyawaMaks; langkah++) {
            permainan.update(16);
        }
        require(sasaran.health() == sasaran.nyawaMaks - 2, "Impact applies the cannonball damage");
    }

    private static void checkWaves(TaskticsApp aplikasi) {
        Game permainan = aplikasi.newGame(new Road(1002));
        placeDefense(permainan);
        int[] frameTerakhir = new int[2];
        boolean adaPanah = false;
        boolean adaYangSampai = false;
        for (int wave = 1; wave <= Game.JUMLAH_WAVE; wave++) {
            require(permainan.wave() == wave, "Waves progress in order");
            require(permainan.isRouteActive(Road.KIRI) == (wave != 2), "Left route activation");
            require(permainan.isRouteActive(Road.KANAN) == (wave != 1), "Right route activation");
            double kanan = Road.JUMLAH_KOLOM - 0.5;
            require(permainan.enemy(0).position().kolom == (wave == 2 ? kanan : -0.5), "Skeleton spawn");
            require(permainan.enemy(1).position().kolom == (wave == 1 ? -0.5 : kanan), "Slime spawn");

            Road.Point[] posisiMati = new Road.Point[2];
            for (int langkah = 0; langkah < 900 && permainan.wave() == wave && !permainan.isFinished(); langkah++) {
                int nyawaBaseSebelum = permainan.baseHealth();
                permainan.update(16);
                if (permainan.baseHealth() < nyawaBaseSebelum) {
                    adaYangSampai = true;
                    require(atBase(permainan.enemy(0), permainan.road()) || atBase(permainan.enemy(1), permainan.road()),
                        "Base damage comes from an enemy that reached the shared endpoint");
                }
                for (Game.Projectile peluru : permainan.projectiles()) {
                    if (peluru.tower.jenisPeluru.equals("weapon_ammo_arrow")) {
                        adaPanah = true;
                    }
                }
                for (int indeks = 0; indeks < 2; indeks++) {
                    Game.Enemy musuh = permainan.enemy(indeks);
                    if (musuh.health() == 0 && musuh.isVisible()) {
                        Road.Point titik = musuh.position();
                        if (posisiMati[indeks] == null) {
                            require(musuh.animationTime() == 0 && "death".equals(musuh.action()), "Death starts on frame zero");
                            posisiMati[indeks] = titik;
                        }
                        Road.Point awal = posisiMati[indeks];
                        require(awal.kolom == titik.kolom && awal.baris == titik.baris && awal.arah.equals(titik.arah),
                            "Defeated enemies keep their anchors and facing");
                        Sprites.Sprite gambarMati = aplikasi.sprites().animation(musuh.kode, "death", titik.arah);
                        frameTerakhir[indeks] = Math.max(frameTerakhir[indeks], gambarMati.frameAt(musuh.animationTime(), false));
                    }
                }
            }
        }
        require(permainan.isFinished() && permainan.wave() == 3, "The game ends after exactly three waves");
        require(!permainan.isRouteActive(Road.KIRI) && !permainan.isRouteActive(Road.KANAN), "Finished waves clear route markers");
        require(adaPanah, "The right tower uses the exported arrow");
        require(adaYangSampai, "The natural run demonstrates an arrival at the base");
        require(frameTerakhir[0] == 3 && frameTerakhir[1] == 4, "Both death animations reach their last frame");
    }

    private static boolean atBase(Game.Enemy musuh, Road peta) {
        Road.Point titik = musuh.position();
        return !musuh.isVisible() && musuh.health() > 0 && titik.kolom == peta.baseColumn()
            && Math.abs(titik.baris - Road.BARIS_BASE) < 1e-9;
    }

    private static void checkMaps(TaskticsApp aplikasi) {
        boolean[][][] bentukPeta = new boolean[3][2][2];
        int jumlahBentuk = 0;
        for (int seed = 1000; seed < 1100; seed++) {
            Road peta = new Road(seed);
            int kolom = peta.baseColumn() - Road.KOLOM_BASE_AWAL;
            int kiri = peta.entryRow(Road.KIRI) - 1;
            int kanan = peta.entryRow(Road.KANAN) - 1;
            if (!bentukPeta[kolom][kiri][kanan]) {
                bentukPeta[kolom][kiri][kanan] = true;
                jumlahBentuk++;
                checkRoad(peta);
                Game permainan = aplikasi.newGame(peta);
                placeDefense(permainan);
                for (int langkah = 0; langkah < 2700 && !permainan.isFinished(); langkah++) {
                    permainan.update(16);
                }
                require(permainan.wave() == 3 && permainan.isFinished(), "All three waves finish on each layout");
            }
        }
        require(jumlahBentuk == 12, "The generator covers twelve route layouts");
        Road peta = new Road(1000);
        Road petaSama = new Road(1000);
        for (int baris = 0; baris < Road.JUMLAH_BARIS; baris++) {
            for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                require(peta.tile(kolom, baris).equals(petaSama.tile(kolom, baris)), "Same seed gives the same tiles");
            }
        }
        int batasKananMedan = (int) Math.floor(Terrain.TEPI + (Road.JUMLAH_KOLOM - 0.5) * Road.PIKSEL_TIMUR) - 1;
        for (int seed = 1000; seed <= 1002; seed++) {
            Image medan = Terrain.build(new Road(seed), aplikasi.sprites());
            for (int y = 189; y < 753; y += 4) {
                for (int x = 193; x < batasKananMedan; x += 4) {
                    require(medan.getPixelReader().getColor(x, y).getOpacity() == 1, "Generated terrain has no transparent joins");
                }
            }
        }
    }

    private static void placeDefense(Game permainan) {
        require(permainan.placeTower(Road.approachColumn(Road.KIRI), permainan.road().entryRow(Road.KIRI) + 1, "Meriam"),
            "Place cannon at the left slot");
        require(permainan.placeTower(Road.approachColumn(Road.KANAN), permainan.road().entryRow(Road.KANAN) - 1, "Panah"),
            "Place arrow tower at the right slot");
    }

    private static void checkPlacement(TaskticsApp aplikasi) {
        for (int seed = 1000; seed < 1100; seed++) {
            Game permainan = aplikasi.newGame(new Road(seed));
            Road peta = permainan.road();
            Placement penempatan = permainan.placement();
            Placement salinan = new Placement(new Road(seed));
            require(penempatan.slotCount() == 4, "Four build slots fit each layout");
            int jumlahDekorasi = 0;
            for (int baris = 0; baris < Road.JUMLAH_BARIS; baris++) {
                for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                    String kode = penempatan.decoration(kolom, baris);
                    require(String.valueOf(kode).equals(String.valueOf(salinan.decoration(kolom, baris))),
                        "Same seed gives the same decorations");
                    if (kode != null) {
                        jumlahDekorasi++;
                        require(peta.tile(kolom, baris).equals("tile") && penempatan.findSlot(kolom, baris) == null,
                            "Decoration uses free grass");
                        require(!permainan.placeTower(kolom, baris, "Panah"), "Decorated ground rejects towers");
                    }
                    if (peta.isRoadTile(kolom, baris)) {
                        require(!permainan.placeTower(kolom, baris, "Panah"), "Road and base reject towers");
                    }
                }
            }
            require(jumlahDekorasi == 6, "Six decorations fit the map");
            for (int indeks = 0; indeks < penempatan.slotCount(); indeks++) {
                Placement.Slot slot = penempatan.slot(indeks);
                for (int baris = 0; baris < Road.JUMLAH_BARIS; baris++) {
                    for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                        boolean base = kolom == peta.baseColumn() && baris == Road.BARIS_BASE;
                        double jarakAman = base ? 1.10 : 1.05;
                        if (!peta.tile(kolom, baris).equals("tile")) {
                            require(Math.abs(slot.posisiKolom - kolom) >= jarakAman
                                    || Math.abs(slot.posisiBaris - baris) >= jarakAman,
                                "Tower footprint clears road, base and trees");
                        }
                        if (penempatan.decoration(kolom, baris) != null) {
                            require(Math.abs(slot.posisiKolom - kolom) >= 0.90 || Math.abs(slot.posisiBaris - baris) >= 0.90,
                                "Tower footprint clears decorations");
                        }
                    }
                }
                for (int sebelumnya = 0; sebelumnya < indeks; sebelumnya++) {
                    Placement.Slot lain = penempatan.slot(sebelumnya);
                    require(Math.abs(slot.posisiKolom - lain.posisiKolom) >= 1.10
                            || Math.abs(slot.posisiBaris - lain.posisiBaris) >= 1.10,
                        "Tower footprints never overlap");
                }
                require(permainan.placeTower(slot.kolom, slot.baris, "Meriam"), "Empty slot accepts a tower");
                require(!permainan.placeTower(slot.kolom, slot.baris, "Panah"), "Occupied slot rejects a second tower");
            }
        }
    }

    private static void checkPlacementControls(TaskticsApp aplikasi, Scene layar, File previews) throws IOException {
        Game permainan = aplikasi.game();
        Board papan = (Board) layar.lookup("#game-board");
        Label teksSlot = (Label) layar.lookup("#placement-status");
        require(((Button) layar.lookup(".play-button")).getText().equals("Play"), "Player can build before waves start");
        capture(layar, new File(previews, "preview_slots.png"));
        Placement.Slot kiri = permainan.placement().findSlot(Road.approachColumn(Road.KIRI), permainan.road().entryRow(Road.KIRI) + 1);
        Placement.Slot kanan = permainan.placement().findSlot(Road.approachColumn(Road.KANAN), permainan.road().entryRow(Road.KANAN) - 1);
        click(papan, papan.slotCenter(kiri));
        require(kiri.isOccupied() && permainan.towers().size() == 1, "Click installs the selected cannon");
        click(papan, papan.slotCenter(kiri));
        require(teksSlot.getText().contains("udah terisi") && permainan.towers().size() == 1, "Second click rejects overlap");
        click(papan, papan.mapPoint(permainan.road().baseColumn(), Road.BARIS_BASE, Road.TINGGI_JALUR));
        click(papan, papan.mapPoint(0, permainan.road().entryRow(Road.KIRI), Road.TINGGI_JALUR));
        require(permainan.towers().size() == 1, "Clicks at base and road do not place towers");
        Placement.Slot sebelum = papan.selectedSlot();
        papan.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.RIGHT, false, false, false, false));
        require(papan.selectedSlot() != sebelum && !papan.selectedSlot().isOccupied(), "Arrow key selects another empty slot");
        ComboBox<?> pilihanTower = (ComboBox<?>) layar.lookup("#tower-choice");
        pilihanTower.getSelectionModel().select(1);
        click(papan, papan.slotCenter(kanan));
        require(kanan.isOccupied() && permainan.towers().size() == 2
            && permainan.towers().get(1).jenisPeluru.equals("weapon_ammo_arrow"), "Click installs the selected arrow tower");
        capture(layar, new File(previews, "preview_placement.png"));
    }

    private static void click(Board papan, Point2D titik) {
        Point2D layar = papan.localToScene(titik);
        papan.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, layar.getX(), layar.getY(), layar.getX(), layar.getY(),
            MouseButton.PRIMARY, 1, false, false, false, false, false, false, false, false, false, true,
            new PickResult(papan, layar.getX(), layar.getY())));
    }

    private static void checkRoad(Road peta) {
        require(peta.position(Road.KIRI, 1).arah.equals("east"), "Left approach faces east");
        require(peta.position(Road.KANAN, 1).arah.equals("west"), "Right approach faces west");
        for (int jalur = Road.KIRI; jalur <= Road.KANAN; jalur++) {
            require(peta.position(jalur, peta.mergeDistance(jalur)).arah.equals("south"), "Each branch turns south");
            Road.Point titikBase = peta.position(jalur, peta.length(jalur));
            require(titikBase.kolom == peta.baseColumn() && Math.abs(titikBase.baris - Road.BARIS_BASE) < 1e-9,
                "Both paths end at the same base");
            for (double jarak = 0.01; jarak < peta.length(jalur); jarak += 0.05) {
                Road.Point titik = peta.position(jalur, jarak);
                require(peta.isRoadTile((int) Math.round(titik.kolom), (int) Math.round(titik.baris)), "Route stays on road tiles");
            }
        }
        int jumlahTanjakan = 0;
        for (int baris = 1; baris <= 2; baris++) {
            for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                if (peta.tile(kolom, baris).equals("tile_bump_east")) {
                    jumlahTanjakan++;
                    double pikselPuncak = Road.screenY(baris, peta.height(kolom, baris));
                    double pikselJalur = Road.screenY(baris, Road.TINGGI_JALUR);
                    require(Math.abs(pikselJalur - pikselPuncak - 6.4) < 1e-6, "The bump still raises the anchor by 6.4 pixels");
                }
            }
        }
        require(jumlahTanjakan == 1, "Every layout has one raised road tile");
    }

    private static void advanceToWave(Game permainan, int wave) {
        for (int langkah = 0; langkah < 1800 && permainan.wave() < wave; langkah++) {
            permainan.update(16);
        }
        require(permainan.wave() == wave, "Expected wave was reached");
    }

    private static void captureWaves(TaskticsApp aplikasi, Scene layar, File previews) throws IOException {
        Game permainan = aplikasi.game();
        Label teksWave = (Label) layar.lookup("#wave-status");
        String[] namaJalur = {"Kiri", "Kanan", "Kiri + kanan"};
        for (int wave = 1; wave <= Game.JUMLAH_WAVE; wave++) {
            require(permainan.wave() == wave, "Wave is ready to capture");
            for (int langkah = 0; langkah < 125; langkah++) {
                permainan.update(16);
            }
            aplikasi.refresh();
            require(teksWave.getText().contains("Jalur aktif " + namaJalur[wave - 1] + "   /"), "JavaFX shows the active route");
            String nama = wave == 1 ? "preview.png" : "preview_wave_" + wave + ".png";
            capture(layar, new File(previews, nama));
            for (int langkah = 0; langkah < 900 && permainan.wave() == wave && !permainan.isFinished(); langkah++) {
                permainan.update(16);
            }
        }
        aplikasi.refresh();
        require(teksWave.getText().contains("3 wave selesai"), "JavaFX shows the completion state");
    }

    private static void require(boolean lulus, String pesan) {
        if (!lulus) {
            throw new AssertionError(pesan);
        }
    }

    private static void capture(Scene layar, File keluaran) throws IOException {
        WritableImage cuplikan = layar.snapshot(null);
        int lebar = (int) cuplikan.getWidth();
        int tinggi = (int) cuplikan.getHeight();
        int[] piksel = new int[lebar * tinggi];
        cuplikan.getPixelReader().getPixels(0, 0, lebar, tinggi, PixelFormat.getIntArgbInstance(), piksel, 0, lebar);
        BufferedImage gambarPng = new BufferedImage(lebar, tinggi, BufferedImage.TYPE_INT_ARGB);
        gambarPng.setRGB(0, 0, lebar, tinggi, piksel, 0, lebar);
        ImageIO.write(gambarPng, "png", keluaran);
    }
}

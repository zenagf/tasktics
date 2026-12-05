package tasktics;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

public class TaskticsApp extends Application {
    private static final int JEDA_DETAK_MS = 16;
    private final ComboBox<String> pilihanMusuh = new ComboBox<>();
    private final ComboBox<String> pilihanAksi = new ComboBox<>();
    private final ComboBox<String> pilihanArah = new ComboBox<>();
    private final ComboBox<String> pilihanTower = new ComboBox<>();
    private final CheckBox ikutiJalur = new CheckBox("Follow road");
    private final CheckBox tampilkanPatokan = new CheckBox("Show ground anchors");
    private final Button tombolPutar = new Button("Play");
    private final Slider penggeserFrame = new Slider();
    private final Label teksFrame = new Label();
    private final Label teksNyawa = new Label();
    private final Label teksWave = new Label();
    private final Label teksSlot = new Label("Klik slot kosong di peta.");
    private Sprites kumpulanAset;
    private Game permainan;
    private Board papan;
    private Timeline pewaktu;
    private double waktuPratinjau;
    private int framePilihan = -1;
    private boolean sedangPutar;
    private boolean sedangAturKontrol;

    @Override
    public void start(Stage jendela) {
        var arguments = getParameters().getNamed();
        boolean uji = arguments.containsKey("verify");
        boolean verifyGame = arguments.containsKey("verify-game");
        try {
            File resources = new File(arguments.get("resources"));
            kumpulanAset = new Sprites(new File(arguments.get("assets")), new File(resources, "data/sprites.txt"));
            if (!uji && !arguments.containsKey("inspect")) {
                String saveFile = arguments.get("save-file");
                SaveManager saves;
                if (verifyGame) {
                    saves = new SaveManager(Files.createTempDirectory("tasktics-ui-check-").resolve("save.properties"));
                } else {
                    saves = saveFile == null
                        ? SaveManager.personal(Path.of(System.getProperty("user.home")))
                        : new SaveManager(Path.of(saveFile));
                }
                new TaskticsView(kumpulanAset, saves, verifyGame ? new Random(1000) : new Random())
                    .show(jendela, resources, verifyGame);
                return;
            }
            int seed = uji ? 1000 : 1000 + new Random().nextInt(9000);
            permainan = newGame(new Road(seed));
            papan = new Board(kumpulanAset);
            papan.setMap(permainan);

            Scene layar = new Scene(buildView(), 1132, 707);
            layar.getStylesheets().add(new File(resources, "inspector.css").toURI().toString());
            jendela.setTitle("Tasktics Asset Inspector");
            jendela.setMinWidth(890);
            jendela.setMinHeight(690);
            jendela.setScene(layar);
            jendela.show();
            render();

            if (uji) {
                Platform.runLater(() -> CombatCheck.run(this, jendela, previewFolder(arguments.get("previews"))));
            } else {
                pewaktu = new Timeline(new KeyFrame(Duration.millis(JEDA_DETAK_MS), kejadian -> tick()));
                pewaktu.setCycleCount(Timeline.INDEFINITE);
                pewaktu.play();
            }
        } catch (Exception galat) {
            galat.printStackTrace();
            if (uji || verifyGame) {
                System.exit(1);
            }
            jendela.setScene(new Scene(new Label("Could not load Tasktics assets. " + galat.getMessage()), 740, 120));
            jendela.show();
        }
    }

    private static File previewFolder(String path) {
        File folder = path == null
            ? new File(System.getProperty("java.io.tmpdir"), "tasktics-previews")
            : new File(path);
        folder.mkdirs();
        return folder;
    }

    Game newGame(Road peta) {
        return new Game(peta, kumpulanAset.animation("skeleton", "death", "east").duration(),
            kumpulanAset.animation("slime", "death", "east").duration());
    }

    private void newMap() {
        int seed = permainan.road().seed();
        Road petaBaru;
        do {
            seed++;
            petaBaru = new Road(seed);
        } while (petaBaru.sameLayout(permainan.road()));
        permainan = newGame(petaBaru);
        papan.setMap(permainan);
        teksSlot.setText("Klik slot kosong di peta.");
        setPlaying(false);
        resetPreview();
    }

    private VBox field(String nama, ComboBox<String> masukan) {
        Label teks = new Label(nama);
        teks.setLabelFor(masukan);
        masukan.setMaxWidth(Double.MAX_VALUE);
        return new VBox(5, teks, masukan);
    }

    private BorderPane buildView() {
        Label judul = new Label("Tasktics Asset Inspector");
        judul.getStyleClass().add("title");
        teksWave.setId("wave-status");
        teksWave.getStyleClass().add("secondary");
        Button tombolPeta = new Button("Map Baru");
        tombolPeta.setId("new-map");
        tombolPeta.getStyleClass().add("map-button");
        tombolPeta.setOnAction(kejadian -> newMap());
        Region ruang = new Region();
        HBox.setHgrow(ruang, Priority.ALWAYS);
        HBox kepala = new HBox(16, judul, ruang, teksWave, tombolPeta);
        kepala.setAlignment(Pos.CENTER_LEFT);
        kepala.getStyleClass().add("heading");

        pilihanMusuh.getItems().addAll("Skeleton", "Slime");
        pilihanMusuh.setId("enemy-choice");
        pilihanMusuh.setValue("Skeleton");
        pilihanAksi.setId("action-choice");
        pilihanArah.getItems().addAll("North", "East", "South", "West");
        pilihanArah.setValue("East");
        pilihanTower.setId("tower-choice");
        pilihanTower.getItems().addAll("Meriam", "Panah");
        pilihanTower.setValue("Meriam");
        setActions();
        ikutiJalur.setSelected(true);
        ikutiJalur.setId("follow-road");
        tampilkanPatokan.setId("show-anchors");
        pilihanAksi.setDisable(true);
        pilihanArah.setDisable(true);
        pilihanMusuh.setOnAction(kejadian -> {
            if (!sedangAturKontrol) {
                setActions();
                resetPreview();
            }
        });
        pilihanAksi.setOnAction(kejadian -> resetPreview());
        pilihanArah.setOnAction(kejadian -> resetPreview());
        ikutiJalur.setOnAction(kejadian -> {
            pilihanAksi.setDisable(ikutiJalur.isSelected());
            pilihanArah.setDisable(ikutiJalur.isSelected());
            resetPreview();
        });
        tampilkanPatokan.setOnAction(kejadian -> render());

        tombolPutar.getStyleClass().add("play-button");
        tombolPutar.setMaxWidth(Double.MAX_VALUE);
        tombolPutar.setOnAction(kejadian -> {
            if (ikutiJalur.isSelected() && permainan.isFinished()) {
                permainan.restart();
                framePilihan = -1;
                setPlaying(true);
                render();
                return;
            }
            if (!sedangPutar && !ikutiJalur.isSelected() && "Death".equals(pilihanAksi.getValue())
                    && waktuPratinjau >= currentSprite().duration()) {
                waktuPratinjau = 0;
            }
            framePilihan = -1;
            setPlaying(!sedangPutar);
            render();
        });
        penggeserFrame.setBlockIncrement(1);
        penggeserFrame.setAccessibleText("Animation frame");
        penggeserFrame.valueProperty().addListener((sumber, sebelum, sesudah) -> {
            if (!sedangAturKontrol) {
                setPlaying(false);
                framePilihan = (int) Math.round(sesudah.doubleValue());
                Sprites.Sprite gambar = currentSprite();
                waktuPratinjau = framePilihan * gambar.duration() / gambar.frameCount();
                render();
            }
        });

        Label judulPanel = new Label("Animation");
        judulPanel.getStyleClass().add("inspector-title");
        teksFrame.getStyleClass().add("secondary");
        teksNyawa.getStyleClass().add("secondary");
        teksSlot.setId("placement-status");
        teksSlot.getStyleClass().add("secondary");
        teksSlot.setWrapText(true);
        VBox panelPutar = new VBox(9, tombolPutar, penggeserFrame, teksFrame, teksNyawa);
        panelPutar.getStyleClass().add("playback");
        VBox panelAnimasi = new VBox(12, new VBox(5, field("Tower", pilihanTower), teksSlot),
            judulPanel, field("Enemy", pilihanMusuh), field("Action", pilihanAksi),
            field("Facing", pilihanArah), panelPutar, new VBox(8, ikutiJalur, tampilkanPatokan));
        panelAnimasi.getStyleClass().add("inspector");
        panelAnimasi.setPrefWidth(239);
        panelAnimasi.setMinWidth(212);

        Pane areaPapan = new Pane(papan);
        papan.setId("game-board");
        papan.setManaged(false);
        papan.widthProperty().bind(areaPapan.widthProperty());
        papan.heightProperty().bind(areaPapan.heightProperty());
        papan.widthProperty().addListener(kejadian -> render());
        papan.heightProperty().addListener(kejadian -> render());
        papan.focusedProperty().addListener(kejadian -> render());
        papan.setOnMouseMoved(kejadian -> {
            Placement.Slot slot = papan.slotAt(kejadian.getX(), kejadian.getY());
            boolean bisaKlik = !permainan.isFinished() && slot != null && !slot.isOccupied();
            papan.setCursor(bisaKlik ? Cursor.HAND : Cursor.DEFAULT);
        });
        papan.setOnMouseClicked(kejadian -> {
            if (kejadian.getButton() == MouseButton.PRIMARY) {
                Placement.Slot slot = papan.slotAt(kejadian.getX(), kejadian.getY());
                if (slot != null) {
                    papan.requestFocus();
                }
                pasangTower(slot);
            }
        });
        papan.setOnKeyPressed(kejadian -> {
            KeyCode tombol = kejadian.getCode();
            if (tombol == KeyCode.LEFT || tombol == KeyCode.UP) {
                papan.moveSlot(-1);
            } else if (tombol == KeyCode.RIGHT || tombol == KeyCode.DOWN) {
                papan.moveSlot(1);
            } else if (tombol == KeyCode.ENTER || tombol == KeyCode.SPACE) {
                pasangTower(papan.selectedSlot());
            } else {
                return;
            }
            render();
            kejadian.consume();
        });
        return new BorderPane(areaPapan, kepala, panelAnimasi, null, null);
    }

    private void pasangTower(Placement.Slot slot) {
        if (permainan.isFinished()) {
            teksSlot.setText("Ulangi wave buat pasang tower.");
        } else if (slot == null) {
            teksSlot.setText("Pilih slot kosong di peta.");
        } else if (slot.isOccupied()) {
            teksSlot.setText("Slot " + slot.nomor + " udah terisi.");
        } else if (permainan.placeTower(slot.kolom, slot.baris, pilihanTower.getValue())) {
            teksSlot.setText(pilihanTower.getValue() + " di slot " + slot.nomor + ".");
            papan.moveSlot(1);
        }
        render();
    }

    private int selectedEnemy() {
        return "Slime".equals(pilihanMusuh.getValue()) ? 1 : 0;
    }

    private String titleCase(String kata) {
        return kata.substring(0, 1).toUpperCase() + kata.substring(1);
    }

    private void setActions() {
        sedangAturKontrol = true;
        String gerakan = titleCase(permainan.enemy(selectedEnemy()).gerakan);
        pilihanAksi.getItems().setAll(gerakan, "Idle", "Death");
        pilihanAksi.setValue(gerakan);
        sedangAturKontrol = false;
    }

    private Sprites.Sprite currentSprite() {
        Game.Enemy musuh = permainan.enemy(selectedEnemy());
        if (ikutiJalur.isSelected()) {
            return kumpulanAset.animation(musuh.kode, musuh.action(), musuh.position().arah);
        }
        return kumpulanAset.animation(musuh.kode, pilihanAksi.getValue().toLowerCase(java.util.Locale.ROOT),
            pilihanArah.getValue().toLowerCase(java.util.Locale.ROOT));
    }

    private void resetPreview() {
        if (!sedangAturKontrol) {
            waktuPratinjau = 0;
            framePilihan = -1;
            render();
        }
    }

    private void setPlaying(boolean putarSekarang) {
        sedangPutar = putarSekarang;
    }

    private void tick() {
        if (sedangPutar) {
            if (ikutiJalur.isSelected()) {
                permainan.update(JEDA_DETAK_MS);
                if (permainan.isFinished()) {
                    setPlaying(false);
                }
            } else {
                waktuPratinjau += JEDA_DETAK_MS;
                if ("Death".equals(pilihanAksi.getValue()) && waktuPratinjau >= currentSprite().duration()) {
                    setPlaying(false);
                }
            }
            render();
        }
    }

    private void render() {
        if (papan == null || pilihanArah.getValue() == null) {
            return;
        }
        Game.Enemy musuh = permainan.enemy(selectedEnemy());
        boolean ikutJalur = ikutiJalur.isSelected();
        Sprites.Sprite gambar = currentSprite();
        double waktu = ikutJalur ? musuh.animationTime() : waktuPratinjau;
        boolean berulang = ikutJalur ? musuh.isAlive() : !"Death".equals(pilihanAksi.getValue());
        int nomorFrame = gambar.frameAt(waktu, berulang);
        if (framePilihan >= 0) {
            nomorFrame = Math.min(framePilihan, gambar.frameCount() - 1);
        }
        sedangAturKontrol = true;
        if (ikutJalur) {
            pilihanAksi.setValue(titleCase(musuh.action()));
            pilihanArah.setValue(titleCase(musuh.position().arah));
        }
        penggeserFrame.setMax(gambar.frameCount() - 1);
        penggeserFrame.setValue(nomorFrame);
        sedangAturKontrol = false;

        teksFrame.setText("Frame " + (nomorFrame + 1) + " / " + gambar.frameCount());
        teksNyawa.setText(ikutJalur ? "HP " + musuh.health() + " / " + musuh.nyawaMaks : (berulang ? "Loop" : "One shot"));
        tombolPutar.setText(ikutJalur && permainan.isFinished() ? "Ulangi" : (sedangPutar ? "Pause" : "Play"));
        updateWaveLabel();
        papan.draw(permainan, ikutJalur, selectedEnemy(), gambar, nomorFrame, tampilkanPatokan.isSelected());
    }

    private void updateWaveLabel() {
        boolean kiriAktif = permainan.isRouteActive(Road.KIRI);
        boolean kananAktif = permainan.isRouteActive(Road.KANAN);
        String jalur = kiriAktif && kananAktif ? "Kiri + kanan" : (kiriAktif ? "Kiri" : "Kanan");
        String nyawaBase = "   /   Base HP " + permainan.baseHealth() + " / " + Game.NYAWA_BASE_MAKS;
        String seed = "Seed " + permainan.road().seed() + "   /   ";
        if (permainan.isFinished()) {
            teksWave.setText(seed + "3 wave selesai" + nyawaBase);
        } else {
            teksWave.setText(seed + "Wave " + permainan.wave() + " / " + Game.JUMLAH_WAVE
                + "   /   Jalur aktif " + jalur + nyawaBase);
        }
    }

    Sprites sprites() { return kumpulanAset; }
    Game game() { return permainan; }

    void refresh() {
        render();
    }
}

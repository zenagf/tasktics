package tasktics;

import java.io.File;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.converter.LocalDateStringConverter;

final class TaskticsView {
    private static final int GOAL = 5;
    private static final Locale INDONESIAN = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", INDONESIAN);
    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("d MMM, HH:mm", INDONESIAN);
    private static final PseudoClass SUCCESS = PseudoClass.getPseudoClass("success");
    private enum Screen { MENU, PREPARATION, BATTLE }
    private enum Panel {
        TASKS("nav-tasks"), HISTORY("nav-history"), GUIDE("nav-guide"), TOWERS("manage-towers");

        final String openerId;

        Panel(String openerId) { this.openerId = openerId; }
    }

    private final Sprites sprites;
    private final SaveManager saves;
    private final Random random;
    private final ZoneId zone = ZoneId.systemDefault();
    private Clock clock = Clock.system(zone);
    private final BorderPane layout = new BorderPane();
    private final StackPane root = new StackPane(layout);
    private final StackPane shade = new StackPane();
    private final VBox footer = new VBox();
    private final StackPane territory = new StackPane();
    private final StackPane panelLayer = new StackPane();
    private final Pane map = new Pane();
    private final Board board;
    private final Label saveNotice = label("", "save-notice");
    private final Label daily = label("", "daily-progress");
    private final ProgressBar progress = new ProgressBar();
    private final Label taskNotice = label("", "secondary");
    private final Label lateNote = label("", "late-note");
    private final Label placementNote = label("", "secondary");
    private final Label hp = label("", "hud-label");
    private final EnumMap<Game.Defense, ToggleButton> stockButtons = new EnumMap<>(Game.Defense.class);
    private Scene scene;
    private Stage window;
    private Node previousFocus;
    private Screen screen;
    private Panel panel;
    private GameState state;
    private Game game;
    private Game.Defense pendingBuild;
    private GameState.Build moving;
    private LocalDate taskDay;
    private boolean corrupted;
    private boolean dirty;
    private boolean paused;
    private boolean reminderShown;

    TaskticsView(Sprites sprites, SaveManager saves, Random random) {
        this.sprites = sprites;
        this.saves = saves;
        this.random = random;
        board = new Board(sprites);
    }

    void show(Stage stage, File resources, boolean verify) {
        window = stage;
        root.getStyleClass().add("tasktics");
        shade.getStyleClass().add("shade");
        shade.setVisible(false);
        root.getChildren().add(shade);
        panelLayer.getStyleClass().add("panel-layer");
        panelLayer.setVisible(false);
        panelLayer.managedProperty().bind(panelLayer.visibleProperty());
        territory.getChildren().setAll(map, panelLayer);
        saveNotice.visibleProperty().bind(saveNotice.textProperty().isNotEmpty());
        saveNotice.managedProperty().bind(saveNotice.visibleProperty());
        saveNotice.setMaxWidth(Double.MAX_VALUE);
        layout.setBottom(footer);
        daily.setId("daily-count");
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setAccessibleText("Progres tugas harian");
        taskNotice.visibleProperty().bind(taskNotice.textProperty().isNotEmpty());
        taskNotice.managedProperty().bind(taskNotice.visibleProperty());
        taskNotice.setId("task-notice");
        lateNote.setId("overdue-count");
        lateNote.visibleProperty().bind(lateNote.textProperty().isNotEmpty());
        lateNote.managedProperty().bind(lateNote.visibleProperty());
        setupBoard();
        try {
            state = saves.load();
        } catch (NoSuchFileException ignored) {
            // On first run the player creates a territory from the menu.
        } catch (IOException invalid) {
            corrupted = true;
            saveNotice.setText("Simpanan tidak terbaca. File lama akan disalin sebelum wilayah baru dibuat.");
        }
        scene = new Scene(root, 1120, 700);
        scene.getStylesheets().add(new File(resources, "tasktics.css").toURI().toString());
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE && panel != null && !shade.isVisible()) {
                closePanel(true);
                event.consume();
            }
        });
        showMenu();
        window.setTitle("Tasktics");
        window.setMinWidth(870);
        window.setMinHeight(670);
        window.setScene(scene);
        window.setOnCloseRequest(event -> {
            if (dirty && !save()) {
                event.consume();
                confirm("Keluar tanpa menyimpan?", "Perubahan terakhir belum tersimpan.", "Keluar", window::hide);
            }
        });
        window.show();
        if (verify) {
            Platform.runLater(() -> TaskticsCheck.run(this, saves));
            return;
        }
        AnimationTimer timer = new AnimationTimer() {
            private long previous;
            private long lastDayCheck;

            @Override public void handle(long now) {
                if (previous != 0) {
                    tick(Math.min(40, (now - previous) / 1_000_000.0));
                }
                previous = now;
                if ((screen == Screen.PREPARATION || panel == Panel.TASKS)
                    && !shade.isVisible() && now - lastDayCheck > 1_000_000_000L) {
                    lastDayCheck = now;
                    refreshLate();
                    if (!LocalDate.now(clock).equals(taskDay)) {
                        if (panel == Panel.TASKS) {
                            showTasks();
                        } else {
                            updateTaskSummary();
                        }
                    }
                }
            }
        };
        window.setOnHidden(event -> timer.stop());
        timer.start();
    }

    private void setupBoard() {
        map.setBackground(tabletopGrid());
        map.getChildren().add(board);
        map.setMinSize(0, 0);
        map.setId("battlefield");
        board.setId("game-board");
        board.setManaged(false);
        board.setFocusTraversable(false);
        board.widthProperty().bind(map.widthProperty());
        board.heightProperty().bind(map.heightProperty());
        board.widthProperty().addListener(event -> render());
        board.heightProperty().addListener(event -> render());
        board.focusedProperty().addListener(event -> render());
        board.setAccessibleHelp("Gunakan tombol arah untuk memilih titik. Tekan Enter untuk memasang atau Escape untuk kembali.");
        board.setOnMouseMoved(event -> {
            Game.Site site = board.targetAt(event.getX(), event.getY());
            board.setCursor(site == null ? Cursor.DEFAULT : Cursor.HAND);
            board.hover(site);
            render();
        });
        board.setOnMouseExited(event -> {
            board.hover(null);
            render();
        });
        board.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                place(board.targetAt(event.getX(), event.getY()));
            }
        });
        board.setOnKeyPressed(event -> {
            switch (event.getCode()) {
                case LEFT, UP -> moveBoardTarget(-1);
                case RIGHT, DOWN -> moveBoardTarget(1);
                case ENTER, SPACE -> place(board.selectedTarget());
                case ESCAPE -> {
                    Node control = placementControl();
                    selectBuild(null);
                    restorePlacementFocus(control);
                }
                default -> { return; }
            }
            render();
            event.consume();
        });
    }

    private void showMenu() {
        closePanel(false);
        VBox menu = new VBox(16, label("Tasktics", "menu-title"),
            label("Selesaikan tugas, bangun pertahanan, lalu mulai wave.", "secondary"));
        menu.setAlignment(Pos.CENTER);
        Button resume = button("Lanjutkan", "continue", "primary", this::showPreparation);
        resume.setDisable(state == null);
        Button newGame = button("Wilayah baru", "new-game", state == null ? "primary" : "", () -> {
            if (state == null && !corrupted) {
                newTerritory();
            } else {
                String copy = corrupted ? "File lama akan disalin sebelum wilayah baru dibuat."
                    : "Simpanan wilayah, tugas, dan progres saat ini akan diganti.";
                confirm("Buat wilayah baru?", copy, "Buat wilayah", this::newTerritory);
            }
        });
        Button guide = button("Panduan", "open-guide", "", this::showGuide);
        Button exit = button("Keluar", "exit-game", "", () -> window.fireEvent(
            new javafx.stage.WindowEvent(window, javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST)));
        for (Button action : new Button[]{resume, newGame, guide, exit}) {
            action.setPrefWidth(216);
            menu.getChildren().add(action);
        }
        show(Screen.MENU, null, menu);
        (state == null ? newGame : resume).requestFocus();
    }

    private static Background tabletopGrid() {
        int spacing = 24;
        WritableImage tile = new WritableImage(spacing, spacing);
        var pixels = tile.getPixelWriter();
        Color line = Color.web("#23332B", 0.10);
        for (int i = 0; i < spacing; i++) {
            pixels.setColor(i, 0, line);
            pixels.setColor(0, i, line);
        }
        return new Background(new BackgroundImage(tile, BackgroundRepeat.REPEAT, BackgroundRepeat.REPEAT,
            BackgroundPosition.DEFAULT, BackgroundSize.DEFAULT));
    }

    private void newTerritory() {
        GameState fresh = GameState.newTerritory(random.nextInt(1000, 10_000));
        try {
            if (corrupted) {
                saves.preserve();
            }
            saves.write(fresh);
        } catch (IOException error) {
            saveNotice.setText("Wilayah baru gagal disimpan. Periksa akses ke folder simpanan.");
            return;
        }
        state = fresh;
        corrupted = false;
        dirty = false;
        reminderShown = false;
        saveNotice.setText("");
        showPreparation();
    }

    private void showTasks() {
        boolean battle = screen == Screen.BATTLE;
        Button add = button("Tambah tugas", "add-task", battle ? "" : "primary", () -> editTask(null));
        taskNotice.setText(battle ? "Wave dijeda. Stok bisa dipakai saat persiapan." : "");
        taskNotice.pseudoClassStateChanged(SUCCESS, false);
        updateTaskSummary();
        VBox rows = new VBox();
        for (Task task : state.tasks.all()) {
            if (task.completedAt == null || task.completionDate(zone).equals(taskDay)) {
                rows.getChildren().add(taskRow(task));
            }
        }
        if (rows.getChildren().isEmpty()) {
            rows.getChildren().add(label("Tambahkan tugas yang ingin kamu selesaikan.", "empty-state"));
        }
        if (taskNotice.getParent() instanceof VBox previous) {
            previous.getChildren().remove(taskNotice);
        }
        ScrollPane list = panelScroll(rows);
        VBox.setVgrow(list, Priority.ALWAYS);
        showPanel(Panel.TASKS, "Tugas hari ini", new VBox(8, taskNotice, list), battle ? null : add, add);
    }

    private void updateTaskSummary() {
        taskDay = LocalDate.now(clock);
        long completed = state.tasks.completedOn(taskDay, zone);
        daily.setText(completed + " / " + GOAL + " tugas hari ini");
        progress.setProgress(Math.min(1, (double) completed / GOAL));
        refreshLate();
        stockButtons.forEach((type, item) -> {
            int count = state.inventory.count(type);
            item.setText(defenseName(type) + " (" + count + ")");
            item.setDisable(count < Inventory.BUILD_COST);
        });
        if (pendingBuild == null && moving == null) {
            placementNote.setText(preparationHint());
        }
    }

    private HBox taskRow(Task task) {
        CheckBox done = new CheckBox();
        done.setId("task-" + task.id);
        done.setMinSize(28, 28);
        done.setPickOnBounds(true);
        done.setAccessibleText("Tandai selesai: " + task.name);
        done.setSelected(task.completedAt != null);
        Label name = label(task.name, "task-name");
        boolean late = task.completedAt == null && task.deadline != null && task.deadline.isBefore(LocalDateTime.now(clock));
        String info = task.category.label + (task.deadline == null ? "" : ", tenggat " + DUE.format(task.deadline))
            + (late ? ", telat" : "");
        VBox summary = new VBox(3, name, label(info, "secondary"));
        if (!task.criteria.isBlank()) {
            summary.getChildren().add(label("Selesai jika " + task.criteria, "secondary"));
        }
        HBox.setHgrow(summary, Priority.ALWAYS);
        var edit = button("Ubah", "edit-" + task.id, "quiet", () -> editTask(task));
        edit.setAccessibleText("Ubah tugas " + task.name);
        var doneStyle = PseudoClass.getPseudoClass("done");
        done.setOnAction(event -> {
            Instant now = clock.instant();
            var outcome = state.tasks.setDone(task, done.isSelected(), now, zone);
            long minutes = Math.max(1, (state.tasks.waitLeft(task, now).toSeconds() + 59) / 60);
            taskNotice.setText(switch (outcome) {
                case REWARDED -> screen == Screen.BATTLE ? "Satu stok ditambahkan untuk persiapan." : "Satu stok ditambahkan.";
                case TOO_SOON -> "Terlalu cepat. Centang ulang " + minutes + " menit lagi.";
                case DAILY_LIMIT -> "Batas " + TaskManager.DAILY_REWARDS + " stok hari ini tercapai.";
                case ALREADY_SPENT -> "Stok dari tugas ini sudah terpakai.";
                case WITHDRAWN -> "Satu stok ditarik.";
                case REOPENED -> "Tugas dibuka lagi.";
            });
            taskNotice.pseudoClassStateChanged(SUCCESS, outcome == TaskManager.Outcome.REWARDED);
            name.pseudoClassStateChanged(doneStyle, done.isSelected());
            save();
            updateTaskSummary();
        });
        name.pseudoClassStateChanged(doneStyle, done.isSelected());
        return listRow(done, summary, edit);
    }

    private void showHistory() {
        var grouped = new TreeMap<LocalDate, VBox>(Collections.reverseOrder());
        for (Task task : state.tasks.all()) {
            if (task.completedAt != null) {
                LocalDate day = task.completionDate(zone);
                VBox group = grouped.computeIfAbsent(day, key -> new VBox(4, label(DAY.format(key), "section-title")));
                String details = task.category.label + ", pukul " + task.completedAt.atZone(zone).toLocalTime().withSecond(0).withNano(0)
                    + ". " + task.rewardStatus();
                VBox summary = new VBox(3, label(task.name, "task-name"), label(details, "secondary"));
                HBox.setHgrow(summary, Priority.ALWAYS);
                Button reopen = button("Buka kembali", "reopen-" + task.id, "quiet", () -> {
                    state.tasks.setDone(task, false, clock.instant(), zone);
                    save();
                    updateTaskSummary();
                    showHistory();
                });
                Button edit = button("Ubah", "edit-" + task.id, "quiet", () -> editTask(task));
                reopen.setAccessibleText("Buka kembali tugas " + task.name);
                edit.setAccessibleText("Ubah tugas " + task.name);
                group.getChildren().add(listRow(summary, reopen, edit));
            }
        }
        VBox rows = new VBox(16);
        rows.getChildren().addAll(grouped.values());
        if (grouped.isEmpty()) {
            rows.getChildren().add(label("Tugas yang selesai akan muncul di sini.", "empty-state"));
        }
        showPanel(Panel.HISTORY, "Riwayat tugas", panelScroll(rows), null);
    }

    private void editTask(Task task) {
        boolean adding = task == null;
        VBox card = dialog(adding ? "Tambah tugas" : "Ubah tugas");
        TextField name = text(adding ? "" : task.name, "task-name-input", "Misalnya, rapikan meja");
        ComboBox<Game.Defense> category = new ComboBox<>();
        category.setId("task-category-input");
        category.getItems().setAll(Game.Defense.values());
        category.setValue(adding ? Game.Defense.CLEAN : task.category);
        category.setMaxWidth(Double.MAX_VALUE);
        TextArea description = new TextArea(adding ? "" : task.description);
        description.setWrapText(true);
        description.setPrefRowCount(2);
        description.setId("task-description-input");
        TextField criteria = text(adding ? "" : task.criteria, "task-criteria-input", "Misalnya, buku sudah disusun");
        LocalDateTime deadline = adding ? null : task.deadline;
        DatePicker date = new DatePicker(deadline == null ? null : deadline.toLocalDate());
        date.setId("task-date-input");
        date.setPromptText("Pilih tanggal");
        date.setEditable(false);
        date.setShowWeekNumbers(false);
        date.setMaxWidth(Double.MAX_VALUE);
        date.setConverter(new LocalDateStringConverter(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ISO_LOCAL_DATE));

        ComboBox<String> time = new ComboBox<>();
        time.setId("task-time-input");
        time.setPromptText("JJ:MM");
        time.setEditable(true);
        time.setVisibleRowCount(8);
        time.setMaxWidth(Double.MAX_VALUE);
        for (int minute = 0; minute < 24 * 60; minute += 30) {
            time.getItems().add(LocalTime.MIDNIGHT.plusMinutes(minute).toString());
        }
        time.setValue(deadline == null ? null : deadline.toLocalTime().toString());
        VBox dateField = field("Tanggal tenggat", date);
        VBox timeField = field("Jam tenggat", time);
        HBox.setHgrow(dateField, Priority.ALWAYS);
        HBox.setHgrow(timeField, Priority.ALWAYS);
        Label error = label("", "form-error");
        error.setId("deadline-error");

        Button clearDeadline = button("Hapus tenggat", "clear-deadline", "quiet", () -> {
            date.setValue(null);
            time.setValue(null);
            time.getEditor().clear();
            error.setText("");
            date.requestFocus();
        });
        clearDeadline.visibleProperty().bind(date.valueProperty().isNotNull().or(time.getEditor().textProperty().isNotEmpty()));

        Button submit = button("Simpan tugas", "save-task", "primary", () -> {
            LocalDate day = date.getValue();
            String timeText = time.getEditor().getText().strip();
            if (day == null && !timeText.isEmpty()) {
                error.setText("Pilih tanggal untuk menetapkan jam tenggat.");
                date.requestFocus();
                return;
            }
            LocalDateTime due = null;
            try {
                if (day != null) {
                    due = day.atTime(timeText.isEmpty() ? LocalTime.of(23, 59) : LocalTime.parse(timeText));
                }
            } catch (DateTimeException invalid) {
                error.setText("Masukkan jam seperti 17:30.");
                time.requestFocus();
                return;
            }
            Task edited = adding ? new Task(UUID.randomUUID(), name.getText().strip(), category.getValue()) : task;
            edited.name = name.getText().strip();
            edited.category = category.getValue();
            edited.description = description.getText().strip();
            edited.criteria = criteria.getText().strip();
            edited.deadline = due;
            if (adding) {
                edited.createdAt = clock.instant();
                state.tasks.add(edited);
            }
            save();
            closeDialog();
            refreshTaskPanel(adding ? "task-" + edited.id : "edit-" + edited.id);
        });
        submit.disableProperty().bind(Bindings.createBooleanBinding(() -> name.getText().isBlank(), name.textProperty()));
        submit.setDefaultButton(true);
        HBox buttons = actions(cancel("Batal"), submit);
        if (!adding) {
            Button delete = button("Hapus tugas", "delete-task", "quiet", () -> {
                closeDialog();
                confirm("Hapus tugas?", "“" + task.name + "” akan dihapus dari daftar dan riwayat. Stok yang masih tersedia ikut ditarik.",
                    "Hapus tugas", () -> {
                        state.tasks.remove(task);
                        save();
                        refreshTaskPanel(null);
                    });
            });
            buttons.getChildren().addAll(0, List.of(delete, spring()));
        }
        card.getChildren().addAll(field("Nama tugas", name), field("Kategori", category),
            field("Deskripsi (opsional)", description), field("Kriteria selesai (opsional)", criteria),
            line(dateField, timeField), line(error, spring(), clearDeadline), buttons);
        name.requestFocus();
    }

    private void refreshTaskPanel(String focusId) {
        updateTaskSummary();
        if (panel == Panel.HISTORY) {
            showHistory();
        } else {
            showTasks();
        }
        if (focusId != null) {
            panelLayer.applyCss();
            panelLayer.layout();
            Node target = scene.lookup("#" + focusId);
            if (target != null) {
                target.requestFocus();
                ScrollPane list = (ScrollPane) scene.lookup("#panel-scroll");
                Node content = list.getContent();
                double viewportHeight = list.getViewportBounds().getHeight();
                double travel = content.getLayoutBounds().getHeight() - viewportHeight;
                if (travel > 0) {
                    var targetBounds = content.sceneToLocal(target.localToScene(target.getBoundsInLocal()));
                    double firstVisiblePosition = Math.clamp(targetBounds.getMaxY() - viewportHeight, 0, travel);
                    double lastVisiblePosition = Math.clamp(targetBounds.getMinY(), firstVisiblePosition, travel);
                    double scrollPosition = Math.clamp(list.getVvalue() * travel, firstVisiblePosition, lastVisiblePosition);
                    list.setVvalue(scrollPosition / travel);
                }
            }
        }
    }

    private void showPreparation() {
        closePanel(false);

        Button start = button("Mulai wave " + state.wave(), "start-wave", "primary", () -> {
            closePanel(false);
            focus("start-wave");
            requestWave();
        });
        VBox dailyStatus = new VBox(4, daily, progress, lateNote);
        dailyStatus.setPrefWidth(216);
        HBox header = line(dailyStatus, spring(),
            label("Jalur masuk " + WaveManager.entrances(state.wave()).toLowerCase(INDONESIAN), "hud-label"), start);
        header.getStyleClass().add("preparation-header");

        HBox stocks = line();
        stockButtons.clear();
        for (Game.Defense type : Game.Defense.values()) {
            ToggleButton item = new ToggleButton();
            item.setId("stock-" + type.name().toLowerCase(Locale.ROOT));
            item.getStyleClass().add("stock-button");
            item.setOnAction(event -> {
                closePanel(false);
                selectBuild(pendingBuild == type ? null : type);
            });
            stockButtons.put(type, item);
            stocks.getChildren().add(item);
        }
        stocks.getChildren().addAll(spring(), button("Menara", "manage-towers", "", this::showTowers),
            button("Ganti peta", "change-map", "", this::changeMap));
        VBox stockBar = new VBox(5, stocks, placementNote);
        placementNote.setId("placement-note");
        stockBar.getStyleClass().add("stock-bar");

        HBox navigation = line(
            nav("Panduan", "nav-guide", this::showGuide),
            nav("Tugas", "nav-tasks", this::showTasks),
            nav("Peta", "nav-prep", () -> {
                closePanel(false);
                focus("nav-prep");
            }),
            nav("Riwayat", "nav-history", this::showHistory),
            nav("Beranda", "nav-menu", this::showMenu));
        navigation.setAlignment(Pos.CENTER);
        navigation.getStyleClass().add("territory-nav");
        show(Screen.PREPARATION, header, territory, stockBar, navigation);
        updateNavigation();
        reloadPreparation();
        focus("nav-prep");
    }

    private void reloadPreparation() {
        Game previous = game;
        game = new Game(new Road(state.seed()), sprites.animation("skeleton", "death", "east").duration(),
            sprites.animation("slime", "death", "east").duration(), state.wave());
        state.prepare(game);
        if (previous == null || previous.road().seed() != state.seed()) {
            board.setMap(game);
        }
        updateTaskSummary();
        selectBuild(null);
    }

    private void showTowers() {
        ListView<GameState.Build> towers = new ListView<>();
        towers.setId("towers");
        towers.setAccessibleText("Menara terpasang");
        towers.getItems().setAll(state.defenses().stream().filter(build -> build.type() != Game.Defense.CLEAN).toList());
        towers.setPrefHeight(164);
        towers.setMinHeight(0);
        VBox.setVgrow(towers, Priority.ALWAYS);
        towers.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(GameState.Build build, boolean empty) {
                super.updateItem(build, empty);
                setText(empty ? null : defenseName(build.type()) + " Lv " + build.level() + ", slot "
                    + game.placement().findSlot(build.col(), build.row()).nomor);
            }
        });
        Button relocate = button("Pindah", "relocate-tower", "", () -> {
            closePanel(false);
            moving = towers.getSelectionModel().getSelectedItem();
            showTargets(moving.type(), "Pilih slot kosong untuk memindahkan menara.");
        });
        Button upgrade = button("Upgrade", "upgrade-tower", "", () -> {
            var selected = towers.getSelectionModel().getSelectedItem();
            if (state.upgrade(selected)) {
                save();
                reloadPreparation();
                int index = towers.getSelectionModel().getSelectedIndex();
                var upgraded = state.defenses().stream()
                    .filter(build -> build.col() == selected.col() && build.row() == selected.row())
                    .findFirst().orElseThrow();
                towers.getItems().set(index, upgraded);
                towers.getSelectionModel().clearSelection();
                towers.getSelectionModel().select(index);
                towers.requestFocus();
                placementNote.setText("Level menara naik.");
            }
        });
        relocate.setDisable(true);
        upgrade.setDisable(true);
        towers.getSelectionModel().selectedItemProperty().addListener((observable, before, build) -> {
            relocate.setDisable(build == null || game.sites(build.type()).isEmpty());
            boolean canUpgrade = build != null && build.level() < Inventory.MAX_LEVEL
                && state.inventory.count(build.type()) >= build.level();
            upgrade.setDisable(!canUpgrade);
            upgrade.setText(build == null || build.level() >= Inventory.MAX_LEVEL ? "Upgrade" : "Upgrade (" + build.level() + ")");
        });
        showPanel(Panel.TOWERS, "Menara terpasang", new VBox(10, towers, actions(relocate, upgrade)), towers);
    }

    private void changeMap() {
        closePanel(false);
        focus("change-map");
        if (state.changeMap(game, random.nextInt(1000, 10_000))) {
            save();
            reloadPreparation();
            placementNote.setText("Peta diganti. Cek posisi pertahanan sebelum mulai.");
        } else {
            placementNote.setText("Belum ada peta lain yang muat semua pertahanan.");
        }
    }

    private String preparationHint() {
        boolean hasStock = stockButtons.values().stream().anyMatch(button -> !button.isDisabled());
        return hasStock ? "Pilih stok, lalu klik titik di peta."
            : "Centang tugas selesai untuk mendapat stok pertahanan.";
    }

    private static String defenseName(Game.Defense defense) {
        return switch (defense) {
            case CLEAN -> "Ranjau";
            case ASSIGNMENT -> "Menara area";
            case PRIBADI -> "Menara tunggal";
        };
    }

    private void selectBuild(Game.Defense type) {
        if (screen != Screen.PREPARATION) {
            return;
        }
        pendingBuild = type;
        moving = null;
        stockButtons.forEach((key, button) -> button.setSelected(key == type));
        String hint = type == null ? preparationHint() : (type == Game.Defense.CLEAN
            ? "Pilih titik di jalan untuk memasang ranjau." : "Pilih slot rumput untuk membangun menara.");
        showTargets(type, hint);
    }

    private void showTargets(Game.Defense type, String hint) {
        var sites = game.sites(type);
        board.setTargets(type, sites);
        board.setFocusTraversable(!sites.isEmpty());
        describeBoardTarget();
        placementNote.setText(type != null && sites.isEmpty() ? "Semua titik pemasangan sudah terisi." : hint);
        if (!sites.isEmpty()) {
            board.requestFocus();
        }
        render();
    }

    private void place(Game.Site site) {
        if (screen != Screen.PREPARATION || panel != null || shade.isVisible() || site == null) {
            return;
        }
        Node control = placementControl();
        boolean changed = moving != null ? state.relocate(game, moving, site) : state.build(game, site, pendingBuild);
        if (changed) {
            String text = moving != null ? "Menara dipindah." : "Pertahanan terpasang.";
            save();
            reloadPreparation();
            placementNote.setText(text);
            restorePlacementFocus(control);
        }
    }

    private void moveBoardTarget(int direction) {
        board.moveTarget(direction);
        describeBoardTarget();
    }

    private void describeBoardTarget() {
        Game.Site site = board.selectedTarget();
        String position = site == null ? "" : " Kolom " + (site.col() + 1) + ", baris " + (site.row() + 1) + ".";
        board.setAccessibleText("Peta pertahanan." + position);
    }

    private Node placementControl() {
        return moving == null ? stockButtons.get(pendingBuild) : scene.lookup("#manage-towers");
    }

    private void restorePlacementFocus(Node control) {
        if (control == null || control.isDisabled()) {
            focus("manage-towers");
        } else {
            control.requestFocus();
        }
    }

    /** Moves the view's clock forward so checks can cover the planning delay without waiting. */
    void advanceClock(Duration amount) {
        clock = Clock.offset(clock, amount);
    }

    private void refreshLate() {
        int late = state == null ? 0 : Math.min(overdueNames().size(), WaveManager.MAX_OVERDUE);
        lateNote.setText(late == 0 ? "" : late + " tugas telat ikut menyerang");
    }

    private List<String> overdueNames() {
        return state.tasks.overdue(LocalDateTime.now(clock)).stream().map(task -> task.name).toList();
    }

    private void requestWave() {
        if (reminderShown || state.tasks.all().stream().allMatch(task -> task.completedAt != null)) {
            launch();
            return;
        }
        reminderShown = true;
        boolean late = !overdueNames().isEmpty();
        VBox card = dialog(late ? "Tugas telat ikut menyerang" : "Ada tugas yang sudah selesai?");
        Button review = button("Cek tugas", "review-tasks", "", () -> {
            closeDialog();
            showTasks();
        });
        review.setCancelButton(true);
        Button play = button("Langsung main", "skip-wave-reminder", "primary", () -> {
            closeDialog();
            launch();
        });
        String hint = late ? "Selesaikan dulu, musuhnya hilang dari wave." : "Kalau ada, centang dulu untuk menambah stok pertahanan.";
        card.getChildren().addAll(label(hint, "secondary"), actions(review, play));
        review.requestFocus();
    }

    private void launch() {
        if (dirty && !save()) {
            return;
        }
        game.setOverdue(overdueNames());
        if (!game.launchWave()) {
            return;
        }
        paused = false;
        reminderShown = false;
        board.setTargets(null, List.of());
        board.setFocusTraversable(false);
        Button pause = button("Jeda", "pause-wave", "hud-button", () -> {
            if (!game.isFinished()) {
                paused = !paused;
                ((Button) scene.lookup("#pause-wave")).setText(paused ? "Lanjutkan" : "Jeda");
            }
        });
        Button tasks = button("Tugas", "battle-tasks", "hud-button", this::showTasks);
        tasks.disableProperty().bind(panelLayer.visibleProperty());
        pause.disableProperty().bind(panelLayer.visibleProperty());
        HBox bar = line(label("Wave " + game.wave(), "hud-label"), hp, spring(), tasks, pause);
        bar.getStyleClass().add("battle-hud");
        show(Screen.BATTLE, bar, territory);
        updateHp();
        render();
        pause.requestFocus();
    }

    void tick(double elapsed) {
        if (screen != Screen.BATTLE || paused || panel != null || shade.isVisible() || !game.waveActive()) {
            return;
        }
        game.update(elapsed);
        updateHp();
        if (game.breach() != null) {
            showQuestion(dialog("Pertahanan darurat"), new MathQuiz(random));
        } else if (game.isFinished()) {
            showResult();
        }
        render();
    }

    private void showQuestion(VBox card, MathQuiz quiz) {
        var question = quiz.current();
        clearDialogContent(card);
        Label step = label("Soal " + quiz.number() + " dari " + MathQuiz.TOTAL, "section-title");
        step.setId("question-step");
        Label equation = label(question.prompt() + " = ?", "equation");
        equation.setId("equation");
        TextField answer = text("", "math-answer", "Ketik angka");
        Label feedback = label("", "form-error");
        Button submit = button("Cek jawaban", "check-answer", "primary", null);
        submit.setDefaultButton(true);
        submit.setOnAction(event -> {
            if (answer.isDisabled()) {
                if (quiz.finished()) {
                    showQuizResult(card, quiz);
                } else {
                    showQuestion(card, quiz);
                }
                return;
            }
            try {
                boolean correct = quiz.answer(Integer.parseInt(answer.getText().strip()));
                feedback.setText(correct ? "Benar." : "Jawaban yang benar " + question.answer() + ".");
                feedback.pseudoClassStateChanged(SUCCESS, correct);
                answer.setDisable(true);
                submit.setText(quiz.finished() ? "Lihat hasil" : "Soal berikutnya");
                submit.requestFocus();
            } catch (NumberFormatException invalid) {
                feedback.setText("Masukkan angka bulat.");
                answer.requestFocus();
            }
        });
        answer.setOnAction(event -> submit.fire());
        card.getChildren().addAll(step, label("Jawab minimal tiga soal dengan benar untuk menghalau musuh.", "secondary"),
            equation, field("Jawaban", answer), feedback, actions(submit));
        answer.requestFocus();
    }

    private void showQuizResult(VBox card, MathQuiz quiz) {
        clearDialogContent(card);
        Button resume = button("Lanjutkan wave", "resume-wave", "primary", () -> {
            game.resolveBreach(quiz.passed());
            updateHp();
            closeDialog();
            if (game.isFinished()) {
                showResult();
            }
        });
        resume.setDefaultButton(true);
        Label outcome = label(quiz.passed() ? "Musuh berhasil dihalau." : "Base kehilangan 2 HP.", "secondary");
        outcome.pseudoClassStateChanged(SUCCESS, quiz.passed());
        card.getChildren().addAll(label(quiz.correct() + " dari 5 jawaban benar", "equation"),
            outcome, actions(resume));
        resume.requestFocus();
    }

    private void showResult() {
        boolean won = game.baseHealth() > 0;
        state.finishBattle(game);
        save();
        VBox card = dialog(won ? "Pertahanan berhasil" : "Base jatuh");
        card.getStyleClass().add(won ? "victory-dialog" : "defeat-dialog");
        Label summary = label("Wave " + game.wave() + ". " + game.defeated() + " musuh dikalahkan. "
            + game.baseHealth() + " HP tersisa", "secondary");
        Button next = button(won ? "Ke persiapan" : "Siapkan ulang", "battle-result-next", "primary", () -> {
            closeDialog();
            showPreparation();
        });
        next.setDefaultButton(true);
        card.getChildren().addAll(summary, label(won ? "Wave berikutnya tersedia."
            : "Menara dan stokmu tetap ada untuk mencoba lagi.", "secondary"), actions(next));
        next.requestFocus();
    }

    private void showGuide() {
        VBox instructions = new VBox(10,
            label("Centang tugas yang sudah selesai untuk mendapat satu stok sesuai kategorinya.", "secondary"),
            label("Stok butuh tugas berumur 10 menit, maksimal 5 per hari.", "secondary"),
            label("Ranjau dipasang di jalan. Menara area menyerang beberapa musuh. Menara tunggal mengikuti satu target.", "secondary"),
            label("Pilih slot kosong untuk membangun atau memindah menara. Upgrade memakai stok kategori menara.", "secondary"),
            label("Musuh pertama yang mencapai base memicu lima soal. Jawab tiga dengan benar untuk menghalaunya.", "secondary"),
            label("Tugas lewat tenggat jadi musuh kuat di wave berikutnya.", "secondary"));
        if (screen == Screen.PREPARATION) {
            showPanel(Panel.GUIDE, "Panduan", panelScroll(instructions), null);
            return;
        }
        VBox card = dialog("Panduan");
        Button close = cancel("Tutup");
        card.getChildren().addAll(instructions, actions(close));
        close.requestFocus();
    }

    private void showPanel(Panel next, String title, Node content, Node initialFocus, Node... actions) {
        boolean battle = screen == Screen.BATTLE;
        if (panel == null) {
            selectBuild(null);
        }
        panel = next;
        map.setDisable(true);
        board.setFocusTraversable(false);
        String closeText = battle ? (paused ? "Kembali ke wave" : "Lanjutkan wave") : "Tutup";
        Button close = button(closeText, "close-panel", battle ? "primary" : "quiet", () -> closePanel(true));
        HBox heading = line(label(title, "screen-title"), spring());
        heading.getChildren().addAll(actions);
        heading.getChildren().add(close);
        VBox card = new VBox(12, heading, content);
        card.setId("territory-panel");
        card.getStyleClass().add("territory-panel");
        card.setMaxWidth(660);
        card.setPrefHeight(next == Panel.TASKS || next == Panel.HISTORY ? 364 : 276);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        VBox.setVgrow(content, Priority.ALWAYS);
        panelLayer.getChildren().setAll(card);
        panelLayer.setVisible(true);
        updateNavigation();
        (initialFocus == null ? close : initialFocus).requestFocus();
    }

    private void closePanel(boolean restoreFocus) {
        if (panel == null) {
            return;
        }
        String openerId = screen == Screen.BATTLE ? "battle-tasks" : panel.openerId;
        panel = null;
        panelLayer.setVisible(false);
        panelLayer.getChildren().clear();
        map.setDisable(false);
        updateNavigation();
        if (restoreFocus) {
            focus(openerId);
        }
    }

    private void show(Screen next, Node top, Node body, Node... bottom) {
        screen = next;
        layout.setTop(top);
        layout.setCenter(body);
        footer.getChildren().setAll(saveNotice);
        footer.getChildren().addAll(bottom);
    }

    private void updateNavigation() {
        if (screen != Screen.PREPARATION) {
            return;
        }
        PseudoClass current = PseudoClass.getPseudoClass("current");
        scene.lookup("#nav-prep").pseudoClassStateChanged(current, panel == null);
        for (Panel page : Panel.values()) {
            scene.lookup("#" + page.openerId).pseudoClassStateChanged(current, panel == page);
        }
    }

    private void focus(String id) {
        Node target = scene.lookup("#" + id);
        if (target != null) {
            target.requestFocus();
        }
    }

    private static Button nav(String text, String id, Runnable action) {
        return button(text, id, "nav-button", action);
    }

    private void updateHp() { hp.setText("Base " + game.baseHealth() + " / " + Game.NYAWA_BASE_MAKS + " HP"); }

    private void render() {
        if (game != null && (screen == Screen.PREPARATION || screen == Screen.BATTLE)) {
            board.drawGame(game, screen == Screen.BATTLE);
        }
    }

    private boolean save() {
        try {
            saves.write(state);
            dirty = false;
            saveNotice.setText("");
            return true;
        } catch (IOException error) {
            dirty = true;
            saveNotice.setText("Perubahan belum tersimpan. Periksa akses folder simpanan.");
            return false;
        }
    }

    private VBox dialog(String title) {
        previousFocus = scene.getFocusOwner();
        Label heading = label(title, "dialog-title");
        heading.setId("dialog-title");
        VBox card = new VBox(12, heading);
        card.setMaxSize(488, Region.USE_PREF_SIZE);
        card.getStyleClass().add("dialog");
        shade.getChildren().setAll(card);
        shade.setVisible(true);
        layout.setDisable(true);
        return card;
    }

    private void closeDialog() {
        shade.setVisible(false);
        shade.getChildren().clear();
        layout.setDisable(false);
        if (previousFocus != null && previousFocus.getScene() == scene) {
            previousFocus.requestFocus();
        }
    }

    private void confirm(String title, String message, String action, Runnable command) {
        VBox card = dialog(title);
        Button cancel = cancel("Batal");
        Button submit = button(action, "confirm-action", "primary", () -> {
            closeDialog();
            command.run();
        });
        card.getChildren().addAll(label(message, "secondary"), actions(cancel, submit));
        cancel.requestFocus();
    }

    private Button cancel(String text) {
        Button button = button(text, "close-dialog", "", this::closeDialog);
        button.setCancelButton(true);
        return button;
    }

    private static void clearDialogContent(VBox card) {
        card.getChildren().remove(1, card.getChildren().size());
    }

    private static HBox line(Node... nodes) {
        HBox row = new HBox(8, nodes);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static HBox listRow(Node... nodes) {
        HBox row = line(nodes);
        row.getStyleClass().add("list-row");
        return row;
    }

    private static HBox actions(Node... nodes) {
        HBox row = line(nodes);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    private static Region spring() {
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        return space;
    }

    private static VBox field(String name, Node input) {
        Label label = label(name, "field-label");
        label.setLabelFor(input);
        return new VBox(4, label, input);
    }

    private static ScrollPane panelScroll(Node content) {
        ScrollPane pane = new ScrollPane(content);
        pane.setId("panel-scroll");
        pane.getStyleClass().add("panel-scroll");
        pane.setMinHeight(0);
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return pane;
    }

    private static TextField text(String value, String id, String prompt) {
        TextField field = new TextField(value);
        field.setPromptText(prompt);
        field.setId(id);
        return field;
    }

    private static Label label(String text, String style) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add(style);
        return label;
    }

    private static Button button(String text, String id, String style, Runnable command) {
        Button button = new Button(text);
        button.setId(id);
        if (!style.isEmpty()) {
            button.getStyleClass().add(style);
        }
        if (command != null) {
            button.setOnAction(event -> command.run());
        }
        return button;
    }

    Game game() { return game; }
    GameState state() { return state; }
    Scene scene() { return scene; }
    Board board() { return board; }
    Stage window() { return window; }
}

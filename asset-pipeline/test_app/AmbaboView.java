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
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.stage.Stage;

final class AmbaboView {
    private static final int GOAL = 5;
    private static final Locale INDONESIAN = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", INDONESIAN);
    private static final DateTimeFormatter DUE = DateTimeFormatter.ofPattern("d MMM, HH:mm", INDONESIAN);
    private enum Screen { MENU, TASKS, HISTORY, PREPARATION, BATTLE }

    private final Sprites sprites;
    private final SaveManager saves;
    private final Random random;
    private final ZoneId zone = ZoneId.systemDefault();
    private final BorderPane layout = new BorderPane();
    private final StackPane root = new StackPane(layout);
    private final StackPane shade = new StackPane();
    private final Pane map = new Pane();
    private final Board board;
    private final Label saveNotice = label("", "save-notice");
    private final Label daily = label("", "secondary");
    private final ProgressBar progress = new ProgressBar();
    private final Label taskStock = label("", "secondary");
    private final Label taskNotice = label("", "secondary");
    private final Label placementNote = label("", "secondary");
    private final Label hp = label("", "hud-label");
    private final EnumMap<Game.Defense, ToggleButton> stockButtons = new EnumMap<>(Game.Defense.class);
    private Scene scene;
    private Stage window;
    private Node previousFocus;
    private Screen screen;
    private GameState state;
    private Game game;
    private Game.Defense pendingBuild;
    private GameState.Build moving;
    private LocalDate taskDay;
    private boolean corrupted;
    private boolean dirty;
    private boolean paused;
    private boolean reminderShown;

    AmbaboView(Sprites sprites, SaveManager saves, Random random) {
        this.sprites = sprites;
        this.saves = saves;
        this.random = random;
        board = new Board(sprites);
    }

    void show(Stage stage, File folder, boolean verify) {
        window = stage;
        root.getStyleClass().add("ambabo");
        shade.getStyleClass().add("shade");
        shade.setVisible(false);
        root.getChildren().add(shade);
        saveNotice.visibleProperty().bind(saveNotice.textProperty().isNotEmpty());
        saveNotice.managedProperty().bind(saveNotice.visibleProperty());
        layout.setBottom(saveNotice);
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
        scene.getStylesheets().add(new File(folder, "ambabo.css").toURI().toString());
        showMenu();
        window.setTitle("Projek Ambabo");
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
            Platform.runLater(() -> AmbaboCheck.run(this, saves));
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
                if (screen == Screen.TASKS && !shade.isVisible() && now - lastDayCheck > 1_000_000_000L) {
                    lastDayCheck = now;
                    if (!LocalDate.now(zone).equals(taskDay)) {
                        showTasks();
                    }
                }
            }
        };
        window.setOnHidden(event -> timer.stop());
        timer.start();
    }

    private void setupBoard() {
        map.getChildren().add(board);
        map.setMinSize(0, 0);
        map.setId("battlefield");
        board.setId("game-board");
        board.setManaged(false);
        board.widthProperty().bind(map.widthProperty());
        board.heightProperty().bind(map.heightProperty());
        board.widthProperty().addListener(event -> render());
        board.heightProperty().addListener(event -> render());
        board.focusedProperty().addListener(event -> render());
        board.setAccessibleText("Peta pertahanan. Pilih titik dengan tombol arah, lalu tekan Enter.");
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
                case LEFT, UP -> board.moveTarget(-1);
                case RIGHT, DOWN -> board.moveTarget(1);
                case ENTER, SPACE -> place(board.selectedTarget());
                case ESCAPE -> selectBuild(null);
                default -> { return; }
            }
            render();
            event.consume();
        });
    }

    private void showMenu() {
        VBox menu = new VBox(16, label("Projek Ambabo", "menu-title"),
            label("Selesaikan tugas, bangun pertahanan, lalu mulai wave.", "secondary"));
        menu.setAlignment(Pos.CENTER);
        Button resume = button("Lanjutkan", "continue", "primary", this::showTasks);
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
        show(Screen.MENU, menu);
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
        showTasks();
    }

    private void showTasks() {
        taskDay = LocalDate.now(zone);
        Button add = button("Tambah tugas", "add-task", "", () -> editTask(null));
        Button next = button("Ke persiapan", "to-preparation", "primary", this::showPreparation);
        progress.setMaxWidth(Double.MAX_VALUE);
        daily.setId("daily-count");
        taskNotice.setText("");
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
        showList(Screen.TASKS, line(label("Tugas hari ini", "screen-title"), spring(), add, next), rows,
            new VBox(4, daily, progress, taskStock, taskNotice));
    }

    private void updateTaskSummary() {
        long completed = state.tasks.completedOn(LocalDate.now(zone), zone);
        daily.setText(completed + " selesai hari ini. Target saran " + GOAL + " tugas.");
        progress.setProgress(Math.min(1, (double) completed / GOAL));
        taskStock.setText("Stok ranjau " + state.inventory.count(Game.Defense.CLEAN)
            + ", menara area " + state.inventory.count(Game.Defense.ASSIGNMENT)
            + ", menara tunggal " + state.inventory.count(Game.Defense.PRIBADI));
    }

    private HBox taskRow(Task task) {
        CheckBox done = new CheckBox();
        done.setId("task-" + task.id);
        done.setAccessibleText("Tugas selesai: " + task.name);
        done.setSelected(task.completedAt != null);
        Label name = label(task.name, "task-name");
        String info = task.category.label + (task.deadline == null ? "" : ", tenggat " + DUE.format(task.deadline));
        VBox summary = new VBox(3, name, label(info, "secondary"));
        if (!task.criteria.isBlank()) {
            summary.getChildren().add(label("Selesai jika " + task.criteria, "secondary"));
        }
        HBox.setHgrow(summary, Priority.ALWAYS);
        var edit = button("Ubah", "edit-" + task.id, "quiet", () -> editTask(task));
        var doneStyle = PseudoClass.getPseudoClass("done");
        done.setOnAction(event -> {
            state.tasks.setDone(task, done.isSelected(), Instant.now());
            taskNotice.setText(task.rewardSpent ? "Stok dari tugas ini sudah terpakai."
                : (done.isSelected() ? "Satu stok ditambahkan." : "Satu stok ditarik."));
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
                    state.tasks.setDone(task, false, Instant.now());
                    save();
                    showHistory();
                });
                Button edit = button("Ubah", "edit-" + task.id, "quiet", () -> editTask(task));
                group.getChildren().add(listRow(summary, reopen, edit));
            }
        }
        VBox rows = new VBox(16);
        rows.getChildren().addAll(grouped.values());
        if (grouped.isEmpty()) {
            rows.getChildren().add(label("Tugas yang selesai akan muncul di sini.", "empty-state"));
        }
        showList(Screen.HISTORY, label("Riwayat tugas", "screen-title"), rows, null);
    }

    private void showList(Screen page, Node title, Node rows, Node summary) {
        ScrollPane list = scroll(rows);
        VBox.setVgrow(list, Priority.ALWAYS);
        VBox body = new VBox(16, title);
        if (summary != null) {
            body.getChildren().add(summary);
        }
        body.getChildren().add(list);
        body.setMaxWidth(850);
        body.getStyleClass().add("page");
        show(page, new StackPane(body));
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
        TextField date = text(deadline == null ? "" : deadline.toLocalDate().toString(), "task-date-input", "TTTT-BB-HH");
        TextField time = text(deadline == null ? "" : deadline.toLocalTime().toString(), "task-time-input", "JJ:MM");
        VBox dateField = field("Tanggal tenggat", date);
        VBox timeField = field("Jam tenggat", time);
        HBox.setHgrow(dateField, Priority.ALWAYS);
        HBox.setHgrow(timeField, Priority.ALWAYS);
        Label error = label("", "form-error");

        Button submit = button("Simpan tugas", "save-task", "primary", () -> {
            try {
                LocalDateTime due = null;
                if (!date.getText().isBlank()) {
                    LocalTime end = time.getText().isBlank() ? LocalTime.of(23, 59) : LocalTime.parse(time.getText().strip());
                    due = LocalDate.parse(date.getText().strip()).atTime(end);
                } else if (!time.getText().isBlank()) {
                    error.setText("Isi tanggal untuk menetapkan jam tenggat.");
                    return;
                }
                Task edited = adding ? new Task(UUID.randomUUID(), name.getText().strip(), category.getValue()) : task;
                edited.name = name.getText().strip();
                edited.category = category.getValue();
                edited.description = description.getText().strip();
                edited.criteria = criteria.getText().strip();
                edited.deadline = due;
                if (adding) {
                    state.tasks.add(edited);
                }
                save();
                closeDialog();
                refreshTaskScreen();
            } catch (DateTimeException invalid) {
                error.setText("Gunakan tanggal seperti 2026-11-29 dan jam seperti 17:30.");
            }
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
                        refreshTaskScreen();
                    });
            });
            buttons.getChildren().addAll(0, List.of(delete, spring()));
        }
        card.getChildren().addAll(field("Nama tugas", name), field("Kategori", category),
            field("Deskripsi (opsional)", description), field("Kriteria selesai (opsional)", criteria),
            line(dateField, timeField), error, buttons);
        name.requestFocus();
    }

    private void refreshTaskScreen() {
        if (screen == Screen.HISTORY) {
            showHistory();
        } else {
            showTasks();
        }
    }

    private void showPreparation() {
        Game previous = game;
        game = new Game(new Road(state.seed()), sprites.animation("skeleton", "death", "east").duration(),
            sprites.animation("slime", "death", "east").duration(), state.wave());
        state.prepare(game);
        if (previous == null || previous.road().seed() != state.seed()) {
            board.setMap(game);
        }
        board.setFocusTraversable(true);
        pendingBuild = null;
        moving = null;
        board.setTargets(null, List.of());

        VBox stocks = new VBox(6);
        stockButtons.clear();
        for (Game.Defense type : Game.Defense.values()) {
            int count = state.inventory.count(type);
            ToggleButton item = new ToggleButton(defenseName(type) + " (" + count + ")");
            item.setId("stock-" + type.name().toLowerCase(Locale.ROOT));
            item.setMaxWidth(Double.MAX_VALUE);
            item.getStyleClass().add("stock-button");
            item.setDisable(count < Inventory.BUILD_COST);
            item.setOnAction(event -> selectBuild(pendingBuild == type ? null : type));
            stockButtons.put(type, item);
            stocks.getChildren().add(item);
        }

        ListView<GameState.Build> towers = new ListView<>();
        towers.setId("towers");
        towers.getItems().setAll(state.defenses().stream().filter(build -> build.type() != Game.Defense.CLEAN).toList());
        towers.setPrefHeight(106);
        towers.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(GameState.Build build, boolean empty) {
                super.updateItem(build, empty);
                setText(empty ? null : defenseName(build.type()) + " Lv " + build.level() + ", slot "
                    + game.placement().findSlot(build.col(), build.row()).nomor);
            }
        });
        Button relocate = button("Pindah", "relocate-tower", "", () -> {
            selectBuild(null);
            moving = towers.getSelectionModel().getSelectedItem();
            showTargets(moving.type(), "Pilih slot kosong untuk memindahkan menara.");
        });
        Button upgrade = button("Upgrade", "upgrade-tower", "", () -> {
            if (state.upgrade(towers.getSelectionModel().getSelectedItem())) {
                save();
                showPreparation();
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
        Button start = button("Mulai wave " + state.wave(), "start-wave", "primary", this::requestWave);
        start.setMaxWidth(Double.MAX_VALUE);
        placementNote.setText(preparationHint());
        Button changeMap = button("Ganti peta", "change-map", "", this::changeMap);
        VBox side = new VBox(10, label("Persiapan", "screen-title"),
            line(label("Seed " + state.seed(), "secondary"), spring(), changeMap),
            label("Jalur masuk " + WaveManager.entrances(state.wave()).toLowerCase(INDONESIAN), "secondary"),
            label("Stok pertahanan", "section-title"), stocks, label("Menara terpasang", "section-title"),
            towers, line(relocate, upgrade), placementNote, start);
        side.getStyleClass().add("prep-controls");
        ScrollPane sidebar = scroll(side);
        sidebar.setPrefWidth(282);
        sidebar.setMinWidth(250);
        detachMap();
        HBox body = new HBox(sidebar, map);
        HBox.setHgrow(map, Priority.ALWAYS);
        show(Screen.PREPARATION, body);
        render();
    }

    private void changeMap() {
        if (state.changeMap(game, random.nextInt(1000, 10_000))) {
            save();
            showPreparation();
            placementNote.setText("Peta diganti. Cek posisi pertahanan sebelum mulai.");
        } else {
            placementNote.setText("Belum ada peta lain yang muat semua pertahanan.");
        }
    }

    private String preparationHint() {
        boolean hasStock = stockButtons.values().stream().anyMatch(button -> !button.isDisabled());
        return hasStock ? "Pilih stok, lalu klik titik di peta."
            : "Pilih menara terpasang untuk memindahkannya.";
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
        placementNote.setText(type != null && sites.isEmpty() ? "Semua titik pemasangan sudah terisi." : hint);
        if (!sites.isEmpty()) {
            board.requestFocus();
        }
        render();
    }

    private void place(Game.Site site) {
        if (screen != Screen.PREPARATION || shade.isVisible() || site == null) {
            return;
        }
        boolean changed = moving != null ? state.relocate(game, moving, site) : state.build(game, site, pendingBuild);
        if (changed) {
            String text = moving != null ? "Menara dipindah." : "Pertahanan terpasang.";
            save();
            showPreparation();
            placementNote.setText(text);
        }
    }

    private void requestWave() {
        if (reminderShown || state.tasks.all().stream().allMatch(task -> task.completedAt != null)) {
            launch();
            return;
        }
        reminderShown = true;
        VBox card = dialog("Ada tugas yang sudah selesai?");
        Button review = button("Cek tugas", "review-tasks", "", () -> {
            closeDialog();
            showTasks();
        });
        review.setCancelButton(true);
        Button play = button("Langsung main", "skip-wave-reminder", "primary", () -> {
            closeDialog();
            launch();
        });
        card.getChildren().addAll(label("Kalau ada, centang dulu untuk menambah stok pertahanan.", "secondary"), actions(review, play));
        review.requestFocus();
    }

    private void launch() {
        if (dirty && !save()) {
            return;
        }
        if (!game.launchWave()) {
            return;
        }
        paused = false;
        reminderShown = false;
        board.setTargets(null, List.of());
        board.setFocusTraversable(false);
        detachMap();
        Button pause = button("Jeda", "pause-wave", "hud-button", () -> {
            if (!game.isFinished()) {
                paused = !paused;
                ((Button) scene.lookup("#pause-wave")).setText(paused ? "Lanjutkan" : "Jeda");
            }
        });
        HBox bar = line(label("Wave " + game.wave(), "hud-label"), hp, spring(), pause);
        bar.getStyleClass().add("battle-hud");
        show(Screen.BATTLE, new BorderPane(map, bar, null, null, null));
        updateHp();
        render();
    }

    void tick(double elapsed) {
        if (screen != Screen.BATTLE || paused || shade.isVisible() || !game.waveActive()) {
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
                answer.setDisable(true);
                submit.setText(quiz.finished() ? "Lihat hasil" : "Soal berikutnya");
                submit.requestFocus();
            } catch (NumberFormatException invalid) {
                feedback.setText("Masukkan angka bulat.");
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
        card.getChildren().addAll(label(quiz.correct() + " dari 5 jawaban benar", "equation"),
            label(quiz.passed() ? "Musuh berhasil dihalau." : "Base kehilangan 2 HP.", "secondary"), actions(resume));
        resume.requestFocus();
    }

    private void showResult() {
        boolean won = game.baseHealth() > 0;
        state.finishBattle(game);
        save();
        VBox card = dialog(won ? "Pertahanan berhasil" : "Base jatuh");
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
        VBox card = dialog("Panduan");
        Button close = cancel("Tutup");
        card.getChildren().addAll(
            label("Centang tugas yang sudah selesai untuk mendapat satu stok sesuai kategorinya.", "secondary"),
            label("Ranjau dipasang di jalan. Menara area menyerang beberapa musuh. Menara tunggal mengikuti satu target.", "secondary"),
            label("Pilih slot kosong untuk membangun atau memindah menara. Upgrade memakai stok kategori menara.", "secondary"),
            label("Musuh pertama yang mencapai base memicu lima soal. Jawab tiga dengan benar untuk menghalaunya.", "secondary"),
            actions(close));
        close.requestFocus();
    }

    private void show(Screen next, Node body) {
        screen = next;
        layout.setCenter(body);
        if (next == Screen.MENU || next == Screen.BATTLE) {
            layout.setTop(null);
        } else {
            HBox header = line(label("Ambabo", "brand"), spring(),
                nav("Tugas", "nav-tasks", Screen.TASKS, this::showTasks),
                nav("Persiapan", "nav-prep", Screen.PREPARATION, this::showPreparation),
                nav("Riwayat", "nav-history", Screen.HISTORY, this::showHistory),
                button("Beranda", "nav-menu", "nav-button", this::showMenu));
            header.getStyleClass().add("header");
            layout.setTop(header);
        }
    }

    private Button nav(String text, String id, Screen page, Runnable action) {
        Button button = button(text, id, "nav-button", action);
        button.pseudoClassStateChanged(PseudoClass.getPseudoClass("current"), screen == page);
        return button;
    }

    private void detachMap() {
        if (map.getParent() instanceof HBox old) {
            old.getChildren().remove(map);
        } else if (map.getParent() instanceof BorderPane old) {
            old.setCenter(null);
        }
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

    private static ScrollPane scroll(Node content) {
        ScrollPane pane = new ScrollPane(content);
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

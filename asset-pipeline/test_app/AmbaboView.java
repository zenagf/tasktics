import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;

final class AmbaboView {
    private static final int TASK_GOAL = 5;
    private static final double TASK_WIDTH = 360;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("id-ID"));

    private final Sprites sprites;
    private final Board board;
    private final Random random;
    private final boolean animateTransitions;
    private final ArrayList<Task> tasks = new ArrayList<>();
    private final EnumMap<Game.Defense, ToggleButton> stockButtons = new EnumMap<>(Game.Defense.class);

    private final BorderPane layout = new BorderPane();
    private final StackPane root = new StackPane(layout);
    private final StackPane battlefield = new StackPane();
    private final StackPane overlay = new StackPane();
    private final VBox taskPanel = new VBox(13);
    private final VBox taskGroups = new VBox(12);
    private final VBox arsenal = new VBox(6);
    private final HBox footer = new HBox(16);
    private final Label progressText = label("", "task-progress", "task-progress");
    private final ProgressBar progress = new ProgressBar(0);
    private final Label note = label("", "placement-note", "placement-note");
    private final Label waveLabel = label("", "wave-label", "");
    private final Label hp = label("", "hp-label", "");
    private final Label prepStage = label("", "prep-stage", "");
    private final Label taskNote = label("Centang tugas untuk mendapat stok sesuai kategori.", "task-note", "task-note");
    private final Button start = button("Mulai wave", "start-wave", "gold");
    private final Button pause = button("Jeda", "pause-wave", "dark-button");
    private final DoubleProperty panelWidth = new SimpleDoubleProperty(TASK_WIDTH);
    private Scene scene;
    private Timeline transition;
    private Game game;
    private Game.Defense selected;
    private boolean paused;
    private boolean waveReminderShown;
    private MathQuiz quiz;
    private VBox dialog;
    private Node previousFocus;

    AmbaboView(Sprites sprites, boolean verify) {
        this.sprites = sprites;
        animateTransitions = !verify;
        random = verify ? new Random(1000) : new Random();
        board = new Board(sprites);
        tasks.add(new Task("Rapikan meja", Game.Defense.CLEAN, null));
        tasks.add(new Task("Cuci botol minum", Game.Defense.CLEAN, null));
        tasks.add(new Task("Kerjakan tugas kuliah", Game.Defense.ASSIGNMENT, null));
        tasks.add(new Task("Cek tenggat tugas", Game.Defense.ASSIGNMENT, null));
        tasks.add(new Task("Atur jadwal belajar", Game.Defense.PRIBADI, null));
        reset(verify ? 1000 : random.nextInt(1000, 10000));
    }

    void show(Stage window, File folder, boolean verify) {
        root.getStyleClass().add("ambabo");
        overlay.getStyleClass().add("shade");
        overlay.setVisible(false);
        root.getChildren().add(overlay);
        layout.setCenter(battlefield);
        buildBattlefield();
        buildTasks();
        buildArsenal();

        start.setOnAction(event -> requestWaveStart());
        pause.setOnAction(event -> togglePause());
        footer.getStyleClass().add("game-footer");
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getChildren().addAll(arsenal, spring(), start);
        layout.setTop(buildHeader());
        layout.setLeft(taskPanel);
        layout.setBottom(footer);
        refreshTasks();
        refreshControls();

        scene = new Scene(root, 1180, 740);
        scene.getStylesheets().add(new File(folder, "ambabo.css").toURI().toString());
        window.setScene(scene);
        window.setMinWidth(940);
        window.setMinHeight(665);
        window.setTitle("Projek Ambabo");
        window.show();
        if (verify) {
            Platform.runLater(() -> AmbaboCheck.run(this));
        } else {
            AnimationTimer timer = new AnimationTimer() {
                private long previous;

                @Override public void handle(long now) {
                    if (previous != 0) {
                        tick(Math.min(40, (now - previous) / 1_000_000.0));
                    }
                    previous = now;
                }
            };
            window.setOnHidden(event -> timer.stop());
            timer.start();
        }
    }

    private HBox buildHeader() {
        Label title = label("Projek Ambabo", "game-title", "");
        Button guide = button("Panduan", "open-guide", "dark-button");
        guide.setOnAction(event -> showGuide());
        HBox header = new HBox(18, title, spring(), prepStage, guide);
        header.getStyleClass().add("game-header");
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private void buildTasks() {
        taskPanel.setId("task-panel");
        taskPanel.getStyleClass().add("task-panel");
        taskPanel.minWidthProperty().bind(panelWidth);
        taskPanel.prefWidthProperty().bind(panelWidth);
        taskPanel.maxWidthProperty().bind(panelWidth);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(taskPanel.widthProperty());
        clip.heightProperty().bind(taskPanel.heightProperty());
        taskPanel.setClip(clip);

        Button add = button("Tambah tugas", "add-task", "paper-button");
        add.setOnAction(event -> editTask(null));
        HBox heading = new HBox(10, label("Daftar tugas", "paper-title", ""), spring(), add);
        heading.setAlignment(Pos.CENTER_LEFT);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setAccessibleText("Progres tugas");
        VBox meter = new VBox(7, progressText, progress, taskNote);
        ScrollPane scroll = new ScrollPane(taskGroups);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("task-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        taskPanel.getChildren().addAll(heading, meter, scroll);
    }

    private void buildBattlefield() {
        battlefield.setId("battlefield");
        battlefield.setMinSize(0, 0);
        Pane surface = new Pane(board);
        surface.setMinSize(0, 0);
        board.setId("game-board");
        board.setManaged(false);
        board.widthProperty().bind(surface.widthProperty());
        board.heightProperty().bind(surface.heightProperty());
        board.widthProperty().addListener(event -> render());
        board.heightProperty().addListener(event -> render());
        board.focusedProperty().addListener(event -> render());
        board.setAccessibleText("Peta. Pilih stok, arahkan dengan tombol panah, lalu tekan Enter untuk memasang.");
        board.setOnMouseMoved(event -> {
            Game.Site target = board.targetAt(event.getX(), event.getY());
            board.setCursor(target == null ? Cursor.DEFAULT : Cursor.HAND);
            board.hover(target);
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
                case ESCAPE -> {
                    selected = null;
                    updateStock(defaultHint());
                }
                default -> { return; }
            }
            render();
            event.consume();
        });

        HBox hud = new HBox(15, waveLabel, hp);
        hud.setFillHeight(false);
        hud.setAlignment(Pos.CENTER_LEFT);
        hud.getStyleClass().add("wave-hud");
        HBox rail = new HBox(12, hud, spring(), pause);
        rail.setAlignment(Pos.TOP_LEFT);
        rail.setPickOnBounds(false);
        rail.setMaxHeight(Region.USE_PREF_SIZE);
        rail.visibleProperty().bind(waveLabel.visibleProperty());
        waveLabel.setVisible(false);
        StackPane.setAlignment(rail, Pos.TOP_CENTER);
        StackPane.setMargin(rail, new Insets(16, 18, 0, 18));
        battlefield.getChildren().addAll(surface, rail);
    }

    private void buildArsenal() {
        HBox row = new HBox(8, label("Stok", "stock-label", ""));
        row.setAlignment(Pos.CENTER_LEFT);
        for (Game.Defense defense : Game.Defense.values()) {
            Label title = label(defense.label, "stock-name", "");
            Label role = label(defense.role, "stock-role", "");
            Label count = label("0", "stock-count", "stock-count-" + key(defense));
            title.setWrapText(false);
            role.setWrapText(false);
            count.setWrapText(false);
            VBox copy = new VBox(2, title, role);
            copy.setMaxHeight(Region.USE_PREF_SIZE);
            HBox graphic = new HBox(8, portrait(defense), copy, count);
            graphic.setFillHeight(false);
            graphic.setAlignment(Pos.CENTER_LEFT);
            ToggleButton button = new ToggleButton();
            button.setId("stock-" + key(defense));
            button.setGraphic(graphic);
            button.getStyleClass().add("stock-button");
            button.setOnAction(event -> {
                selected = selected == defense ? null : defense;
                updateStock(defaultHint());
                if (selected != null) {
                    board.requestFocus();
                }
            });
            stockButtons.put(defense, button);
            row.getChildren().add(button);
        }
        arsenal.getStyleClass().add("arsenal");
        arsenal.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        arsenal.getChildren().addAll(row, note);
        StackPane.setAlignment(arsenal, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(arsenal, new Insets(0, 18, 15, 0));
    }

    private ImageView portrait(Game.Defense defense) {
        var image = sprites.get(defense.sprite).pixels();
        int left = (int) image.getWidth(), top = (int) image.getHeight(), right = 0, bottom = 0;
        var pixels = image.getPixelReader();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((pixels.getArgb(x, y) >>> 24) > 30) {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        ImageView portrait = new ImageView(image);
        if (left <= right && top <= bottom) {
            portrait.setViewport(new javafx.geometry.Rectangle2D(left, top, right - left + 1, bottom - top + 1));
        }
        portrait.setFitWidth(27);
        portrait.setFitHeight(31);
        portrait.setPreserveRatio(true);
        return portrait;
    }

    private void refreshTasks() {
        taskGroups.getChildren().clear();
        for (Game.Defense defense : Game.Defense.values()) {
            Label title = label(defense.label, "category-title", "");
            VBox section = new VBox(4, title);
            for (int i = 0; i < tasks.size(); i++) {
                Task task = tasks.get(i);
                if (task.defense == defense) {
                    section.getChildren().add(taskRow(task, i));
                }
            }
            taskGroups.getChildren().add(section);
        }
        updateProgress();
    }

    private HBox taskRow(Task task, int index) {
        CheckBox done = new CheckBox();
        done.setId("task-check-" + index);
        done.setAccessibleText("Tandai selesai: " + task.name);
        done.setSelected(task.done);
        Label name = label(task.name, "task-name", "");
        name.setWrapText(true);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        name.getStyleClass().add(task.done ? "done" : "pending");
        Button edit = button("Ubah", "task-edit-" + index, "edit-button");
        edit.setAccessibleText("Ubah tugas: " + task.name);
        edit.setOnAction(event -> editTask(task));
        HBox row = new HBox(8, done, name);
        row.getStyleClass().add("task-row");
        row.setAlignment(Pos.CENTER_LEFT);
        if (task.due != null) {
            row.getChildren().add(label(DATE.format(task.due), "task-date", ""));
        }
        row.getChildren().add(edit);
        done.setOnAction(event -> {
            task.done = done.isSelected();
            name.getStyleClass().removeAll("done", "pending");
            name.getStyleClass().add(task.done ? "done" : "pending");
            if (task.rewardSpent) {
                taskNote.setText(task.done ? "Tugas selesai. Stok dari tugas ini sudah terpakai."
                    : "Tugas dibuka kembali. Stoknya sudah terpakai.");
            } else {
                taskNote.setText(task.done ? "+1 " + task.defense.label + " masuk stok."
                    : "1 " + task.defense.label + " ditarik dari stok.");
            }
            updateProgress();
            updateStock(defaultHint());
        });
        return row;
    }

    private void updateProgress() {
        long done = tasks.stream().filter(task -> task.done).count();
        progressText.setText(done + " selesai  ·  Target saran " + TASK_GOAL + " tugas");
        progress.setProgress(Math.min(1, (double) done / TASK_GOAL));
    }

    private void editTask(Task task) {
        boolean adding = task == null;
        VBox card = openDialog(adding ? "Tambah tugas" : "Ubah tugas");
        TextField name = new TextField(adding ? "" : task.name);
        name.setId("task-name-input");
        name.setPromptText("Misalnya, revisi diagram UML");
        ComboBox<Game.Defense> category = new ComboBox<>();
        category.setId("task-category-input");
        category.getItems().setAll(Game.Defense.values());
        category.setPromptText("Pilih kategori");
        category.setValue(adding ? null : task.defense);
        category.setMaxWidth(Double.MAX_VALUE);
        category.setDisable(!adding && task.done);
        DatePicker date = new DatePicker(adding ? null : task.due);
        date.setId("task-date-input");
        date.setPromptText("Opsional");
        date.setEditable(false);
        date.setMaxWidth(Double.MAX_VALUE);
        Button save = button("Simpan tugas", "save-task", "gold");
        save.setDefaultButton(true);
        save.disableProperty().bind(Bindings.createBooleanBinding(
            () -> name.getText().isBlank() || category.getValue() == null, name.textProperty(), category.valueProperty()));
        save.setOnAction(event -> {
            if (adding) {
                tasks.add(new Task(name.getText().strip(), category.getValue(), date.getValue()));
            } else {
                task.name = name.getText().strip();
                task.defense = category.getValue();
                task.due = date.getValue();
            }
            refreshTasks();
            closeDialog();
        });
        Button cancel = closeButton("Batal");
        card.getChildren().addAll(field("Nama tugas", name), field("Kategori", category),
            field("Tenggat", date), actions(cancel, save));
        allowEscape(card);
        name.requestFocus();
    }

    private void showGuide() {
        VBox card = openDialog("Panduan");
        card.getChildren().add(label("Lindungi base selama 3 wave. Centang tugas untuk mengisi stok, lalu klik titik yang disorot untuk memasang pertahanan.", "dialog-copy", ""));
        for (Game.Defense defense : Game.Defense.values()) {
            String detail = switch (defense) {
                case CLEAN -> "Ranjau sekali pakai di jalan. Menyerang musuh di sekitarnya.";
                case ASSIGNMENT -> "Tower yang menembak beberapa musuh dalam jangkauan.";
                case PRIBADI -> "Tower yang fokus pada satu musuh dalam jangkauan.";
            };
            String title = switch (defense) {
                case CLEAN -> defense.label + " (Clean)";
                case ASSIGNMENT -> defense.label + " (Assignment)";
                case PRIBADI -> defense.label;
            };
            card.getChildren().add(new VBox(3, label(title, "guide-name", ""), label(detail, "dialog-copy", "")));
        }
        card.getChildren().add(label("Jika musuh mencapai base, jawab minimal 3 dari 5 soal dengan benar untuk menghalaunya.", "dialog-copy", ""));
        Button close = closeButton("Tutup panduan");
        card.getChildren().add(actions(close));
        allowEscape(card);
        close.requestFocus();
    }

    private void requestWaveStart() {
        Task pending = tasks.stream().filter(task -> !task.done).findFirst().orElse(null);
        if (waveReminderShown || pending == null) {
            startWave();
            return;
        }

        waveReminderShown = true;
        VBox card = openDialog("Ada tugas yang sudah selesai?");
        Label copy = label("Kalau ada, centang dulu untuk menambah stok pertahanan.", "dialog-copy", "");
        Button review = button("Cek tugas", "review-tasks", "paper-button");
        review.setDefaultButton(true);
        review.setCancelButton(true);
        review.setOnAction(event -> {
            closeDialog();
            taskGroups.lookup("#task-check-" + tasks.indexOf(pending)).requestFocus();
        });
        Button play = button("Langsung main", "skip-wave-reminder", "gold");
        play.setOnAction(event -> {
            closeDialog();
            startWave();
        });
        card.getChildren().addAll(copy, actions(review, play));
        review.requestFocus();
    }

    private void startWave() {
        if (!game.launchWave()) {
            return;
        }
        paused = false;
        layout.setTop(null);
        layout.setBottom(null);
        footer.getChildren().remove(arsenal);
        arsenal.getStyleClass().add("battle-arsenal");
        battlefield.getChildren().add(arsenal);
        waveLabel.setVisible(true);
        updateWaveLabels();

        if (transition != null) {
            transition.stop();
        }
        taskPanel.setMouseTransparent(true);
        taskPanel.setDisable(true);
        if (animateTransitions) {
            transition = new Timeline(new KeyFrame(Duration.millis(190),
                new KeyValue(panelWidth, 0, Interpolator.EASE_BOTH),
                new KeyValue(taskPanel.opacityProperty(), 0, Interpolator.EASE_OUT)));
            transition.setOnFinished(event -> layout.setLeft(null));
            transition.play();
        } else {
            layout.setLeft(null);
        }
        pause.requestFocus();
        refreshControls();
    }

    private void showPreparation() {
        waveReminderShown = false;
        if (transition != null) {
            transition.stop();
        }
        battlefield.getChildren().remove(arsenal);
        arsenal.getStyleClass().remove("battle-arsenal");
        if (!footer.getChildren().contains(arsenal)) {
            footer.getChildren().addFirst(arsenal);
        }
        layout.setTop(buildHeader());
        layout.setBottom(footer);
        layout.setLeft(taskPanel);
        panelWidth.set(TASK_WIDTH);
        taskPanel.setOpacity(1);
        taskPanel.setDisable(false);
        taskPanel.setMouseTransparent(false);
        waveLabel.setVisible(false);
        refreshControls();
        start.requestFocus();
    }

    private void togglePause() {
        if (game.waveActive() && quiz == null) {
            paused = !paused;
            refreshControls();
        }
    }

    void tick(double elapsed) {
        if (!game.waveActive() || paused || quiz != null || dialog != null) {
            return;
        }
        game.update(elapsed);
        if (game.breach() != null) {
            showQuiz();
        } else if (game.isFinished()) {
            showResult();
        } else if (!game.waveActive()) {
            showPreparation();
        }
        render();
    }

    private void showQuiz() {
        quiz = new MathQuiz(random);
        VBox card = openDialog("Musuh mencapai base!");
        showQuestion(card);
    }

    private void showQuestion(VBox card) {
        var question = quiz.current();
        replaceDialogContent(card);
        Label steps = label("Soal " + quiz.number() + " dari " + MathQuiz.TOTAL, "question-step", "question-step");
        Label rule = label("Benar minimal 3 untuk menghalau musuh. Jika gagal, base kehilangan 2 HP.", "dialog-copy", "");
        Label equation = label(question.prompt() + " = ?", "equation", "equation");
        TextField answer = new TextField();
        answer.setId("math-answer");
        answer.setPromptText("Ketik angka");
        Label feedback = label("", "feedback", "answer-feedback");
        Button submit = button("Cek jawaban", "check-answer", "gold");
        submit.setDefaultButton(true);
        submit.setOnAction(event -> {
            if (answer.isDisabled()) {
                if (quiz.finished()) {
                    showQuizResult(card);
                } else {
                    showQuestion(card);
                }
                return;
            }
            int number;
            try {
                number = Integer.parseInt(answer.getText().strip());
            } catch (NumberFormatException ex) {
                feedback.setText("Masukkan jawaban berupa angka bulat.");
                answer.requestFocus();
                return;
            }
            boolean correct = quiz.answer(number);
            feedback.setText(correct ? "Benar." : "Jawaban yang benar adalah " + question.answer() + ".");
            answer.setDisable(true);
            submit.setText(quiz.finished() ? "Lihat hasil" : "Soal berikutnya");
            submit.requestFocus();
        });
        answer.setOnAction(event -> submit.fire());
        card.getChildren().addAll(steps, rule, equation, field("Jawaban", answer), feedback, actions(submit));
        answer.requestFocus();
    }

    private void showQuizResult(VBox card) {
        replaceDialogContent(card);
        boolean passed = quiz.passed();
        Label result = label(quiz.correct() + " dari " + MathQuiz.TOTAL + " jawaban benar", "equation", "quiz-score");
        Label effect = label(passed ? "Musuh mundur. HP base tetap." : "Musuh menerobos. Base kehilangan 2 HP.",
            "dialog-copy", "quiz-effect");
        Button resume = button("Lanjutkan wave", "resume-wave", "gold");
        resume.setDefaultButton(true);
        resume.setOnAction(event -> {
            game.resolveBreach(passed);
            quiz = null;
            closeDialog();
            refreshControls();
            if (game.isFinished()) {
                showResult();
            }
        });
        card.getChildren().addAll(result, effect, actions(resume));
        resume.requestFocus();
    }

    private void showResult() {
        waveLabel.setVisible(true);
        refreshControls();
        boolean won = game.baseHealth() > 0;
        VBox card = openDialog(won ? "Base berhasil dipertahankan" : "Base jatuh");
        String result = won ? "3 wave selesai. HP base tersisa " + game.baseHealth() + " dari " + Game.NYAWA_BASE_MAKS + "."
            : "Pertahanan bertahan sampai wave " + game.wave() + " dari " + Game.JUMLAH_WAVE + ".";
        Button replay = button("Main lagi", "play-again", "gold");
        replay.setDefaultButton(true);
        replay.setOnAction(event -> {
            reset(random.nextInt(1000, 10000));
            closeDialog();
            showPreparation();
        });
        card.getChildren().addAll(label(result, "dialog-copy", "game-result"), actions(replay));
        replay.requestFocus();
    }

    private void reset(int seed) {
        game = new Game(new Road(seed), sprites.animation("skeleton", "death", "east").duration(),
            sprites.animation("slime", "death", "east").duration(), true);
        selected = null;
        paused = false;
        for (Task task : tasks) {
            task.rewardSpent = false;
        }
        taskNote.setText("Centang tugas untuk mendapat stok sesuai kategori.");
        board.setMap(game);
    }

    private void place(Game.Site site) {
        if (dialog != null || paused || game.isFinished()) {
            return;
        }
        if (selected == null || site == null) {
            updateStock(defaultHint());
            return;
        }
        Task reward = tasks.stream()
            .filter(task -> task.defense == selected && task.hasStock())
            .findFirst().orElse(null);
        if (reward != null && game.placeDefense(site, selected)) {
            reward.rewardSpent = true;
            String placed = selected.label + " terpasang.";
            String hint = stockCount(selected) > 0 ? defaultHint() : stockHint();
            updateStock(placed + " " + hint);
        }
    }

    private int stockCount(Game.Defense defense) {
        return (int) tasks.stream().filter(task -> task.defense == defense && task.hasStock()).count();
    }

    private String defaultHint() {
        if (paused) {
            return "Wave dijeda.";
        }
        if (selected == Game.Defense.CLEAN) {
            return "Pilih titik di jalan untuk memasang ranjau.";
        }
        if (selected != null) {
            return "Pilih titik di rumput untuk memasang tower.";
        }
        return stockHint();
    }

    private String stockHint() {
        if (tasks.stream().anyMatch(Task::hasStock)) {
            return "Pilih stok, lalu pasang di peta.";
        }
        return game.waveActive() ? "Stok habis. Pertahanan yang terpasang tetap aktif."
            : "Tugas opsional. Kamu bisa langsung mulai wave.";
    }

    private void refreshControls() {
        prepStage.setText(game.wave() == 0 ? "Persiapan" : "Persiapan wave " + (game.wave() + 1));
        start.setText(game.wave() == 0 ? "Mulai wave" : "Mulai wave " + (game.wave() + 1));
        pause.setText(paused ? "Lanjutkan" : "Jeda");
        pause.setDisable(game.isFinished());
        updateWaveLabels();
        updateStock(defaultHint());
    }

    private void updateWaveLabels() {
        waveLabel.setText("Wave " + game.wave() + " / " + Game.JUMLAH_WAVE);
        hp.setText("HP base  " + game.baseHealth() + " / " + Game.NYAWA_BASE_MAKS);
    }

    private void updateStock(String message) {
        boolean locked = paused || game.isFinished();
        if (selected != null && stockCount(selected) == 0) {
            selected = null;
        }
        List<Game.Site> sites = locked ? List.of() : game.sites(selected);
        for (var entry : stockButtons.entrySet()) {
            Game.Defense defense = entry.getKey();
            ToggleButton item = entry.getValue();
            int count = stockCount(defense);
            ((Label) item.getGraphic().lookup("#stock-count-" + key(defense))).setText(Integer.toString(count));
            item.setAccessibleText(defense.label + ", " + defense.role + ", stok " + count);
            item.setDisable(count == 0 || locked);
            item.setSelected(selected == defense);
        }
        board.setTargets(locked ? null : selected, sites);
        note.setText(sites.isEmpty() && selected != null && !locked ? "Semua tempat pemasangan sudah terisi." : message);
        render();
    }

    private void render() {
        board.drawGame(game, waveLabel.isVisible());
    }

    private VBox openDialog(String title) {
        previousFocus = scene.getFocusOwner();
        dialog = new VBox(14, label(title, "paper-title", "dialog-title"));
        dialog.setMaxSize(450, Region.USE_PREF_SIZE);
        dialog.getStyleClass().add("paper-dialog");
        overlay.setVisible(true);
        overlay.getChildren().setAll(dialog);
        layout.setDisable(true);
        return dialog;
    }

    private void closeDialog() {
        overlay.setVisible(false);
        overlay.getChildren().clear();
        layout.setDisable(false);
        dialog = null;
        if (previousFocus != null && previousFocus.getScene() == scene) {
            previousFocus.requestFocus();
        }
    }

    private static void replaceDialogContent(VBox card) {
        card.getChildren().remove(1, card.getChildren().size());
    }

    private Button closeButton(String name) {
        Button close = button(name, "close-dialog", "paper-button");
        close.setCancelButton(true);
        close.setOnAction(event -> closeDialog());
        return close;
    }

    private void allowEscape(VBox card) {
        card.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                closeDialog();
                event.consume();
            }
        });
    }

    private static String key(Game.Defense defense) {
        return defense.name().toLowerCase(Locale.ROOT);
    }

    private static VBox field(String text, Node input) {
        Label label = label(text, "field-label", "");
        label.setLabelFor(input);
        return new VBox(5, label, input);
    }

    private static HBox actions(Button... buttons) {
        HBox row = new HBox(8, buttons);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    private static Region spring() {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        return gap;
    }

    private static Label label(String text, String style, String id) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        if (!id.isEmpty()) {
            label.setId(id);
        }
        return label;
    }

    private static Button button(String text, String id, String style) {
        Button button = new Button(text);
        button.setId(id);
        button.getStyleClass().add(style);
        return button;
    }

    Game game() { return game; }
    Board board() { return board; }
    Scene scene() { return scene; }

    private static final class Task {
        private String name;
        private Game.Defense defense;
        private LocalDate due;
        private boolean done;
        private boolean rewardSpent;

        boolean hasStock() {
            return done && !rewardSpent;
        }

        Task(String name, Game.Defense defense, LocalDate due) {
            this.name = name;
            this.defense = defense;
            this.due = due;
        }
    }
}

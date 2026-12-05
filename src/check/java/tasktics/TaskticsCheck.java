package tasktics;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.control.skin.DatePickerSkin;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

final class TaskticsCheck {
    static void run(TaskticsView app, SaveManager saves) {
        try {
            CampaignCheck.run(Files.createTempDirectory("tasktics-model-check-"));
            Scene scene = app.scene();
            require(scene.lookup("#continue").isDisabled(), "First run has no Continue save");
            checkSunlitBackground(scene);
            press(scene, "#open-guide");
            press(scene, "#close-dialog");
            press(scene, "#new-game");
            require(scene.lookup("#start-wave") != null && scene.lookup("#territory-panel") == null,
                "New territory opens directly on the map");
            checkSunlitBackground(scene);
            var map = (Region) scene.lookup("#battlefield");
            require(map.getBackground().getImages().size() == 1, "Sunlit adds a grid behind the map");
            require(!app.board().isFocusTraversable(), "An idle map has no keyboard stop");
            checkTactileButton(scene, "#start-wave");
            checkTactileButton(scene, "#manage-towers");
            press(scene, "#nav-guide");
            require(scene.lookup("#territory-panel") != null && app.board().isDisabled(), "Guide opens over the map");
            escape(scene);
            require(scene.lookup("#territory-panel") == null && scene.getFocusOwner() == scene.lookup("#nav-guide"),
                "Escape closes the panel and restores navigation focus");
            press(scene, "#nav-tasks");
            require(app.board().isDisabled(), "Tasks prevent interaction with the map underneath");
            add(scene, "Rapikan meja", 0);
            Task clean = app.state().tasks.all().getLast();
            require(LocalDate.of(2026, 11, 30).atTime(17, 35).equals(clean.deadline), "The editor accepts a custom minute");
            require(scene.getFocusOwner() == scene.lookup("#task-" + clean.id), "Adding a task focuses its new checklist row");
            var checkbox = scene.getFocusOwner().getLayoutBounds();
            require(checkbox.getWidth() >= 28 && checkbox.getHeight() >= 28, "The checklist has a full 28 by 28 target");
            add(scene, "Susun jadwal belajar", 2);
            Task personal = app.state().tasks.all().getLast();
            add(scene, "Kumpulkan diagram UML", 1);
            Task assignment = app.state().tasks.all().getLast();
            add(scene, "Baca materi JavaFX", 2);
            Task extra = app.state().tasks.all().getLast();
            add(scene, "Pelajari materi basis data", 1);
            add(scene, "Tugas kilat", 0);
            Task rushed = app.state().tasks.all().getLast();
            toggle(scene, rushed);
            require(((Label) scene.lookup("#task-notice")).getText().equals("Terlalu cepat. Centang ulang 10 menit lagi.")
                && app.state().inventory.count(Game.Defense.CLEAN) == 0, "A task checked right after creation earns no stock");
            toggle(scene, rushed);
            app.advanceClock(TaskManager.PLAN_DELAY);

            toggle(scene, clean);
            toggle(scene, personal);
            toggle(scene, assignment);
            require(((Label) scene.lookup("#daily-count")).getText().equals("3 / 5 tugas hari ini"), "Daily summary follows toggles");
            require(stock(scene, "clean").getText().equals("Ranjau (1)")
                && stock(scene, "pribadi").getText().equals("Menara tunggal (1)")
                && stock(scene, "assignment").getText().equals("Menara area (1)"), "Stocks update with the checklist");
            require(((Label) scene.lookup("#placement-note")).getText().startsWith("Pilih stok"),
                "The placement hint updates when the player earns stock");
            capture(scene, "02-tugas");
            press(scene, "#nav-history");
            require(scene.lookup("#reopen-" + clean.id) != null, "Completed task appears in history");
            capture(scene, "07-riwayat");
            press(scene, "#reopen-" + clean.id);
            require(scene.lookup("#reopen-" + clean.id) == null && app.state().inventory.count(clean.category) == 0,
                "History correction pulls unused reward");
            press(scene, "#nav-tasks");
            toggle(scene, clean);

            press(scene, "#nav-menu");
            capture(scene, "01-beranda");
            press(scene, "#new-game");
            require(scene.lookup("#confirm-action") != null, "Replacing territory requires confirmation");
            press(scene, "#close-dialog");
            press(scene, "#continue");
            require(scene.lookup("#territory-panel") == null && scene.lookup("#start-wave") != null,
                "Continue opens directly on the map");
            press(scene, "#start-wave");
            require(scene.lookup("#review-tasks") != null && !app.game().waveActive(), "Reminder defers battle");
            press(scene, "#review-tasks");
            require(scene.lookup("#add-task") != null, "Reminder returns to the task screen");
            press(scene, "#nav-prep");

            selectStock(scene, "clean");
            var mineSite = app.game().sites(Game.Defense.CLEAN).stream()
                .filter(site -> site.col() == Road.JUMLAH_KOLOM - 1).findFirst().orElseThrow();
            press(scene, "#nav-tasks");
            click(app, mineSite);
            require(app.game().mines().isEmpty(), "A panel blocks placement clicks");
            press(scene, "#nav-prep");
            selectStock(scene, "clean");
            require(scene.getFocusOwner() == app.board(), "Selecting stock focuses the first placement target");
            String initialTarget = app.board().getAccessibleText();
            key(scene, KeyCode.RIGHT);
            require(!initialTarget.equals(app.board().getAccessibleText()), "Arrow keys update the accessible target coordinates");
            captureCompact(scene, "16-fokus-peta-kecil");
            escape(scene);
            require(scene.getFocusOwner() == stock(scene, "clean") && !app.board().isFocusTraversable(),
                "Escape leaves placement and restores focus to the stock control");
            selectStock(scene, "clean");
            int mineIndex = app.game().sites(Game.Defense.CLEAN).indexOf(mineSite);
            require(mineIndex >= 0, "The right-side road accepts a mine");
            for (int i = 0; i < mineIndex; i++) {
                key(scene, KeyCode.RIGHT);
            }
            key(scene, KeyCode.ENTER);
            require(clean.rewardSpent && app.state().inventory.count(clean.category) == 0, "Mine uses selected stock");
            require(scene.getFocusOwner() == scene.lookup("#manage-towers"), "Focus moves to Menara when the stock is spent");
            moveStarter(app, Road.KANAN);
            require(app.state().defenses().getFirst().col() == Road.approachColumn(Road.KANAN), "Starter tower can move before battle");
            press(scene, "#start-wave");
            require(app.game().waveActive() && scene.lookup("#nav-tasks") == null && scene.lookup("#change-map") == null
                && scene.lookup("#game-board") == app.board(),
                "Battle expands the same board and hides preparation controls");
            var checkpoint = saves.load();
            require(checkpoint.wave() == 1 && checkpoint.defenses().equals(app.state().defenses()),
                "Closing during battle reloads the preparation checkpoint");
            checkBattleTasks(app, saves, extra);
            for (int i = 0; i < 40; i++) {
                app.tick(40);
            }
            capture(scene, "04-battle");
            require(finish(app, false, true) == 1, "Only one emergency quiz occurs across multiple breaches");
            require(app.game().baseHealth() == 0 && app.state().wave() == 1, "Defeat keeps current wave");
            require(app.state().defenses().getFirst().col() == Road.approachColumn(Road.KANAN) && clean.rewardSpent,
                "Defeat keeps tower and spent stock");
            press(scene, "#battle-result-next");
            require(stock(scene, "pribadi").getText().equals("Menara tunggal (2)"),
                "The reward earned during battle can be spent while preparing a retry");

            moveStarter(app, Road.KIRI);
            press(scene, "#manage-towers");
            towers(scene).getSelectionModel().selectFirst();
            press(scene, "#upgrade-tower");
            require(personal.rewardSpent && app.state().defenses().getFirst().level() == 2
                && ((GameState.Build) towers(scene).getSelectionModel().getSelectedItem()).level() == 2
                && stock(scene, "pribadi").getText().equals("Menara tunggal (1)"),
                "Upgrade refreshes the open tower panel and matching stock");
            capture(scene, "10-menara");
            captureCompact(scene, "10-menara-kecil");
            press(scene, "#nav-prep");
            selectStock(scene, "assignment");
            click(app, app.game().sites(Game.Defense.ASSIGNMENT).stream()
                .filter(site -> site.col() == Road.approachColumn(Road.KIRI)).findFirst().orElseThrow());
            require(assignment.rewardSpent && app.game().towers().size() == 2, "Build adds a second permanent tower");
            capture(scene, "03-persiapan");
            press(scene, "#start-wave");
            press(scene, "#skip-wave-reminder");
            for (int i = 0; i < 30; i++) {
                app.tick(40);
                var enemy = app.game().enemy(0);
                if (enemy.animationTime() >= 400 && enemy.isAlive() && !app.game().projectiles().isEmpty()) {
                    break;
                }
            }
            capture(scene, "04-battle");
            captureCompact(scene, "04-battle-kecil");
            finish(app, true, false);
            require(app.state().wave() == 2 && app.state().defenses().size() == 3, "Victory saves next wave and defenses");
            require(saves.load().wave() == 2 && saves.load().inventory.count(Game.Defense.CLEAN) == 0,
                "JavaFX autosaves the outcome without refilling spent stock");
            capture(scene, "06-hasil");
            press(scene, "#battle-result-next");
            press(scene, "#manage-towers");
            require(towers(scene).getItems().size() == 2, "Both towers appear in the next preparation");

            press(scene, "#nav-tasks");
            press(scene, "#edit-" + clean.id);
            require(scene.getFocusOwner() == input(scene, "#task-name-input"), "Task editor focuses the name field");
            captureCompact(scene, "11-editor-kecil");
            key(scene, KeyCode.TAB);
            require(scene.getFocusOwner() == scene.lookup("#task-category-input"), "Tab follows the visible editor order");
            checkCategoryPopup(scene);
            escape(scene);
            require(scene.getFocusOwner() == scene.lookup("#edit-" + clean.id), "Task editor restores focus to the checklist");
            checkDeadlinePickers(scene, saves, clean);
            press(scene, "#edit-" + clean.id);
            press(scene, "#delete-task");
            require(app.state().tasks.all().contains(clean), "Deleting a task requires confirmation");
            press(scene, "#close-dialog");
            toggle(scene, clean);
            toggle(scene, clean);
            require(app.state().inventory.count(clean.category) == 0, "Rechecking after a battle grants no second reward");
            press(scene, "#nav-prep");
            var previousMap = app.game().road();
            var previousLevels = app.state().defenses().stream().map(GameState.Build::level).toList();
            press(scene, "#change-map");
            require(!previousMap.sameLayout(app.game().road()) && previousMap.seed() != app.state().seed(),
                "Ganti peta changes the road or base and chooses a new seed");
            require(app.state().wave() == 2 && app.state().inventory.count(extra.category) == 1 && clean.rewardSpent,
                "Changing maps preserves wave, available stock, and spent rewards");
            require(app.game().towers().size() == 2 && app.game().mines().size() == 1
                    && app.state().defenses().stream().map(GameState.Build::level).toList().equals(previousLevels),
                "Changing maps relocates the towers and mine to valid positions without changing levels");
            var rerolled = saves.load();
            require(rerolled.seed() == app.state().seed() && rerolled.defenses().equals(app.state().defenses()),
                "The new map and positions survive reload");
            captureCompact(scene, "09-persiapan-kecil");
            checkCompactTasks(app);
            press(scene, "#nav-menu");
            press(scene, "#exit-game");
            require(!app.window().isShowing(), "Exit closes the application");
            System.out.println("Verified Sunlit controls, task deadline pickers, keyboard placement, compact panels and tasks during battle in JavaFX.");
            Platform.exit();
        } catch (Exception | AssertionError failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void checkBattleTasks(TaskticsView app, SaveManager saves, Task task) throws IOException {
        Scene scene = app.scene();
        Game wave = app.game();
        var enemy = wave.enemy(0);
        double distance = enemy.distanceToBase();
        int health = wave.baseHealth();

        press(scene, "#pause-wave");
        press(scene, "#battle-tasks");
        require(((Button) scene.lookup("#close-panel")).getText().equals("Kembali ke wave"),
            "Opening tasks during a manual pause offers to return to the paused wave");
        escape(scene);
        app.tick(400);
        require(enemy.distanceToBase() == distance, "Closing tasks preserves a manual pause");
        press(scene, "#pause-wave");

        press(scene, "#battle-tasks");
        require(scene.lookup("#pause-wave").isDisabled() && scene.lookup("#stock-pribadi") == null,
            "Task panel blocks battle controls and exposes no construction controls");
        app.tick(400);
        require(enemy.distanceToBase() == distance && wave.baseHealth() == health, "Opening tasks pauses the running wave");
        toggle(scene, task);
        var saved = saves.load();
        require(task.completedAt != null
            && saved.tasks.all().stream().anyMatch(item -> item.id.equals(task.id) && task.completedAt.equals(item.completedAt))
            && saved.inventory.count(task.category) == 2 && saved.wave() == wave.wave(),
            "A task completed during battle immediately saves its reward with the preparation checkpoint");
        captureCompact(scene, "04-battle-tugas-kecil");

        require(((Button) scene.lookup("#close-panel")).getText().equals("Lanjutkan wave"), "Tasks offer to resume the running wave");
        press(scene, "#close-panel");
        require(scene.getFocusOwner() == scene.lookup("#battle-tasks"), "Closing tasks restores focus to the battle HUD");
        app.tick(40);
        require(app.game() == wave && enemy.distanceToBase() < distance && wave.baseHealth() == health,
            "Resuming continues combat from the existing battle state");
    }

    private static void add(Scene scene, String name, int category) {
        press(scene, "#add-task");
        input(scene, "#task-name-input").setText(name);
        ((ComboBox<?>) scene.lookup("#task-category-input")).getSelectionModel().select(category);
        if (category == 0) {
            ((TextArea) scene.lookup("#task-description-input")).setText("Susun buku dan bersihkan meja.");
            input(scene, "#task-criteria-input").setText("Meja siap dipakai belajar");
            ((DatePicker) scene.lookup("#task-date-input")).setValue(LocalDate.of(2026, 11, 30));
            ((ComboBox<?>) scene.lookup("#task-time-input")).getEditor().setText("17:35");
        }
        press(scene, "#save-task");
    }

    private static int finish(TaskticsView app, boolean pass, boolean screenshot) throws IOException {
        int quizzes = 0;
        for (int i = 0; i < 4000 && app.game().waveActive(); i++) {
            app.tick(50);
            if (app.game().breach() != null) {
                quizzes++;
                var wave = app.game().breach();
                app.tick(5000);
                require(app.game().breach() == wave, "Quiz freezes combat");
                if (screenshot) {
                    capture(app.scene(), "05-kuis");
                    captureCompact(app.scene(), "05-kuis-kecil");
                }
                solveQuiz(app.scene(), pass);
                press(app.scene(), "#resume-wave");
            }
        }
        require(app.scene().lookup("#battle-result-next") != null, "End of battle shows result");
        return quizzes;
    }

    private static void solveQuiz(Scene scene, boolean pass) {
        for (int step = 1; step <= MathQuiz.TOTAL; step++) {
            require(((Label) scene.lookup("#question-step")).getText().equals("Soal " + step + " dari 5"),
                "Five questions in order");
            String[] equation = ((Label) scene.lookup("#equation")).getText().split(" ");
            int left = Integer.parseInt(equation[0]);
            int right = Integer.parseInt(equation[2]);
            int answer = switch (equation[1]) {
                case "+" -> left + right;
                case "−" -> left - right;
                case "×" -> left * right;
                default -> throw new AssertionError("Unexpected equation");
            };
            input(scene, "#math-answer").setText(Integer.toString(pass && step <= 3 ? answer : answer + 1));
            press(scene, "#check-answer");
            press(scene, "#check-answer");
        }
    }

    private static void moveStarter(TaskticsView app, int route) {
        Scene scene = app.scene();
        press(scene, "#manage-towers");
        towers(scene).getSelectionModel().selectFirst();
        press(scene, "#relocate-tower");
        require(scene.lookup("#territory-panel") == null && scene.getFocusOwner() == app.board(),
            "Moving a tower closes the panel and focuses the board");
        var sites = app.game().sites(Game.Defense.PRIBADI).stream().filter(s -> s.col() == Road.approachColumn(route));
        var site = route == Road.KANAN
            ? sites.min(java.util.Comparator.comparingDouble(Game.Site::y)).orElseThrow()
            : sites.findFirst().orElseThrow();
        click(app, site);
    }

    private static ListView<?> towers(Scene scene) { return (ListView<?>) scene.lookup("#towers"); }
    private static TextField input(Scene scene, String name) { return (TextField) scene.lookup(name); }
    private static void toggle(Scene scene, Task task) { ((CheckBox) scene.lookup("#task-" + task.id)).fire(); }

    private static void press(Scene scene, String name) {
        Button button = (Button) scene.lookup(name);
        require(button != null && !button.isDisabled(), "Enabled control exists: " + name);
        button.requestFocus();
        button.fire();
        layout(scene);
    }

    private static void selectStock(Scene scene, String name) {
        stock(scene, name).fire();
    }

    private static ToggleButton stock(Scene scene, String name) {
        return (ToggleButton) scene.lookup("#stock-" + name);
    }

    private static void escape(Scene scene) {
        key(scene, KeyCode.ESCAPE);
    }

    private static void key(Scene scene, KeyCode code) {
        scene.getFocusOwner().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
        layout(scene);
    }

    private static void click(TaskticsView app, Game.Site site) {
        layout(app.scene());
        Board board = app.board();
        Point2D point = board.localToScene(board.siteCenter(site));
        board.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, point.getX(), point.getY(), 0, 0,
            MouseButton.PRIMARY, 1, false, false, false, false, false, false, false, false, false, true,
            new PickResult(board, point.getX(), point.getY())));
        layout(app.scene());
    }

    private static void layout(Scene scene) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
    }

    private static void checkSunlitBackground(Scene scene) {
        layout(scene);
        var background = ((Region) scene.getRoot()).getBackground().getFills().getFirst().getFill();
        require(background.equals(Color.web("#D8E4DC")) && scene.lookup("#theme-select") == null,
            "The frame uses Sunlit without a temporary theme picker");
    }

    private static void checkCategoryPopup(Scene scene) {
        var picker = (ComboBox<?>) scene.lookup("#task-category-input");
        picker.show();
        var popup = (Region) ((ComboBoxListViewSkin<?>) picker.getSkin()).getPopupContent();
        popup.applyCss();
        require(popup.getBackground().getFills().getLast().getFill().equals(Color.WHITE),
            "The category menu uses the Sunlit surface");
        picker.hide();
    }

    private static void checkDeadlinePickers(Scene scene, SaveManager saves, Task task) throws IOException {
        String edit = "#edit-" + task.id;
        press(scene, edit);
        DatePicker date = (DatePicker) scene.lookup("#task-date-input");
        var time = (ComboBox<?>) scene.lookup("#task-time-input");
        require(task.deadline.toLocalDate().equals(date.getValue()) && "17:35".equals(time.getEditor().getText()),
            "Editing restores the previously saved date and exact time");

        LocalDate selected = date.getValue().minusDays(1);
        date.show();
        var calendar = ((DatePickerSkin) date.getSkin()).getPopupContent();
        calendar.applyCss();
        writeCapture(calendar.snapshot(null, null), "11-kalender");
        DateCell day = calendar.lookupAll(".date-cell").stream().filter(DateCell.class::isInstance)
            .map(DateCell.class::cast).filter(cell -> selected.equals(cell.getItem())).findFirst().orElseThrow();
        day.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 1, 1, 0, 0, MouseButton.PRIMARY, 1,
            false, false, false, false, false, false, false, false, false, true, new PickResult(day, 1, 1)));
        require(selected.equals(date.getValue()) && !date.isShowing(), "A day click sets the deadline date and closes the calendar");

        time.getEditor().setText("25:00");
        press(scene, "#save-task");
        require(!((Label) scene.lookup("#deadline-error")).getText().isEmpty(), "The editor rejects an out-of-range time");
        time.show();
        var timeList = ((ComboBoxListViewSkin<?>) time.getSkin()).getPopupContent();
        timeList.applyCss();
        writeCapture(timeList.snapshot(null, null), "11-pilihan-jam");
        time.getSelectionModel().select(time.getItems().indexOf("18:30"));
        time.hide();
        press(scene, "#save-task");
        require(saves.load().tasks.all().stream().anyMatch(item -> item.id.equals(task.id)
            && selected.atTime(18, 30).equals(item.deadline)), "Calendar and time selections survive reload");

        press(scene, edit);
        press(scene, "#clear-deadline");
        var dateOnly = (DatePicker) scene.lookup("#task-date-input");
        var optionalTime = ((ComboBox<?>) scene.lookup("#task-time-input")).getEditor();
        optionalTime.setText("17:35");
        press(scene, "#save-task");
        require(!((Label) scene.lookup("#deadline-error")).getText().isEmpty(), "A time requires a date");
        press(scene, "#clear-deadline");
        dateOnly.setValue(selected);
        press(scene, "#save-task");
        require(selected.atTime(23, 59).equals(task.deadline), "A date without an hour uses the end of the day");

        press(scene, edit);
        press(scene, "#clear-deadline");
        press(scene, "#save-task");
        require(task.deadline == null, "Clearing the deadline restores an optional deadline");
    }

    private static void checkTactileButton(Scene scene, String id) {
        var button = (Button) scene.lookup(id);
        var initialBounds = button.getLayoutBounds();
        double initialTop = button.getBackground().getFills().getLast().getInsets().getTop();
        button.arm();
        layout(scene);
        double pressedTop = button.getBackground().getFills().getLast().getInsets().getTop();
        require(pressedTop - initialTop == 2 && initialBounds.equals(button.getLayoutBounds()),
            "The Sunlit button face moves down without moving its click target: " + id);
        button.disarm();
        layout(scene);
    }

    private static void checkCompactTasks(TaskticsView app) throws IOException {
        Scene scene = app.scene();
        press(scene, "#nav-tasks");
        for (String name : new String[]{"Cek jadwal kuliah", "Baca materi minggu depan", "Revisi catatan kelas",
                "Siapkan pertanyaan diskusi", "Rapikan folder proyek", "Cek berkas presentasi",
                "Susun daftar referensi", "Buat ringkasan bab", "Kirim laporan kelompok"}) {
            add(scene, name, 1);
        }
        var lastTask = app.state().tasks.all().getLast();
        var lastCheckbox = scene.lookup("#task-" + lastTask.id);
        var list = (ScrollPane) scene.lookup("#panel-scroll");
        require(scene.getFocusOwner() == lastCheckbox && list.getVvalue() > list.getVmin(),
            "Saving a task at the end of a long list scrolls its checkbox into focus");
        list.setVvalue(0);
        capture(scene, "08-tugas-kecil", 868, 638);
        require(list.getContent().getBoundsInLocal().getHeight() > list.getViewportBounds().getHeight(),
            "The task list can scroll within its compact panel");
        list.setVvalue(1);
        layout(scene);
        var viewport = list.lookup(".viewport");
        var viewportBounds = viewport.localToScene(viewport.getBoundsInLocal());
        var checkboxBounds = lastCheckbox.localToScene(lastCheckbox.getBoundsInLocal());
        require(viewportBounds.getMinY() <= checkboxBounds.getMinY() && checkboxBounds.getMaxY() <= viewportBounds.getMaxY(),
            "The bottom of a long checklist is reachable at the compact size");
        for (String id : new String[]{"#start-wave", "#manage-towers", "#nav-menu"}) {
            var control = scene.lookup(id);
            var bounds = control.localToScene(control.getBoundsInLocal());
            require(bounds.getMinX() >= 0 && bounds.getMaxX() <= 868 && bounds.getMinY() >= 0 && bounds.getMaxY() <= 638,
                "Control remains visible at the compact size: " + id);
        }
        scene.getRoot().resize(scene.getWidth(), scene.getHeight());
        layout(scene);
    }

    private static void captureCompact(Scene scene, String name) throws IOException {
        capture(scene, name, 868, 638);
        scene.getRoot().resize(scene.getWidth(), scene.getHeight());
        layout(scene);
    }

    private static void capture(Scene scene, String name) throws IOException {
        capture(scene, name, (int) scene.getWidth(), (int) scene.getHeight());
    }

    private static void capture(Scene scene, String name, int width, int height) throws IOException {
        var root = scene.getRoot();
        root.resize(width, height);
        root.applyCss();
        root.layout();
        writeCapture(root.snapshot(null, new WritableImage(width, height)), name);
    }

    private static void writeCapture(WritableImage image, String name) throws IOException {
        Path folder = Path.of(System.getProperty("tasktics.captureDir", System.getProperty("java.io.tmpdir")), "tasktics-redesign-check");
        Files.createDirectories(folder);
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        int[] pixels = new int[width * height];
        image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        output.setRGB(0, 0, width, height, pixels, 0, width);
        ImageIO.write(output, "png", folder.resolve(name + ".png").toFile());
    }

    private static void require(boolean condition, String message) {
        CampaignCheck.require(condition, message);
    }
}

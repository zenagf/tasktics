import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;

final class AmbaboCheck {
    static void run(AmbaboView app, SaveManager saves) {
        try {
            CampaignCheck.run(Files.createTempDirectory("ambabo-model-check-"));
            Scene scene = app.scene();
            require(scene.lookup("#continue").isDisabled(), "First run has no Continue save");
            press(scene, "#open-guide");
            press(scene, "#close-dialog");
            press(scene, "#new-game");
            add(scene, "Rapikan meja", 0);
            Task clean = app.state().tasks.all().getLast();
            add(scene, "Susun jadwal belajar", 2);
            Task personal = app.state().tasks.all().getLast();
            add(scene, "Kumpulkan diagram UML", 1);
            Task assignment = app.state().tasks.all().getLast();
            add(scene, "Baca materi JavaFX", 2);

            toggle(scene, clean);
            toggle(scene, personal);
            toggle(scene, assignment);
            require(((Label) scene.lookup("#daily-count")).getText().startsWith("3 selesai"), "Daily summary follows toggles");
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
            press(scene, "#to-preparation");
            press(scene, "#start-wave");
            require(scene.lookup("#review-tasks") != null && !app.game().waveActive(), "Reminder defers battle");
            press(scene, "#review-tasks");
            require(scene.lookup("#add-task") != null, "Reminder returns to the task screen");
            press(scene, "#nav-prep");

            selectStock(scene, "clean");
            click(app, app.game().sites(Game.Defense.CLEAN).stream()
                .filter(site -> site.col() == Road.JUMLAH_KOLOM - 1).findFirst().orElseThrow());
            require(clean.rewardSpent && app.state().inventory.count(clean.category) == 0, "Mine uses selected stock");
            moveStarter(app, 5);
            require(app.state().defenses().getFirst().col() == 5, "Starter tower can move before battle");
            press(scene, "#start-wave");
            require(app.game().waveActive() && scene.lookup("#nav-tasks") == null && scene.lookup("#change-map") == null, "Battle expands the map");
            var checkpoint = saves.load();
            require(checkpoint.wave() == 1 && checkpoint.defenses().equals(app.state().defenses()),
                "Closing during battle reloads the preparation checkpoint");
            press(scene, "#pause-wave");
            double distance = app.game().enemy(0).distanceToBase();
            app.tick(400);
            require(app.game().enemy(0).distanceToBase() == distance, "Pause freezes combat");
            press(scene, "#pause-wave");
            for (int i = 0; i < 40; i++) {
                app.tick(40);
            }
            capture(scene, "04-battle");
            require(finish(app, false, true) == 1, "Only one emergency quiz occurs across multiple breaches");
            require(app.game().baseHealth() == 0 && app.state().wave() == 1, "Defeat keeps current wave");
            require(app.state().defenses().getFirst().col() == 5 && clean.rewardSpent, "Defeat keeps tower and spent stock");
            press(scene, "#battle-result-next");

            moveStarter(app, 1);
            towers(scene).getSelectionModel().selectFirst();
            press(scene, "#upgrade-tower");
            require(personal.rewardSpent && app.state().defenses().getFirst().level() == 2, "Upgrade consumes matching stock");
            selectStock(scene, "assignment");
            click(app, app.game().sites(Game.Defense.ASSIGNMENT).stream()
                .filter(site -> site.col() == 1).findFirst().orElseThrow());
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
            finish(app, true, false);
            require(app.state().wave() == 2 && app.state().defenses().size() == 3, "Victory saves next wave and defenses");
            require(saves.load().wave() == 2 && saves.load().inventory.count(Game.Defense.CLEAN) == 0,
                "JavaFX autosaves the outcome without refilling spent stock");
            capture(scene, "06-hasil");
            press(scene, "#battle-result-next");
            require(towers(scene).getItems().size() == 2, "Both towers appear in the next preparation");

            press(scene, "#nav-tasks");
            press(scene, "#edit-" + clean.id);
            press(scene, "#delete-task");
            require(app.state().tasks.all().contains(clean), "Deleting a task requires confirmation");
            press(scene, "#close-dialog");
            toggle(scene, clean);
            toggle(scene, clean);
            require(app.state().inventory.count(clean.category) == 0, "Rechecking after a battle grants no second reward");
            capture(scene, "08-tugas-kecil", 868, 638);
            Task extra = app.state().tasks.all().getLast();
            toggle(scene, extra);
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
            capture(scene, "09-persiapan-kecil", 868, 638);
            press(scene, "#nav-menu");
            press(scene, "#exit-game");
            require(!app.window().isShowing(), "Exit closes the application");
            System.out.println("Verified menu, task editor, history, construction, relocation, upgrade, pause, quiz and results in JavaFX.");
            Platform.exit();
        } catch (Exception | AssertionError failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void add(Scene scene, String name, int category) {
        press(scene, "#add-task");
        input(scene, "#task-name-input").setText(name);
        ((ComboBox<?>) scene.lookup("#task-category-input")).getSelectionModel().select(category);
        if (category == 0) {
            ((TextArea) scene.lookup("#task-description-input")).setText("Susun buku dan bersihkan meja.");
            input(scene, "#task-criteria-input").setText("Meja siap dipakai belajar");
            input(scene, "#task-date-input").setText("2026-11-30");
            input(scene, "#task-time-input").setText("17:30");
        }
        press(scene, "#save-task");
    }

    private static int finish(AmbaboView app, boolean pass, boolean screenshot) throws IOException {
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

    private static void moveStarter(AmbaboView app, int column) {
        Scene scene = app.scene();
        towers(scene).getSelectionModel().selectFirst();
        press(scene, "#relocate-tower");
        var sites = app.game().sites(Game.Defense.PRIBADI).stream().filter(s -> s.col() == column);
        var site = column == 5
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
        button.fire();
        layout(scene);
    }

    private static void selectStock(Scene scene, String name) {
        ((ToggleButton) scene.lookup("#stock-" + name)).fire();
    }

    private static void click(AmbaboView app, Game.Site site) {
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

    private static void capture(Scene scene, String name) throws IOException {
        capture(scene, name, (int) scene.getWidth(), (int) scene.getHeight());
    }

    private static void capture(Scene scene, String name, int width, int height) throws IOException {
        Path folder = Path.of(System.getProperty("ambabo.captureDir", System.getProperty("java.io.tmpdir")), "ambabo-redesign-check");
        Files.createDirectories(folder);
        var root = scene.getRoot();
        root.resize(width, height);
        root.applyCss();
        root.layout();
        WritableImage image = root.snapshot(null, new WritableImage(width, height));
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

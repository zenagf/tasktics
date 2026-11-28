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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;

final class AmbaboCheck {
    static void run(AmbaboView app) {
        try {
            Scene scene = app.scene();
            checkRuleEdges();
            checkTargeting(Game.Defense.ASSIGNMENT);
            checkTargeting(Game.Defense.PRIBADI);
            capture(scene, "01-persiapan");
            require(!scene.lookup("#start-wave").isDisabled(), "Can start with zero completed tasks");
            require(stock(scene, "clean") == 0 && stock(scene, "assignment") == 0, "Starts without stock");
            press(scene, "#start-wave");
            require(scene.lookup("#review-tasks") != null && !app.game().waveActive(),
                "Reminder appears before the wave starts");
            capture(scene, "06-pengingat-wave");
            press(scene, "#review-tasks");
            require(scene.lookup("#dialog-title") == null && app.game().wave() == 0
                    && !check(scene, 0).isDisabled(),
                "Checking tasks returns to the editable list");

            press(scene, "#add-task");
            input(scene, "#task-name-input").setText("Baca materi GUI");
            ((ComboBox<?>) scene.lookup("#task-category-input")).getSelectionModel().select(1);
            var deadline = java.time.LocalDate.of(2030, 5, 1);
            ((DatePicker) scene.lookup("#task-date-input")).setValue(deadline);
            press(scene, "#save-task");
            press(scene, "#task-edit-5");
            require(deadline.equals(((DatePicker) scene.lookup("#task-date-input")).getValue()), "Retains task deadline");
            input(scene, "#task-name-input").setText("Pelajari JavaFX");
            press(scene, "#save-task");
            require(scene.lookup("#task-edit-5").getAccessibleText().contains("Pelajari JavaFX"), "Task edit is reflected");
            press(scene, "#open-guide");
            require(scene.lookup("#dialog-title") != null, "Guide opens");
            press(scene, "#close-dialog");

            check(scene, 0).fire();
            check(scene, 2).fire();
            check(scene, 4).fire();
            check(scene, 5).fire();
            check(scene, 5).fire();
            require(stock(scene, "clean") == 1 && stock(scene, "assignment") == 1 && stock(scene, "pribadi") == 1,
                "Category stock follows task completion and unchecking");

            check(scene, 1).fire();
            require(stock(scene, "clean") == 2, "Two completed tasks supply separate stock");
            select(scene, "clean");
            capture(scene, "02-pasang-ranjau");
            Game.Site mine = app.board().selectedTarget();
            click(app.board(), mine);
            require(app.game().mines().size() == 1 && stock(scene, "clean") == 1, "Placed mine spends one unit");
            check(scene, 0).fire();
            require(!check(scene, 0).isSelected() && stock(scene, "clean") == 1 && app.game().mines().size() == 1,
                "Undoing a spent task leaves the other task's stock and the placed mine intact");
            check(scene, 0).fire();
            require(check(scene, 0).isSelected() && stock(scene, "clean") == 1,
                "Rechecking a spent task updates completion without granting a second unit");
            check(scene, 1).fire();
            require(!check(scene, 1).isSelected() && stock(scene, "clean") == 0, "Undoing an unspent task returns its stock");
            check(scene, 1).fire();
            require(stock(scene, "clean") == 1, "An unspent task can earn its stock again when rechecked");
            check(scene, 1).fire();
            select(scene, "assignment");
            click(app.board(), app.board().selectedTarget());
            select(scene, "pribadi");
            click(app.board(), app.board().selectedTarget());
            require(app.game().towers().size() == 2 && stock(scene, "assignment") == 0 && stock(scene, "pribadi") == 0,
                "Both tower categories consume stock on placement");

            press(scene, "#start-wave");
            require(app.game().waveActive() && app.game().wave() == 1, "Wave 1 launched");
            require(scene.lookup("#start-wave") == null,
                "The preparation action leaves the battlefield");
            press(scene, "#pause-wave");
            double distance = app.game().enemy(0).distanceToBase();
            app.tick(400);
            require(distance == app.game().enemy(0).distanceToBase(), "Pause freezes motion");
            press(scene, "#pause-wave");

            advanceUntilReady(app, true);
            require(app.game().wave() == 1, "Wave waits for next player launch");
            press(scene, "#start-wave");
            require(!app.game().waveActive() && scene.lookup("#skip-wave-reminder") != null,
                "The reminder returns for the next wave");
            press(scene, "#skip-wave-reminder");
            require(app.game().wave() == 2 && app.game().waveActive(), "Langsung main launches wave 2");
            advanceUntilReady(app, true);
            check(scene, 1).fire();
            check(scene, 3).fire();
            check(scene, 5).fire();
            press(scene, "#start-wave");
            require(app.game().wave() == 3 && app.game().waveActive() && scene.lookup("#dialog-title") == null,
                "Wave 3 starts without a reminder when all tasks are checked");
            advanceUntilReady(app, true);
            require(app.game().isFinished() && app.game().baseHealth() == 6, "Three waves can be won");
            capture(scene, "05-menang");
            press(scene, "#play-again");
            require(app.game().wave() == 0 && app.game().towers().isEmpty() && app.game().mines().isEmpty(),
                "Replay clears combat state");
            require(stock(scene, "clean") == 2, "Replay reuses completed tasks for fresh stock");

            press(scene, "#start-wave");
            for (int i = 0; i < 16; i++) {
                app.tick(80);
            }
            capture(scene, "03-wave");
            advanceUntilReady(app, false);
            require(app.game().baseHealth() == 2 && !app.game().isFinished(), "Two failed quizzes cost four HP");
            press(scene, "#start-wave");
            advanceUntilReady(app, false);
            require(app.game().isFinished() && app.game().baseHealth() == 0, "Base falls at zero HP");
            require(((Label) scene.lookup("#dialog-title")).getText().equals("Base jatuh"), "Losing result is visible");
            System.out.println("Verified wave reminders, per-task stock and undo, placement, pause, 3 waves, all five quiz steps, win, loss and replay.");
            Platform.exit();
        } catch (Exception | AssertionError failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void checkRuleEdges() {
        Game game = new Game(new Road(1000), 400, 400, true);
        require(!game.waveActive() && !game.enemy(0).isVisible(), "Preparation has no spawned enemies");
        require(game.launchWave() && !game.launchWave(), "Cannot launch twice");
        Game.Site site = game.sites(Game.Defense.CLEAN).stream()
            .filter(target -> target.row() == game.road().entryRow(Road.KIRI) && target.col() == 0)
            .findFirst().orElseThrow();
        require(game.placeDefense(site, Game.Defense.CLEAN), "Road accepts a mine");
        require(!game.placeDefense(site, Game.Defense.CLEAN), "Rejects duplicate mine");
        require(!game.placeDefense(site, Game.Defense.ASSIGNMENT), "Rejects tower on a road tile");
        for (int i = 0; i < 30 && !game.mines().isEmpty(); i++) {
            game.update(40);
        }
        require(game.mines().isEmpty() && game.enemy(0).health() == 2, "Mine triggers once and deals damage");
        Game.Site base = new Game.Site(game.road().baseColumn(), Road.BARIS_BASE, game.road().baseColumn(), Road.BARIS_BASE);
        require(!game.placeDefense(base, Game.Defense.CLEAN), "A mine cannot be placed on base");
    }

    private static void checkTargeting(Game.Defense defense) {
        Game game = new Game(new Road(1000), 400, 400, true);
        require(game.placeDefense(game.sites(defense).getFirst(), defense), "Place a tower near the left route");
        game.launchWave();
        int widestVolley = 0;
        for (int i = 0; i < 260 && game.breach() == null; i++) {
            game.update(16);
            int targets = (int) game.projectiles().stream().map(shot -> shot.sasaran).distinct().count();
            widestVolley = Math.max(widestVolley, targets);
        }
        require(widestVolley == (defense == Game.Defense.ASSIGNMENT ? 2 : 1),
            defense + " targets its designated number of enemies");
    }

    private static void advanceUntilReady(AmbaboView app, boolean pass) throws IOException {
        Scene scene = app.scene();
        for (int i = 0; i < 240 && app.game().waveActive(); i++) {
            app.tick(80);
            if (app.game().breach() != null) {
                var threat = app.game().breach();
                app.tick(2_000);
                require(app.game().breach() == threat, "Breach holds the simulation until answered");
                if (!pass && app.game().baseHealth() == 6) {
                    capture(scene, "04-soal");
                }
                solveQuiz(scene, pass);
                int hp = app.game().baseHealth();
                press(scene, "#resume-wave");
                require(app.game().baseHealth() == (pass ? hp : Math.max(0, hp - 2)), "Quiz result applies once");
            }
        }
        require(!app.game().waveActive(), "Wave reaches a stable end");
    }

    private static void solveQuiz(Scene scene, boolean pass) {
        for (int step = 1; step <= MathQuiz.TOTAL; step++) {
            require(((Label) scene.lookup("#question-step")).getText().equals("Soal " + step + " dari 5"),
                "Exactly five questions in order");
            String[] equation = ((Label) scene.lookup("#equation")).getText().split(" ");
            int left = Integer.parseInt(equation[0]);
            int right = Integer.parseInt(equation[2]);
            int answer = switch (equation[1]) {
                case "+" -> left + right;
                case "−" -> left - right;
                case "×" -> left * right;
                default -> throw new AssertionError("Unexpected equation");
            };
            if (step == 1) {
                input(scene, "#math-answer").setText("abc");
                press(scene, "#check-answer");
                require(!input(scene, "#math-answer").isDisabled(), "Invalid answer cannot advance the quiz");
            }
            input(scene, "#math-answer").setText(Integer.toString(pass && step <= 3 ? answer : answer + 1));
            press(scene, "#check-answer");
            press(scene, "#check-answer");
        }
        require(((Label) scene.lookup("#quiz-score")).getText().startsWith(pass ? "3 dari" : "0 dari"),
            "Score and exact pass threshold are reflected");
    }

    private static int stock(Scene scene, String key) {
        return Integer.parseInt(((Label) scene.lookup("#stock-count-" + key)).getText());
    }

    private static TextField input(Scene scene, String name) {
        return (TextField) scene.lookup(name);
    }

    private static CheckBox check(Scene scene, int index) {
        return (CheckBox) scene.lookup("#task-check-" + index);
    }

    private static void press(Scene scene, String name) {
        Button button = (Button) scene.lookup(name);
        require(button != null && !button.isDisabled(), "Enabled control exists: " + name);
        button.fire();
    }

    private static void select(Scene scene, String name) {
        ((ToggleButton) scene.lookup("#stock-" + name)).fire();
    }

    private static void click(Board board, Game.Site site) {
        Point2D point = board.localToScene(board.siteCenter(site));
        board.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, point.getX(), point.getY(), 0, 0,
            MouseButton.PRIMARY, 1, false, false, false, false, false, false, false, false, false, true,
            new PickResult(board, point.getX(), point.getY())));
    }

    private static void capture(Scene scene, String name) throws IOException {
        Path folder = Path.of(System.getProperty("ambabo.captureDir", System.getProperty("java.io.tmpdir")), "ambabo-javafx-check");
        Files.createDirectories(folder);
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        WritableImage image = scene.snapshot(null);
        int width = (int) image.getWidth(), height = (int) image.getHeight();
        int[] pixels = new int[width * height];
        image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        output.setRGB(0, 0, width, height, pixels, 0, width);
        ImageIO.write(output, "png", folder.resolve(name + ".png").toFile());
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new AssertionError(message);
        }
    }
}

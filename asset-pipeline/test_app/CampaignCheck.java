import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

final class CampaignCheck {
    static void run(Path folder) throws IOException {
        var state = GameState.newTerritory(1000);
        var starter = state.defenses().getFirst();
        require(starter.type() == Game.Defense.PRIBADI, "Starter tower exists at zero stock");
        ZoneId zone = ZoneId.of("Asia/Jakarta");
        LocalDate today = LocalDate.of(2026, 11, 29);
        Instant now = today.atTime(9, 30).atZone(zone).toInstant();
        Task mine = task(state, Game.Defense.CLEAN, now);
        Task historical = task(state, Game.Defense.ASSIGNMENT, now.minusSeconds(86_400));
        Task upgrade = task(state, Game.Defense.PRIBADI, now);
        mine.description = "Bersihkan permukaan meja";
        mine.criteria = "Buku disusun";
        mine.deadline = LocalDateTime.of(2026, 11, 29, 17, 30);
        require(state.tasks.completedOn(today, zone) == 2, "Daily count excludes historical completion");

        Game game = prepare(state);
        Game.Site road = game.sites(Game.Defense.CLEAN).getFirst();
        require(!state.build(game, road, Game.Defense.ASSIGNMENT), "Reject building a tower on the road");
        require(state.inventory.count(historical.category) == 1, "Invalid build keeps reward");
        require(state.build(game, road, Game.Defense.CLEAN), "Place a mine with a task reward");
        require(state.inventory.count(mine.category) == 0 && mine.rewardSpent, "Placed mine spends its reward");
        state.tasks.setDone(mine, false, now);
        mine.category = Game.Defense.ASSIGNMENT;
        state.tasks.setDone(mine, true, now);
        require(state.inventory.count(mine.category) == 1, "Spent reward cannot transfer or regenerate");
        state.tasks.setDone(historical, false, now);
        require(state.inventory.count(historical.category) == 0, "Undo withdraws unused reward");
        state.tasks.setDone(historical, true, now.minusSeconds(86_400));
        require(state.upgrade(starter) && upgrade.rewardSpent, "Upgrade consumes one matching reward");
        var tower = state.defenses().getFirst();
        game = prepare(state);
        var next = game.sites(tower.type()).getFirst();
        require(!state.relocate(game, tower, road), "Reject relocation to the road");
        require(state.relocate(game, tower, next), "Relocate to an empty slot");
        require(state.defenses().getFirst().level() == 2, "Relocation keeps level");
        game = prepare(state);
        var occupied = state.defenses().getFirst();
        var slot = game.placement().findSlot(occupied.col(), occupied.row());
        var occupiedSite = new Game.Site(slot.kolom, slot.baris, slot.posisiKolom, slot.posisiBaris);
        require(!state.build(game, occupiedSite, Game.Defense.ASSIGNMENT), "Reject overlapping towers");

        Path path = folder.resolve("campaign.properties");
        var save = new SaveManager(path);
        save.write(state);
        var reload = save.load();
        require(reload.seed() == state.seed() && reload.wave() == 1 && reload.defenses().equals(state.defenses()), "Save restores map and builds");
        var restored = reload.tasks.all().getFirst();
        require(restored.id.equals(mine.id) && restored.rewardSpent && restored.completedAt.equals(now)
            && restored.deadline.equals(mine.deadline) && restored.criteria.equals(mine.criteria)
            && restored.description.equals(mine.description), "Save restores complete task data and reward state");
        require(reload.inventory.count(Game.Defense.ASSIGNMENT) == 1, "Reload keeps only unspent rewards");
        require(reload.tasks.completedOn(today, zone) == 2, "Today's count survives reload");

        checkTargeting(Game.Defense.ASSIGNMENT, 2);
        checkTargeting(Game.Defense.PRIBADI, 1);
        checkProgression(folder);
        checkDefeat();
        Files.writeString(path, "broken");
        try {
            save.load();
            throw new AssertionError("Corrupt save should not load");
        } catch (IOException expected) {
            require(Files.readString(path).equals("broken") && Files.readString(save.preserve()).equals("broken"),
                "Corrupt save remains recoverable");
        }
        System.out.println("Verified persistent tasks and rewards, relocation and upgrades, wave progression, quiz limit and save recovery.");
    }

    private static void checkTargeting(Game.Defense type, int simultaneous) {
        var game = new Game(new Road(1000), 400, 400, true);
        require(game.placeDefense(game.sites(type).getFirst(), type), "Build tower in targeting fixture");
        game.launchWave();
        int widestVolley = 0;
        for (int step = 0; step < 260 && game.breach() == null; step++) {
            game.update(16);
            int targets = (int) game.projectiles().stream().map(shot -> shot.sasaran).distinct().count();
            widestVolley = Math.max(widestVolley, targets);
        }
        require(widestVolley == simultaneous, type + " uses the intended number of targets");
    }

    private static void checkProgression(Path folder) throws IOException {
        var state = new GameState(1000, 1);
        var slots = new Placement(new Road(state.seed()));
        for (int i = 0; i < slots.slotCount(); i++) {
            var slot = slots.slot(i);
            state.restore(new GameState.Build(Game.Defense.PRIBADI, slot.kolom, slot.baris, 3));
        }
        var builds = state.defenses();
        for (int wave = 1; wave <= 4; wave++) {
            var game = prepare(state);
            require(game.launchWave() && game.wave() == wave, "Launch campaign wave " + wave);
            int quizzes = finish(game, true);
            require(quizzes <= 1 && game.baseHealth() > 0, "Prepared territory wins within one quiz");
            state.finishBattle(game);
            require(state.wave() == wave + 1 && state.defenses().equals(builds), "Victory advances wave and keeps towers");
        }
        var save = new SaveManager(folder.resolve("progression.properties"));
        save.write(state);
        require(save.load().wave() == 5, "Progress beyond three waves survives reload");
    }

    private static void checkDefeat() {
        var state = GameState.newTerritory(1000);
        var task = task(state, Game.Defense.PRIBADI, Instant.now());
        require(state.upgrade(state.defenses().getFirst()), "Spend upgrade reward before defeat");
        var buildings = state.defenses();
        var poorDefense = new Game(new Road(state.seed()), 400, 400, state.wave());
        poorDefense.launchWave();
        require(finish(poorDefense, false) == 1 && poorDefense.baseHealth() == 0, "Later breaches cause damage without more quizzes");
        state.finishBattle(poorDefense);
        require(state.wave() == 1 && state.defenses().equals(buildings), "Defeat preserves territory and allows retry");
        require(task.rewardSpent && state.inventory.count(task.category) == 0, "Retry does not restore spent rewards");
    }

    private static int finish(Game game, boolean pass) {
        int quizzes = 0;
        for (int step = 0; !game.isFinished() && step < 4_000; step++) {
            game.update(50);
            if (game.breach() != null) {
                quizzes++;
                game.resolveBreach(pass);
            }
        }
        require(game.isFinished(), "Battle ends in under 200 seconds");
        return quizzes;
    }

    private static Task task(GameState state, Game.Defense type, Instant at) {
        var task = new Task(UUID.randomUUID(), "Tugas " + type.label, type);
        state.tasks.add(task);
        state.tasks.setDone(task, true, at);
        return task;
    }

    static Game prepare(GameState state) {
        var game = new Game(new Road(state.seed()), 400, 400, state.wave());
        state.prepare(game);
        return game;
    }

    static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) throws IOException {
        run(Files.createTempDirectory("ambabo-campaign-check-"));
    }
}

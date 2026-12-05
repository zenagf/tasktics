package tasktics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

final class CampaignCheck {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");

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
        state.tasks.setDone(mine, false, now, ZONE);
        mine.category = Game.Defense.ASSIGNMENT;
        state.tasks.setDone(mine, true, now, ZONE);
        require(state.inventory.count(mine.category) == 1, "Spent reward cannot transfer or regenerate");
        state.tasks.setDone(historical, false, now, ZONE);
        require(state.inventory.count(historical.category) == 0, "Undo withdraws unused reward");
        state.tasks.setDone(historical, true, now.minusSeconds(86_400), ZONE);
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
        checkSaveLocation(folder.resolve("home"));
        checkExpandedMap(folder);
        checkStarterWaves();
        checkProgression(folder);
        checkDefeat();
        checkOverdue();
        checkRewardGuards(folder);
        Files.writeString(path, "broken");
        try {
            save.load();
            throw new AssertionError("Corrupt save should not load");
        } catch (IOException expected) {
            require(Files.readString(path).equals("broken") && Files.readString(save.preserve()).equals("broken"),
                "Corrupt save remains recoverable");
        }
        System.out.println("Verified persistent tasks and rewards, planning delay, daily stock limit, overdue enemies, relocation and upgrades, wave progression, quiz limit, legacy saves and save recovery.");
    }

    private static void checkSaveLocation(Path home) throws IOException {
        Path legacy = home.resolve(".ambabo/territory.properties");
        Path current = home.resolve(".tasktics/territory.properties");
        var save = SaveManager.personal(home);
        Files.createDirectories(legacy.getParent());
        Files.writeString(legacy, "broken");
        Path backup = save.preserve();
        require(backup.getParent().equals(current.getParent()) && Files.readString(backup).equals("broken"),
            "Preserve a corrupt legacy save before writing to the new location");

        new SaveManager(legacy).write(GameState.newTerritory(1000));
        String original = Files.readString(legacy);
        var resumed = save.load();
        require(resumed.seed() == 1000 && Files.notExists(current), "Load the legacy save before the first write");
        save.write(resumed);
        require(Files.readString(legacy).equals(original) && Files.isRegularFile(current),
            "Writing to the new location keeps the legacy save intact");

        save.write(GameState.newTerritory(1001));
        require(save.load().seed() == 1001, "Prefer the new save when both locations exist");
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

    private static void checkExpandedMap(Path folder) throws IOException {
        Path file = folder.resolve("original-map.properties");
        Files.writeString(file, """
            version=1
            seed=1000
            wave=3
            tasks=1
            task.0.id=0f048859-1566-4c88-87dc-89b334021720
            task.0.name=Rapikan meja
            task.0.category=CLEAN
            task.0.completed=2026-11-29T02:30:00Z
            task.0.spent=true
            defenses=3
            defense.0.type=PRIBADI
            defense.0.col=1
            defense.0.row=2
            defense.0.level=2
            defense.1.type=ASSIGNMENT
            defense.1.col=5
            defense.1.row=1
            defense.1.level=3
            defense.2.type=CLEAN
            defense.2.col=6
            defense.2.row=2
            defense.2.level=1
            """);
        var save = new SaveManager(file);
        var legacy = save.load();
        var expected = List.of(new GameState.Build(Game.Defense.PRIBADI, 2, 2, 2),
            new GameState.Build(Game.Defense.ASSIGNMENT, 6, 1, 3), new GameState.Build(Game.Defense.CLEAN, 7, 2, 1));
        require(legacy.defenses().equals(expected) && legacy.seed() == 1000 && legacy.wave() == 3,
            "Expanding the map keeps the relative positions, tower levels and wave of a version 1 save");
        require(legacy.tasks.all().getFirst().rewardSpent && legacy.inventory.count(Game.Defense.CLEAN) == 0,
            "Expanding the map preserves spent rewards");
        var road = new Road(legacy.seed());
        require(Math.abs(road.length(Road.KIRI) - (6.5 + Math.PI / 4)) < 1e-9
            && Math.abs(road.length(Road.KANAN) - (5.5 + Math.PI / 4)) < 1e-9,
            "Both approaches gain exactly one tile at seed 1000");
        save.write(legacy);
        require(save.load().defenses().equals(expected), "A migrated save loads without shifting defenses again");
    }

    private static void checkStarterWaves() {
        int[] layoutSeeds = {1000, 1001, 1002, 1003, 1004, 1008, 1009, 1010, 1011, 1016, 1024, 1061};
        for (int seed : layoutSeeds) {
            var state = GameState.newTerritory(seed);
            var waveOne = prepare(state);
            checkStarterVictory(waveOne, 1, seed);
            state.finishBattle(waveOne);

            var preparation = prepare(state);
            var starter = state.defenses().getFirst();
            var rightSlot = preparation.sites(starter.type()).stream()
                .filter(site -> site.col() > preparation.road().baseColumn())
                .findFirst().orElseThrow();
            require(state.relocate(preparation, starter, rightSlot), "Move starter to the right on seed " + seed);
            checkStarterVictory(prepare(state), 2, seed);
        }
    }

    private static void checkStarterVictory(Game game, int wave, int seed) {
        String scenario = "wave " + wave + " on seed " + seed;
        require(game.launchWave() && game.wave() == wave, "Launch " + scenario);
        require(finish(game, false) == 0 && game.baseHealth() == Game.NYAWA_BASE_MAKS,
            "Starter clears " + scenario + " at full health without a quiz");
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

    private static void checkOverdue() {
        var state = GameState.newTerritory(1000);
        LocalDateTime now = LocalDateTime.of(2026, 12, 5, 10, 0);
        Task late = open(state, "Laporan PBO", now.minusHours(2));
        open(state, "Cuci piring", now.minusDays(1));
        open(state, "Belum tenggat", now.plusHours(3));
        open(state, "Tanpa tenggat", null);
        Task doneLate = open(state, "Sudah dikumpul", now.minusHours(5));
        state.tasks.setDone(doneLate, true, Instant.now(), ZONE);
        require(state.tasks.overdue(now).stream().map(task -> task.name).toList().equals(List.of("Cuci piring", "Laporan PBO")),
            "Only unfinished tasks past their deadline are overdue, oldest first");

        int regular = WaveManager.plan(1).count();
        var game = new Game(new Road(state.seed()), 400, 400, state.wave());
        game.setOverdue(state.tasks.overdue(now).stream().map(task -> task.name).toList());
        game.launchWave();
        var enemies = game.enemies();
        require(enemies.length == regular + 2, "Each overdue task joins the wave");
        require(enemies[regular].tugas.equals("Cuci piring") && enemies[regular + 1].tugas.equals("Laporan PBO"),
            "Overdue enemies carry their task name");
        require(enemies[regular].nyawaMaks == 8 + WaveManager.OVERDUE_EXTRA_HP, "Overdue enemies are tougher");
        require(java.util.Arrays.stream(enemies).limit(regular).allMatch(enemy -> enemy.tugas == null), "Regular enemies stay unnamed");
        game.setOverdue(List.of());
        require(game.overdue().size() == 2, "The roster is fixed once a wave starts");

        state.tasks.setDone(late, true, Instant.now(), ZONE);
        var after = new Game(new Road(state.seed()), 400, 400, state.wave());
        after.setOverdue(state.tasks.overdue(now).stream().map(task -> task.name).toList());
        after.launchWave();
        require(after.enemies().length == regular + 1, "Finishing an overdue task removes its enemy");

        for (int i = 0; i < 5; i++) {
            open(state, "Tunggakan " + i, now.minusMinutes(10 + i));
        }
        var capped = new Game(new Road(state.seed()), 400, 400, state.wave());
        capped.setOverdue(state.tasks.overdue(now).stream().map(task -> task.name).toList());
        capped.launchWave();
        require(capped.enemies().length == regular + WaveManager.MAX_OVERDUE, "Overdue enemies are capped per wave");
    }

    private static void checkRewardGuards(Path folder) throws IOException {
        var state = GameState.newTerritory(1000);
        var tasks = state.tasks;
        Instant morning = LocalDate.of(2026, 12, 5).atTime(8, 0).atZone(ZONE).toInstant();

        var rushed = new Task(UUID.randomUUID(), "Langsung centang", Game.Defense.CLEAN);
        rushed.createdAt = morning;
        tasks.add(rushed);
        require(tasks.setDone(rushed, true, morning.plusSeconds(30), ZONE) == TaskManager.Outcome.TOO_SOON
            && state.inventory.count(Game.Defense.CLEAN) == 0, "A task checked right after creation earns no stock");
        require(tasks.waitLeft(rushed, morning.plusSeconds(30)).toSeconds() == 570, "The wait counts from creation");
        require(tasks.setDone(rushed, false, morning.plusSeconds(40), ZONE) == TaskManager.Outcome.REOPENED,
            "Reopening a task without stock withdraws nothing");
        require(tasks.setDone(rushed, true, morning.plus(TaskManager.PLAN_DELAY), ZONE) == TaskManager.Outcome.REWARDED
            && state.inventory.count(Game.Defense.CLEAN) == 1, "Rechecking after the planning delay earns stock");

        Instant later = morning.plusSeconds(3_600);
        var batch = new java.util.ArrayList<Task>();
        for (int i = 0; i < 5; i++) {
            var task = new Task(UUID.randomUUID(), "Rencana " + i, Game.Defense.ASSIGNMENT);
            task.createdAt = morning;
            tasks.add(task);
            batch.add(task);
        }
        for (int i = 0; i < 4; i++) {
            require(tasks.setDone(batch.get(i), true, later, ZONE) == TaskManager.Outcome.REWARDED, "Planned tasks earn stock");
        }
        require(tasks.setDone(batch.get(4), true, later, ZONE) == TaskManager.Outcome.DAILY_LIMIT
            && tasks.grantedOn(LocalDate.of(2026, 12, 5)) == TaskManager.DAILY_REWARDS, "The sixth reward of the day is refused");
        tasks.setDone(batch.get(4), false, later, ZONE);

        require(state.inventory.spend(Game.Defense.ASSIGNMENT, 1), "Spend one daily reward");
        Task spent = batch.stream().filter(task -> task.rewardSpent).findFirst().orElseThrow();
        tasks.setDone(spent, false, later, ZONE);
        require(tasks.setDone(batch.get(4), true, later, ZONE) == TaskManager.Outcome.DAILY_LIMIT,
            "Reopening a spent task does not free its daily slot");
        tasks.setDone(batch.get(4), false, later, ZONE);
        tasks.remove(spent);
        require(tasks.setDone(batch.get(4), true, later, ZONE) == TaskManager.Outcome.DAILY_LIMIT,
            "Deleting a spent task does not free its daily slot");
        tasks.setDone(batch.get(4), false, later, ZONE);

        Task unspent = batch.stream().filter(Task::hasReward).findFirst().orElseThrow();
        require(tasks.setDone(unspent, false, later, ZONE) == TaskManager.Outcome.WITHDRAWN, "Reopening unspent stock withdraws it");
        require(tasks.setDone(batch.get(4), true, later, ZONE) == TaskManager.Outcome.REWARDED,
            "A withdrawn reward frees its slot for another task");

        var save = new SaveManager(folder.resolve("rewards.properties"));
        save.write(state);
        var restored = save.load().tasks;
        Task back = restored.all().stream().filter(task -> task.id.equals(rushed.id)).findFirst().orElseThrow();
        require(back.createdAt.equals(rushed.createdAt) && back.rewardDay.equals(rushed.rewardDay)
            && restored.grantedOn(LocalDate.of(2026, 12, 5)) == TaskManager.DAILY_REWARDS, "Creation time and daily allowance survive reload");
        var extra = new Task(UUID.randomUUID(), "Setelah muat ulang", Game.Defense.PRIBADI);
        restored.add(extra);
        require(restored.setDone(extra, true, later, ZONE) == TaskManager.Outcome.DAILY_LIMIT, "A reload does not reset the allowance");

        Instant tomorrow = later.plusSeconds(86_400);
        require(tasks.setDone(unspent, true, tomorrow, ZONE) == TaskManager.Outcome.REWARDED, "The allowance resets the next day");
    }

    private static Task open(GameState state, String name, LocalDateTime deadline) {
        var task = new Task(UUID.randomUUID(), name, Game.Defense.ASSIGNMENT);
        task.deadline = deadline;
        state.tasks.add(task);
        return task;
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
        state.tasks.setDone(task, true, at, ZONE);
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
        run(Files.createTempDirectory("tasktics-campaign-check-"));
    }
}

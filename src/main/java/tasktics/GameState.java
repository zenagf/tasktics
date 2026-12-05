package tasktics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class GameState {
    record Build(Game.Defense type, int col, int row, int level) {
        Build {
            if (level < 1 || level > Inventory.MAX_LEVEL || (type == Game.Defense.CLEAN && level != 1)) {
                throw new IllegalArgumentException("Level pertahanan tidak valid");
            }
        }
    }

    private static final int FIRST_SEED = 1000;
    private static final int SEED_COUNT = 9000;

    private int seed;
    final TaskManager tasks = new TaskManager();
    final Inventory inventory = new Inventory(tasks);
    private final ArrayList<Build> defenses = new ArrayList<>();
    private int wave;

    GameState(int seed, int wave) {
        if (wave < 1) {
            throw new IllegalArgumentException("Nomor wave tidak valid");
        }
        this.seed = seed;
        this.wave = wave;
    }

    static GameState newTerritory(int seed) {
        var state = new GameState(seed, 1);
        var starter = new Placement(new Road(seed)).slot(0);
        state.restore(new Build(Game.Defense.PRIBADI, starter.kolom, starter.baris, 1));
        return state;
    }

    int seed() { return seed; }
    int wave() { return wave; }
    List<Build> defenses() { return List.copyOf(defenses); }

    void restore(Build build) { defenses.add(build); }

    boolean build(Game game, Game.Site site, Game.Defense type) {
        if (game.waveActive() || !game.sites(type).contains(site) || !inventory.spend(type, Inventory.BUILD_COST)) {
            return false;
        }
        defenses.add(new Build(type, site.col(), site.row(), 1));
        return true;
    }

    boolean relocate(Game game, Build build, Game.Site site) {
        if (game.waveActive() || build.type() == Game.Defense.CLEAN || !defenses.contains(build)
                || !game.sites(build.type()).contains(site)) {
            return false;
        }
        defenses.set(defenses.indexOf(build), new Build(build.type(), site.col(), site.row(), build.level()));
        return true;
    }

    boolean upgrade(Build build) {
        int index = defenses.indexOf(build);
        if (index < 0 || build.type() == Game.Defense.CLEAN || build.level() >= Inventory.MAX_LEVEL
                || !inventory.spend(build.type(), build.level())) {
            return false;
        }
        defenses.set(index, new Build(build.type(), build.col(), build.row(), build.level() + 1));
        return true;
    }

    boolean changeMap(Game current, int firstSeed) {
        if (current.waveActive() || current.road().seed() != seed) {
            return false;
        }
        long mineCount = defenses.stream().filter(build -> build.type() == Game.Defense.CLEAN).count();
        Placement oldSlots = current.placement();
        for (int offset = 0; offset < SEED_COUNT; offset++) {
            int candidate = FIRST_SEED + Math.floorMod(firstSeed - FIRST_SEED + offset, SEED_COUNT);
            Road road = new Road(candidate);
            if (road.sameLayout(current.road())) {
                continue;
            }
            Game terrain = new Game(road, 0, 0, wave);
            var mineSites = new ArrayList<>(terrain.sites(Game.Defense.CLEAN));
            Placement newSlots = terrain.placement();
            if (mineSites.size() < mineCount || newSlots.slotCount() < oldSlots.slotCount()) {
                continue;
            }
            var moved = new ArrayList<Build>();
            for (Build build : defenses) {
                if (build.type() == Game.Defense.CLEAN) {
                    Game.Site site = mineSites.stream().min(Comparator.comparingInt(next ->
                        Math.abs(next.col() - build.col()) + Math.abs(next.row() - build.row()))).orElseThrow();
                    mineSites.remove(site);
                    moved.add(new Build(build.type(), site.col(), site.row(), build.level()));
                } else {
                    int slotIndex = oldSlots.findSlot(build.col(), build.row()).nomor - 1;
                    Placement.Slot slot = newSlots.slot(slotIndex);
                    moved.add(new Build(build.type(), slot.kolom, slot.baris, build.level()));
                }
            }
            seed = candidate;
            defenses.clear();
            defenses.addAll(moved);
            return true;
        }
        return false;
    }

    void prepare(Game game) {
        for (Build build : defenses) {
            Game.Site site = game.sites(build.type()).stream()
                .filter(s -> s.col() == build.col() && s.row() == build.row())
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Posisi pertahanan tidak valid"));
            if (!game.placeDefense(site, build.type(), build.level())) {
                throw new IllegalArgumentException("Posisi pertahanan tidak dapat digunakan");
            }
        }
    }

    void finishBattle(Game game) {
        if (!game.isFinished() || game.wave() != wave) {
            throw new IllegalStateException("Battle belum selesai");
        }
        defenses.removeIf(build -> build.type() == Game.Defense.CLEAN && game.mines().stream()
            .noneMatch(mine -> mine.col() == build.col() && mine.row() == build.row()));
        if (game.baseHealth() > 0) {
            wave++;
        }
    }
}

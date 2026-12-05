package tasktics;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Properties;
import java.util.UUID;

final class SaveManager {
    private static final String VERSION = "2";
    private static final int ORIGINAL_MAP_COLUMNS = 7;
    private static final int GRANT_HISTORY_DAYS = 7;
    private final Path path;
    private final Path legacyPath;

    SaveManager(Path path) {
        this(path, null);
    }

    private SaveManager(Path path, Path legacyPath) {
        this.path = path.toAbsolutePath();
        this.legacyPath = legacyPath;
    }

    static SaveManager personal(Path home) {
        return new SaveManager(home.resolve(".tasktics/territory.properties"), home.resolve(".ambabo/territory.properties"));
    }

    private Path readPath() {
        return legacyPath != null && Files.notExists(path) ? legacyPath : path;
    }

    GameState load() throws IOException {
        Properties data = new Properties();
        try (var reader = Files.newBufferedReader(readPath())) {
            data.load(reader);
            int savedMapColumns = switch (required(data, "version")) {
                case "1" -> ORIGINAL_MAP_COLUMNS;
                case VERSION -> Road.JUMLAH_KOLOM;
                default -> throw new IllegalArgumentException("Versi simpanan tidak dikenal");
            };
            int columnOffset = (Road.JUMLAH_KOLOM - savedMapColumns) / 2;
            var state = new GameState(number(data, "seed"), number(data, "wave"));
            var ids = new HashSet<UUID>();
            // Saves written before the daily stock allowance keep every completed task's stock.
            boolean legacyRewards = !data.containsKey("grants");
            for (int i = 0, count = number(data, "tasks"); i < count; i++) {
                String key = "task." + i + ".";
                var task = new Task(UUID.fromString(required(data, key + "id")),
                    required(data, key + "name"), Game.Defense.valueOf(required(data, key + "category")));
                if (!ids.add(task.id)) {
                    throw new IllegalArgumentException("ID tugas ganda");
                }
                task.description = data.getProperty(key + "description", "");
                task.criteria = data.getProperty(key + "criteria", "");
                if (data.containsKey(key + "deadline")) {
                    task.deadline = LocalDateTime.parse(data.getProperty(key + "deadline"));
                }
                if (data.containsKey(key + "completed")) {
                    task.completedAt = Instant.parse(data.getProperty(key + "completed"));
                }
                if (data.containsKey(key + "created")) {
                    task.createdAt = Instant.parse(data.getProperty(key + "created"));
                }
                if (data.containsKey(key + "rewardDay")) {
                    task.rewardDay = LocalDate.parse(data.getProperty(key + "rewardDay"));
                } else if (legacyRewards && task.completedAt != null) {
                    task.rewardDay = task.completionDate(ZoneId.systemDefault());
                }
                task.rewardSpent = switch (required(data, key + "spent")) {
                    case "true" -> true;
                    case "false" -> false;
                    default -> throw new IllegalArgumentException("Status hadiah tidak valid");
                };
                state.tasks.add(task);
                if (legacyRewards && task.rewardDay != null) {
                    state.tasks.restoreGrant(task.rewardDay, state.tasks.grantedOn(task.rewardDay) + 1);
                }
            }
            for (int i = 0, count = legacyRewards ? 0 : number(data, "grants"); i < count; i++) {
                String key = "grant." + i + ".";
                state.tasks.restoreGrant(LocalDate.parse(required(data, key + "day")), number(data, key + "count"));
            }
            for (int i = 0, count = number(data, "defenses"); i < count; i++) {
                String key = "defense." + i + ".";
                int column = number(data, key + "col");
                if (column < 0 || column >= savedMapColumns) {
                    throw new IllegalArgumentException("Kolom pertahanan tidak valid");
                }
                state.restore(new GameState.Build(Game.Defense.valueOf(required(data, key + "type")),
                    column + columnOffset, number(data, key + "row"), number(data, key + "level")));
            }
            state.prepare(new Game(new Road(state.seed()), 0, 0, state.wave()));
            return state;
        } catch (IllegalArgumentException | java.time.DateTimeException ex) {
            throw new IOException("Simpanan tidak valid", ex);
        }
    }

    void write(GameState state) throws IOException {
        Properties data = new Properties();
        data.setProperty("version", VERSION);
        data.setProperty("seed", Integer.toString(state.seed()));
        data.setProperty("wave", Integer.toString(state.wave()));
        var tasks = state.tasks.all();
        data.setProperty("tasks", Integer.toString(tasks.size()));
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            String key = "task." + i + ".";
            data.setProperty(key + "id", task.id.toString());
            data.setProperty(key + "name", task.name);
            data.setProperty(key + "category", task.category.name());
            data.setProperty(key + "description", task.description);
            data.setProperty(key + "criteria", task.criteria);
            data.setProperty(key + "spent", Boolean.toString(task.rewardSpent));
            if (task.deadline != null) {
                data.setProperty(key + "deadline", task.deadline.toString());
            }
            if (task.completedAt != null) {
                data.setProperty(key + "completed", task.completedAt.toString());
            }
            if (task.createdAt != null) {
                data.setProperty(key + "created", task.createdAt.toString());
            }
            if (task.rewardDay != null) {
                data.setProperty(key + "rewardDay", task.rewardDay.toString());
            }
        }
        var grants = state.tasks.grants();
        LocalDate oldest = grants.keySet().stream().max(LocalDate::compareTo)
            .map(latest -> latest.minusDays(GRANT_HISTORY_DAYS)).orElse(LocalDate.MIN);
        var kept = grants.entrySet().stream().filter(entry -> !entry.getKey().isBefore(oldest))
            .sorted(java.util.Map.Entry.comparingByKey()).toList();
        data.setProperty("grants", Integer.toString(kept.size()));
        for (int i = 0; i < kept.size(); i++) {
            data.setProperty("grant." + i + ".day", kept.get(i).getKey().toString());
            data.setProperty("grant." + i + ".count", Integer.toString(kept.get(i).getValue()));
        }
        var defenses = state.defenses();
        data.setProperty("defenses", Integer.toString(defenses.size()));
        for (int i = 0; i < defenses.size(); i++) {
            var defense = defenses.get(i);
            String key = "defense." + i + ".";
            data.setProperty(key + "type", defense.type().name());
            data.setProperty(key + "col", Integer.toString(defense.col()));
            data.setProperty(key + "row", Integer.toString(defense.row()));
            data.setProperty(key + "level", Integer.toString(defense.level()));
        }
        Files.createDirectories(path.getParent());
        Path pending = Files.createTempFile(path.getParent(), "tasktics-", ".save");
        try {
            try (var writer = Files.newBufferedWriter(pending)) {
                data.store(writer, "Tasktics");
            }
            try {
                Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    Path preserve() throws IOException {
        Path source = readPath();
        Files.createDirectories(path.getParent());
        return Files.copy(source, path.resolveSibling(path.getFileName() + ".backup-" + UUID.randomUUID()));
    }

    private static String required(Properties data, String key) {
        String value = data.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("Data hilang: " + key);
        }
        return value;
    }

    private static int number(Properties data, String key) {
        int value = Integer.parseInt(required(data, key));
        if (value < 0) {
            throw new IllegalArgumentException("Nilai negatif: " + key);
        }
        return value;
    }
}

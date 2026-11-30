import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Properties;
import java.util.UUID;

final class SaveManager {
    private final Path path;

    SaveManager(Path path) {
        this.path = path.toAbsolutePath();
    }

    static SaveManager personal() {
        return new SaveManager(Path.of(System.getProperty("user.home"), ".ambabo", "territory.properties"));
    }

    GameState load() throws IOException {
        Properties data = new Properties();
        try (var reader = Files.newBufferedReader(path)) {
            data.load(reader);
            if (!required(data, "version").equals("1")) {
                throw new IllegalArgumentException("Versi simpanan tidak dikenal");
            }
            var state = new GameState(number(data, "seed"), number(data, "wave"));
            var ids = new HashSet<UUID>();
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
                task.rewardSpent = switch (required(data, key + "spent")) {
                    case "true" -> true;
                    case "false" -> false;
                    default -> throw new IllegalArgumentException("Status hadiah tidak valid");
                };
                state.tasks.add(task);
            }
            for (int i = 0, count = number(data, "defenses"); i < count; i++) {
                String key = "defense." + i + ".";
                state.restore(new GameState.Build(Game.Defense.valueOf(required(data, key + "type")),
                    number(data, key + "col"), number(data, key + "row"), number(data, key + "level")));
            }
            state.prepare(new Game(new Road(state.seed()), 0, 0, state.wave()));
            return state;
        } catch (IllegalArgumentException | java.time.DateTimeException ex) {
            throw new IOException("Simpanan tidak valid", ex);
        }
    }

    void write(GameState state) throws IOException {
        Properties data = new Properties();
        data.setProperty("version", "1");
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
        Path pending = Files.createTempFile(path.getParent(), "ambabo-", ".save");
        try {
            try (var writer = Files.newBufferedWriter(pending)) {
                data.store(writer, "Projek Ambabo");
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
        return Files.copy(path, path.resolveSibling(path.getFileName() + ".backup-" + UUID.randomUUID()));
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

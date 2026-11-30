import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

final class Task {
    final UUID id;
    String name;
    Game.Defense category;
    String description;
    String criteria;
    LocalDateTime deadline;
    Instant completedAt;
    boolean rewardSpent;

    Task(UUID id, String name, Game.Defense category) {
        if (name.isBlank()) {
            throw new IllegalArgumentException("Nama tugas kosong");
        }
        this.id = id;
        this.name = name;
        this.category = category;
        description = "";
        criteria = "";
    }

    boolean hasReward() { return completedAt != null && !rewardSpent; }

    LocalDate completionDate(ZoneId zone) {
        return completedAt.atZone(zone).toLocalDate();
    }

    String rewardStatus() {
        return rewardSpent ? "Stok terpakai" : (hasReward() ? "Stok tersedia" : "Terbuka");
    }
}

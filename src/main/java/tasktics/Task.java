package tasktics;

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
    /** When the player wrote the task down, or null for tasks from saves that predate it. */
    Instant createdAt;
    Instant completedAt;
    /** The day whose stock allowance this task used, or null when it earned no stock. */
    LocalDate rewardDay;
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

    boolean hasReward() { return completedAt != null && rewardDay != null && !rewardSpent; }

    LocalDate completionDate(ZoneId zone) {
        return completedAt.atZone(zone).toLocalDate();
    }

    String rewardStatus() {
        if (rewardSpent) {
            return "Stok terpakai";
        }
        if (hasReward()) {
            return "Stok tersedia";
        }
        return completedAt == null ? "Terbuka" : "Tanpa stok";
    }
}

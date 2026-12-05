import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class TaskManager {
    private final ArrayList<Task> tasks = new ArrayList<>();

    List<Task> all() { return List.copyOf(tasks); }
    void add(Task task) { tasks.add(task); }
    void remove(Task task) { tasks.remove(task); }

    void setDone(Task task, boolean done, Instant now) {
        if (!done) {
            task.completedAt = null;
        } else if (task.completedAt == null) {
            task.completedAt = now;
        }
    }

    long completedOn(LocalDate day, ZoneId zone) {
        return tasks.stream()
            .filter(task -> task.completedAt != null && task.completionDate(zone).equals(day))
            .count();
    }

    List<Task> overdue(LocalDateTime now) {
        return tasks.stream()
            .filter(task -> task.completedAt == null && task.deadline != null && task.deadline.isBefore(now))
            .sorted(Comparator.comparing(task -> task.deadline))
            .toList();
    }
}

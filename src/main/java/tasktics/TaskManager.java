package tasktics;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class TaskManager {
    /** A task must exist this long before finishing it earns stock, so planning comes before the reward. */
    static final Duration PLAN_DELAY = Duration.ofMinutes(10);
    static final int DAILY_REWARDS = 5;

    enum Outcome { REWARDED, TOO_SOON, DAILY_LIMIT, ALREADY_SPENT, WITHDRAWN, REOPENED }

    private final ArrayList<Task> tasks = new ArrayList<>();
    // Stock granted per day. Spent stock keeps its slot even if its task is reopened or deleted.
    private final TreeMap<LocalDate, Integer> grants = new TreeMap<>();

    List<Task> all() { return List.copyOf(tasks); }
    void add(Task task) { tasks.add(task); }

    void remove(Task task) {
        if (tasks.remove(task) && task.hasReward()) {
            release(task);
        }
    }

    Outcome setDone(Task task, boolean done, Instant now, ZoneId zone) {
        if (!done) {
            task.completedAt = null;
            if (task.rewardDay != null && !task.rewardSpent) {
                release(task);
                return Outcome.WITHDRAWN;
            }
            return Outcome.REOPENED;
        }
        if (task.completedAt == null) {
            task.completedAt = now;
        }
        if (task.rewardSpent) {
            return Outcome.ALREADY_SPENT;
        }
        if (task.rewardDay != null) {
            return Outcome.REWARDED;
        }
        if (!waitLeft(task, now).isZero()) {
            return Outcome.TOO_SOON;
        }
        LocalDate day = now.atZone(zone).toLocalDate();
        if (grantedOn(day) >= DAILY_REWARDS) {
            return Outcome.DAILY_LIMIT;
        }
        task.rewardDay = day;
        grants.merge(day, 1, Integer::sum);
        return Outcome.REWARDED;
    }

    Duration waitLeft(Task task, Instant now) {
        if (task.createdAt == null) {
            return Duration.ZERO;
        }
        Duration left = PLAN_DELAY.minus(Duration.between(task.createdAt, now));
        return left.isNegative() ? Duration.ZERO : left;
    }

    int grantedOn(LocalDate day) { return grants.getOrDefault(day, 0); }

    Map<LocalDate, Integer> grants() { return Map.copyOf(grants); }

    void restoreGrant(LocalDate day, int count) {
        if (count > 0) {
            grants.put(day, count);
        }
    }

    private void release(Task task) {
        grants.computeIfPresent(task.rewardDay, (day, count) -> count > 1 ? count - 1 : null);
        task.rewardDay = null;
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

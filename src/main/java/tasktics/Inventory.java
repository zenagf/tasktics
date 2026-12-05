package tasktics;

final class Inventory {
    static final int BUILD_COST = 1;
    static final int MAX_LEVEL = 3;

    private final TaskManager tasks;

    Inventory(TaskManager tasks) {
        this.tasks = tasks;
    }

    int count(Game.Defense category) {
        return (int) tasks.all().stream().filter(task -> task.category == category && task.hasReward()).count();
    }

    boolean spend(Game.Defense category, int cost) {
        var units = tasks.all().stream()
            .filter(task -> task.category == category && task.hasReward()).limit(cost).toList();
        if (units.size() != cost) {
            return false;
        }
        units.forEach(task -> task.rewardSpent = true);
        return true;
    }
}

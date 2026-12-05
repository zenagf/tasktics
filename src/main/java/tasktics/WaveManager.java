package tasktics;

final class WaveManager {
    private static final int START_COUNT = 10;
    private static final int MAX_COUNT = 24;
    private static final double START_INTERVAL = 6.2;
    private static final double MIN_INTERVAL = 3.4;
    private static final int MAX_EXTRA_HP = 18;
    static final int MAX_OVERDUE = 3;
    static final int OVERDUE_EXTRA_HP = 6;

    record Plan(int count, double intervalSeconds, int bonusHealth) {}

    static Plan plan(int wave) {
        int growth = Math.min(24, wave - 1);
        return new Plan(Math.min(MAX_COUNT, START_COUNT + 2 * growth),
            Math.max(MIN_INTERVAL, START_INTERVAL - growth * 0.12),
            Math.min(MAX_EXTRA_HP, (wave - 1) / 2));
    }

    static boolean skeleton(int wave, int index) {
        return (index + wave - 1) % (wave < 4 ? 3 : 2) == 0;
    }

    static int route(int wave, int index) {
        return switch (wave) {
            case 1 -> Road.KIRI;
            case 2 -> Road.KANAN;
            default -> (wave + index) % 2;
        };
    }

    static String entrances(int wave) {
        return switch (wave) {
            case 1 -> "Kiri";
            case 2 -> "Kanan";
            default -> "Kiri dan kanan";
        };
    }
}

package tasktics;

import java.util.Random;

final class Road {
    static final double PIKSEL_TIMUR = 128;
    static final double PIKSEL_SELATAN = 110.85125168440814;
    static final double PIKSEL_TINGGI = 64;
    static final double TINGGI_RUMPUT = 0.2;
    static final double TINGGI_JALUR = 0.1;
    static final int KIRI = 0;
    static final int KANAN = 1;
    static final int JUMLAH_KOLOM = 9;
    static final int JUMLAH_BARIS = 5;
    static final int BARIS_BASE = JUMLAH_BARIS - 1;
    static final int KOLOM_BASE_AWAL = JUMLAH_KOLOM / 2 - 1;
    private static final double PANJANG_BELOKAN = Math.PI / 4;
    private static final double[] JARAK_TANJAKAN = {0, 0.137103, 0.269258, 0.391697, 0.5};
    private static final double[] TINGGI_TANJAKAN = {0.2, 0.1934592, 0.1740729, 0.1425403, TINGGI_JALUR};

    private final int seed;
    private final int kolomBase;
    private final int[] barisMasuk = new int[2];
    private final String[][] petak = new String[JUMLAH_BARIS][JUMLAH_KOLOM];
    private final int kolomTanjakan;
    private final int barisTanjakan;

    Road(int seed) {
        this.seed = seed;
        Random acak = new Random(seed);
        kolomBase = KOLOM_BASE_AWAL + acak.nextInt(3);
        barisMasuk[KIRI] = 1 + acak.nextInt(2);
        barisMasuk[KANAN] = 1 + acak.nextInt(2);
        int jalurTanjakan = acak.nextInt(2);
        kolomTanjakan = approachColumn(jalurTanjakan);
        barisTanjakan = barisMasuk[jalurTanjakan];

        for (int baris = 0; baris < JUMLAH_BARIS; baris++) {
            for (int kolom = 0; kolom < JUMLAH_KOLOM; kolom++) {
                petak[baris][kolom] = "tile";
            }
        }
        petak[0][KOLOM_BASE_AWAL + acak.nextInt(2)] = "tile_tree_quad";
        for (int kolom = 0; kolom < kolomBase; kolom++) {
            petak[barisMasuk[KIRI]][kolom] = "tile_straight_east";
        }
        for (int kolom = kolomBase + 1; kolom < JUMLAH_KOLOM; kolom++) {
            petak[barisMasuk[KANAN]][kolom] = "tile_straight_east";
        }
        petak[barisTanjakan][kolomTanjakan] = "tile_bump_east";

        int barisKiri = barisMasuk[KIRI];
        int barisKanan = barisMasuk[KANAN];
        for (int baris = Math.min(barisKiri, barisKanan); baris < BARIS_BASE; baris++) {
            petak[baris][kolomBase] = "tile_straight_south";
        }
        if (barisKiri == barisKanan) {
            petak[barisKiri][kolomBase] = "tile_split_south";
        } else if (barisKiri < barisKanan) {
            petak[barisKiri][kolomBase] = "tile_corner_round_west";
            petak[barisKanan][kolomBase] = "tile_split_east";
        } else {
            petak[barisKanan][kolomBase] = "tile_corner_round_south";
            petak[barisKiri][kolomBase] = "tile_split_west";
        }
        petak[BARIS_BASE][kolomBase] = "tile_end_round_north";
    }

    int seed() { return seed; }
    int baseColumn() { return kolomBase; }
    static int approachColumn(int jalur) { return jalur == KIRI ? 2 : JUMLAH_KOLOM - 3; }
    int entryRow(int jalur) { return barisMasuk[jalur]; }
    int mergeRow() { return Math.max(barisMasuk[KIRI], barisMasuk[KANAN]); }
    String tile(int kolom, int baris) { return petak[baris][kolom]; }

    boolean sameLayout(Road petaLain) {
        return kolomBase == petaLain.kolomBase
            && barisMasuk[KIRI] == petaLain.barisMasuk[KIRI] && barisMasuk[KANAN] == petaLain.barisMasuk[KANAN];
    }

    private int cornerDistance(int jalur) {
        return jalur == KIRI ? kolomBase : JUMLAH_KOLOM - 1 - kolomBase;
    }

    double mergeDistance(int jalur) {
        return cornerDistance(jalur) + PANJANG_BELOKAN + mergeRow() - entryRow(jalur);
    }

    double length(int jalur) {
        return mergeDistance(jalur) + BARIS_BASE - (mergeRow() + 0.5);
    }

    Point position(int jalur, double jarak) {
        int baris = entryRow(jalur);
        int jarakBelok = cornerDistance(jalur);
        String arahMasuk = jalur == KIRI ? "east" : "west";
        if (jarak < jarakBelok) {
            double kolom = jalur == KIRI ? jarak - 0.5 : JUMLAH_KOLOM - 0.5 - jarak;
            return new Point(kolom, baris, arahMasuk);
        }
        if (jarak < jarakBelok + PANJANG_BELOKAN) {
            double sudut = (jarak - jarakBelok) * 2;
            double kolomKiri = kolomBase - 0.5 + 0.5 * Math.sin(sudut);
            double kolom = jalur == KIRI ? kolomKiri : 2 * kolomBase - kolomKiri;
            String arah = sudut < Math.PI / 4 ? arahMasuk : "south";
            return new Point(kolom, baris + 0.5 - 0.5 * Math.cos(sudut), arah);
        }
        return new Point(kolomBase, baris + 0.5 + jarak - jarakBelok - PANJANG_BELOKAN, "south");
    }

    boolean isRoadTile(int kolom, int baris) {
        String gambar = tile(kolom, baris);
        return !gambar.equals("tile") && !gambar.equals("tile_tree_quad");
    }

    double height(double kolom, double baris) {
        double jarakPuncak = Math.abs(kolom - kolomTanjakan);
        if (baris == barisTanjakan) {
            for (int indeks = 1; indeks < JARAK_TANJAKAN.length; indeks++) {
                if (jarakPuncak < JARAK_TANJAKAN[indeks]) {
                    double bagian = (jarakPuncak - JARAK_TANJAKAN[indeks - 1]) / (JARAK_TANJAKAN[indeks] - JARAK_TANJAKAN[indeks - 1]);
                    return TINGGI_TANJAKAN[indeks - 1] + bagian * (TINGGI_TANJAKAN[indeks] - TINGGI_TANJAKAN[indeks - 1]);
                }
            }
        }
        return TINGGI_JALUR;
    }

    static double screenX(double kolom) {
        return kolom * PIKSEL_TIMUR;
    }

    static double screenY(double baris, double tinggi) {
        return baris * PIKSEL_SELATAN - tinggi * PIKSEL_TINGGI;
    }

    static final class Point {
        final double kolom;
        final double baris;
        final String arah;

        Point(double kolom, double baris, String arah) {
            this.kolom = kolom;
            this.baris = baris;
            this.arah = arah;
        }
    }
}

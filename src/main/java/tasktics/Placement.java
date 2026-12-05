package tasktics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

final class Placement {
    private static final String[] JENIS_DEKORASI = {"detail_tree", "detail_tree_large", "detail_rocks"};
    private static final double SETENGAH_TOWER = 0.55;
    private static final double SETENGAH_DEKORASI = 0.35;
    private final ArrayList<Slot> daftarSlot = new ArrayList<>();
    private final String[][] dekorasi = new String[Road.JUMLAH_BARIS][Road.JUMLAH_KOLOM];

    Placement(Road peta) {
        for (int jalur = Road.KIRI; jalur <= Road.KANAN; jalur++) {
            int kolom = Road.approachColumn(jalur);
            int geserKolom = jalur == Road.KIRI ? -1 : 1;
            int barisMasuk = peta.entryRow(jalur);
            addSlot(peta, kolom, barisMasuk + 1, geserKolom, 1);
            addSlot(peta, kolom, barisMasuk - 1, geserKolom, -1);
        }

        Random acak = new Random(peta.seed());
        ArrayList<int[]> petakKosong = new ArrayList<>();
        for (int baris = 0; baris < Road.JUMLAH_BARIS; baris++) {
            for (int kolom = 0; kolom < Road.JUMLAH_KOLOM; kolom++) {
                if (peta.tile(kolom, baris).equals("tile") && freeForDecoration(kolom, baris)) {
                    petakKosong.add(new int[] {kolom, baris});
                }
            }
        }
        Collections.shuffle(petakKosong, acak);
        for (int indeks = 0; indeks < Math.min(6, petakKosong.size()); indeks++) {
            int[] petak = petakKosong.get(indeks);
            dekorasi[petak[1]][petak[0]] = JENIS_DEKORASI[acak.nextInt(JENIS_DEKORASI.length)];
        }
    }

    private void addSlot(Road peta, int kolom, int baris, int geserKolom, int geserBaris) {
        if (!peta.tile(kolom, baris).equals("tile")) {
            return;
        }
        // Geser sedikit menjauh dari jalur supaya alas tower persegi muat.
        double posisiKolom = kolom + geserKolom * 0.12;
        double posisiBaris = baris + (geserBaris > 0 ? 0.32 : -0.12);
        for (int y = 0; y < Road.JUMLAH_BARIS; y++) {
            for (int x = 0; x < Road.JUMLAH_KOLOM; x++) {
                boolean base = x == peta.baseColumn() && y == Road.BARIS_BASE;
                double jarakAman = SETENGAH_TOWER + (base ? SETENGAH_TOWER : 0.5);
                if (!peta.tile(x, y).equals("tile") && Math.abs(posisiKolom - x) < jarakAman
                        && Math.abs(posisiBaris - y) < jarakAman) {
                    return;
                }
            }
        }
        daftarSlot.add(new Slot(daftarSlot.size() + 1, kolom, baris, posisiKolom, posisiBaris));
    }

    private boolean freeForDecoration(int kolom, int baris) {
        double jarakAman = SETENGAH_TOWER + SETENGAH_DEKORASI;
        for (Slot slot : daftarSlot) {
            if (Math.abs(slot.posisiKolom - kolom) < jarakAman && Math.abs(slot.posisiBaris - baris) < jarakAman) {
                return false;
            }
        }
        return true;
    }

    String decoration(int kolom, int baris) { return dekorasi[baris][kolom]; }
    int slotCount() { return daftarSlot.size(); }
    Slot slot(int indeks) { return daftarSlot.get(indeks); }

    Slot findSlot(int kolom, int baris) {
        for (Slot slot : daftarSlot) {
            if (slot.kolom == kolom && slot.baris == baris) {
                return slot;
            }
        }
        return null;
    }

    static final class Slot {
        final int nomor;
        final int kolom;
        final int baris;
        final double posisiKolom;
        final double posisiBaris;
        private boolean terisi;

        Slot(int nomor, int kolom, int baris, double posisiKolom, double posisiBaris) {
            this.nomor = nomor;
            this.kolom = kolom;
            this.baris = baris;
            this.posisiKolom = posisiKolom;
            this.posisiBaris = posisiBaris;
        }

        boolean isOccupied() { return terisi; }

        void occupy() {
            terisi = true;
        }
    }
}

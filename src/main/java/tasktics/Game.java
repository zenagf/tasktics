package tasktics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class Game {
    private static final double KECEPATAN_JALAN = 0.85;
    private static final double JEDA_SETELAH_MATI = 500;
    private static final double JEDA_ANTAR_WAVE = 900;
    private static final int[][] JALUR_WAVE = {
        {Road.KIRI, Road.KIRI},
        {Road.KANAN, Road.KANAN},
        {Road.KIRI, Road.KANAN}
    };
    static final int JUMLAH_WAVE = JALUR_WAVE.length;
    static final int NYAWA_BASE_MAKS = 6;
    enum Defense {
        CLEAN("Kebersihan", "Ranjau jalan", "weapon_ammo_cannonball"),
        ASSIGNMENT("Tugas kuliah", "Serangan area", "tower_square_build_a"),
        PRIBADI("Pribadi", "Target tunggal", "tower_round_build_a");

        final String label;
        final String role;
        final String sprite;

        Defense(String label, String role, String sprite) {
            this.label = label;
            this.role = role;
            this.sprite = sprite;
        }

        @Override public String toString() { return label; }
    }

    record Site(int col, int row, double x, double y) {}

    private final Road peta;
    private final boolean manualWaves;
    private final int campaignWave;
    private final double skeletonDeath;
    private final double slimeDeath;
    private boolean quizUsed;
    private final ArrayList<Site> mines = new ArrayList<>();
    private Enemy breach;
    private boolean waveActive;
    private List<String> overdue = List.of();

    private final Placement penempatan;
    private Enemy[] daftarMusuh;
    private final ArrayList<Tower> daftarTower = new ArrayList<>();
    private final ArrayList<Projectile> daftarPeluru = new ArrayList<>();
    private int nomorWave;
    private int nyawaBase;
    private double waktuJeda;
    private boolean selesai;

    Game(Road peta, double durasiMatiSkeleton, double durasiMatiSlime) {
        this(peta, durasiMatiSkeleton, durasiMatiSlime, false);
    }

    Game(Road peta, double durasiMatiSkeleton, double durasiMatiSlime, boolean manualWaves) {
        this(peta, durasiMatiSkeleton, durasiMatiSlime, manualWaves, 0);
    }

    Game(Road peta, double durasiMatiSkeleton, double durasiMatiSlime, int campaignWave) {
        this(peta, durasiMatiSkeleton, durasiMatiSlime, true, campaignWave);
    }

    private Game(Road peta, double durasiMatiSkeleton, double durasiMatiSlime, boolean manualWaves, int campaignWave) {
        this.peta = peta;
        this.manualWaves = manualWaves;
        this.campaignWave = campaignWave;
        skeletonDeath = durasiMatiSkeleton;
        slimeDeath = durasiMatiSlime;
        penempatan = new Placement(peta);
        daftarMusuh = new Enemy[] {
            new Enemy(peta, "skeleton", "run", 8, 0.85, durasiMatiSkeleton),
            new Enemy(peta, "slime", "walk", 6, 0.32, durasiMatiSlime)
        };
        restart();
    }

    void update(double milidetik) {
        if (selesai || !waveActive || breach != null) {
            return;
        }
        for (Enemy musuh : daftarMusuh) {
            if (musuh.update(milidetik)) {
                if (manualWaves && (campaignWave == 0 || !quizUsed)) {
                    quizUsed = true;
                    breach = musuh;
                    return;
                }
                damageBase(1);
                if (selesai) {
                    return;
                }
            }
        }

        triggerMines();

        if (Arrays.stream(daftarMusuh).allMatch(enemy -> enemy.selesai)) {
            daftarPeluru.clear();
            waktuJeda += milidetik;
            if (waktuJeda >= JEDA_ANTAR_WAVE) {
                if (campaignWave > 0 || nomorWave == JUMLAH_WAVE) {
                    selesai = true;
                    waveActive = false;
                } else if (manualWaves) {
                    waveActive = false;
                } else {
                    nomorWave++;
                    startWave();
                }
            }
            return;
        }

        for (int indeks = daftarPeluru.size() - 1; indeks >= 0; indeks--) {
            Projectile peluru = daftarPeluru.get(indeks);
            if (peluru.update(milidetik)) {
                daftarPeluru.remove(indeks);
            }
        }

        for (Tower tower : daftarTower) {
            tower.fire(milidetik, daftarMusuh, daftarPeluru);
        }
    }

    void restart() {
        nomorWave = manualWaves ? Math.max(0, campaignWave - 1) : 1;
        nyawaBase = NYAWA_BASE_MAKS;
        selesai = false;
        breach = null;
        waveActive = false;
        if (manualWaves) {
            for (Enemy enemy : daftarMusuh) {
                enemy.selesai = true;
            }
        } else {
            startWave();
        }
    }

    void setOverdue(List<String> names) {
        if (!waveActive) {
            overdue = List.copyOf(names.subList(0, Math.min(names.size(), WaveManager.MAX_OVERDUE)));
        }
    }

    List<String> overdue() { return overdue; }

    boolean launchWave() {
        if (!manualWaves || waveActive || selesai) {
            return false;
        }
        nomorWave++;
        startWave();
        return true;
    }

    boolean waveActive() { return waveActive; }
    Enemy breach() { return breach; }

    void resolveBreach(boolean answered) {
        if (breach != null) {
            breach = null;
            if (!answered) {
                damageBase(2);
            }
        }
    }

    private void damageBase(int damage) {
        nyawaBase = Math.max(0, nyawaBase - damage);
        if (nyawaBase == 0 && manualWaves) {
            selesai = true;
            waveActive = false;
        }
    }

    private void startWave() {
        quizUsed = false;
        waveActive = true;
        waktuJeda = 0;
        daftarPeluru.clear();
        if (campaignWave > 0) {
            var plan = WaveManager.plan(nomorWave);
            daftarMusuh = new Enemy[plan.count() + overdue.size()];
            for (int i = 0; i < plan.count(); i++) {
                boolean skeleton = WaveManager.skeleton(nomorWave, i);
                Enemy enemy = skeleton
                    ? new Enemy(peta, "skeleton", "run", 8 + plan.bonusHealth(), 0.85, skeletonDeath)
                    : new Enemy(peta, "slime", "walk", 6 + plan.bonusHealth(), 0.32, slimeDeath);
                enemy.respawn(WaveManager.route(nomorWave, i), -KECEPATAN_JALAN * plan.intervalSeconds() * i);
                daftarMusuh[i] = enemy;
            }
            for (int i = 0; i < overdue.size(); i++) {
                int slot = plan.count() + i;
                Enemy late = new Enemy(peta, "skeleton", "run", 8 + plan.bonusHealth() + WaveManager.OVERDUE_EXTRA_HP,
                    0.85, skeletonDeath, overdue.get(i));
                late.respawn(WaveManager.route(nomorWave, slot), -KECEPATAN_JALAN * plan.intervalSeconds() * slot);
                daftarMusuh[slot] = late;
            }
        } else {
            for (int indeks = 0; indeks < daftarMusuh.length; indeks++) {
                daftarMusuh[indeks].respawn(JALUR_WAVE[nomorWave - 1][indeks], -0.85 * indeks);
            }
        }
        for (Tower tower : daftarTower) {
            tower.sisaJeda = 0;
        }
    }

    boolean isRouteActive(int jalur) {
        if (!waveActive) {
            return false;
        }
        if (campaignWave > 0) {
            return nomorWave > 2 || WaveManager.route(nomorWave, 0) == jalur;
        }
        int[] jalurWave = JALUR_WAVE[nomorWave - 1];
        return jalurWave[0] == jalur || jalurWave[1] == jalur;
    }

    boolean placeTower(int kolom, int baris, String jenis) {
        Placement.Slot slot = penempatan.findSlot(kolom, baris);
        if (selesai || slot == null || slot.isOccupied()) {
            return false;
        }
        Tower tower;
        if ("Panah".equals(jenis)) {
            tower = new Tower("tower_round_build_a", "weapon_ammo_arrow", slot.posisiKolom, slot.posisiBaris, 2.05, 0.80, 1, 0.08);
        } else if ("Meriam".equals(jenis)) {
            tower = new Tower("tower_square_build_a", "weapon_ammo_cannonball", slot.posisiKolom, slot.posisiBaris, 2.07, 1.13, 2, 0.30);
        } else {
            return false;
        }
        return occupy(slot, tower);
    }

    List<Site> sites(Defense defense) {
        ArrayList<Site> available = new ArrayList<>();
        if (defense == Defense.CLEAN) {
            for (int row = 0; row < Road.BARIS_BASE; row++) {
                for (int col = 0; col < Road.JUMLAH_KOLOM; col++) {
                    Site site = new Site(col, row, col, row);
                    boolean behindBase = row == Road.BARIS_BASE - 1 && col == peta.baseColumn();
                    if (!behindBase && peta.isRoadTile(col, row) && !mines.contains(site)) {
                        available.add(site);
                    }
                }
            }
        } else if (defense != null) {
            for (int i = 0; i < penempatan.slotCount(); i++) {
                Placement.Slot slot = penempatan.slot(i);
                if (!slot.isOccupied()) {
                    available.add(new Site(slot.kolom, slot.baris, slot.posisiKolom, slot.posisiBaris));
                }
            }
        }
        return available;
    }

    boolean placeDefense(Site site, Defense defense) {
        return placeDefense(site, defense, 1);
    }

    boolean placeDefense(Site site, Defense defense, int level) {
        if (selesai || breach != null || !sites(defense).contains(site)) {
            return false;
        }
        if (defense == Defense.CLEAN) {
            return mines.add(site);
        }
        Placement.Slot slot = penempatan.findSlot(site.col(), site.row());
        int baseDamage = campaignWave > 0 ? 3 : 2;
        double personalShotInterval = campaignWave > 0 ? 0.88 : 0.56;
        Tower tower = defense == Defense.ASSIGNMENT
            ? new Tower(defense.sprite, "weapon_ammo_cannonball", site.x(), site.y(), 2.12, 0.95, baseDamage + level - 1, 0.28, true)
            : new Tower(defense.sprite, "weapon_ammo_arrow", site.x(), site.y(), 2.05, personalShotInterval, baseDamage + level - 1, 0.08);
        tower.lockTarget = defense == Defense.PRIBADI;
        return occupy(slot, tower);
    }

    private boolean occupy(Placement.Slot slot, Tower tower) {
        daftarTower.add(tower);
        slot.occupy();
        return true;
    }

    List<Site> mines() { return mines; }

    private void triggerMines() {
        for (int i = mines.size() - 1; i >= 0; i--) {
            Site mine = mines.get(i);
            boolean triggered = false;
            for (Enemy enemy : daftarMusuh) {
                if (enemy.isAlive() && distance(mine, enemy) <= 0.38) {
                    triggered = true;
                    break;
                }
            }
            if (triggered) {
                mines.remove(i);
                for (Enemy enemy : daftarMusuh) {
                    if (enemy.isAlive() && distance(mine, enemy) <= 1.05) {
                        enemy.hit(6);
                    }
                }
            }
        }
    }

    private double distance(Site mine, Enemy enemy) {
        Road.Point point = enemy.position();
        return Math.hypot(mine.x() - point.kolom, mine.y() - point.baris);
    }

    int wave() { return nomorWave; }
    int defeated() { return (int) Arrays.stream(daftarMusuh).filter(enemy -> enemy.health() == 0).count(); }
    Road road() { return peta; }
    Placement placement() { return penempatan; }
    int baseHealth() { return nyawaBase; }
    boolean isFinished() { return selesai; }
    Enemy enemy(int indeks) { return daftarMusuh[indeks]; }
    Enemy[] enemies() { return daftarMusuh; }
    ArrayList<Tower> towers() { return daftarTower; }
    ArrayList<Projectile> projectiles() { return daftarPeluru; }

    static final class Enemy {
        final String kode;
        final String gerakan;
        final int nyawaMaks;
        final double tinggiSasaran;
        /** Name of the overdue task this enemy stands for, or null for a regular enemy. */
        final String tugas;
        private final double durasiMati;
        private final Road peta;
        private int nyawa;
        private int jalur;
        private boolean selesai;
        private double jarak;
        private double waktuAnimasi;

        Enemy(Road peta, String kode, String gerakan, int nyawaMaks, double tinggiSasaran, double durasiMati) {
            this(peta, kode, gerakan, nyawaMaks, tinggiSasaran, durasiMati, null);
        }

        Enemy(Road peta, String kode, String gerakan, int nyawaMaks, double tinggiSasaran, double durasiMati, String tugas) {
            this.tugas = tugas;
            this.peta = peta;
            this.kode = kode;
            this.gerakan = gerakan;
            this.nyawaMaks = nyawaMaks;
            this.tinggiSasaran = tinggiSasaran;
            this.durasiMati = durasiMati;
        }

        private boolean update(double milidetik) {
            if (selesai) {
                return false;
            }
            if (nyawa > 0) {
                double panjangJalur = peta.length(jalur);
                jarak = Math.min(panjangJalur, jarak + KECEPATAN_JALAN * milidetik / 1000);
                if (jarak >= 0) {
                    waktuAnimasi += milidetik;
                }
                selesai = jarak >= panjangJalur;
                return selesai;
            }
            waktuAnimasi += milidetik;
            selesai = waktuAnimasi >= durasiMati + JEDA_SETELAH_MATI;
            return false;
        }

        void hit(int dayaSerang) {
            if (isAlive()) {
                nyawa = Math.max(0, nyawa - dayaSerang);
                if (nyawa == 0) {
                    waktuAnimasi = 0;
                }
            }
        }

        private void respawn(int jalur, double jarakAwal) {
            this.jalur = jalur;
            nyawa = nyawaMaks;
            jarak = jarakAwal;
            waktuAnimasi = 0;
            selesai = false;
        }

        boolean isVisible() { return !selesai && jarak >= 0; }
        boolean isAlive() { return nyawa > 0 && isVisible(); }
        int health() { return nyawa; }
        double animationTime() { return waktuAnimasi; }
        String action() { return nyawa == 0 ? "death" : gerakan; }
        Road.Point position() { return peta.position(jalur, Math.max(0, jarak)); }
        double distanceToBase() { return peta.length(jalur) - jarak; }

        double opacity() {
            if (isAlive()) {
                return Math.min(1, jarak / 0.25);
            }
            return Math.max(0, Math.min(1, (durasiMati + JEDA_SETELAH_MATI - waktuAnimasi) / 200));
        }
    }

    static final class Tower {
        final String gambar;
        final String jenisPeluru;
        final double kolom;
        final double baris;
        final double tinggiLengkung;
        private final double jangkauan;
        private final double jedaTembak;
        private final int dayaSerang;
        private final boolean area;
        private double sisaJeda;
        private boolean lockTarget;
        private Enemy currentTarget;

        Tower(String gambar, String jenisPeluru, double kolom, double baris, double jangkauan,
              double jedaDetik, int dayaSerang, double tinggiLengkung) {
            this(gambar, jenisPeluru, kolom, baris, jangkauan, jedaDetik, dayaSerang, tinggiLengkung, false);
        }

        Tower(String gambar, String jenisPeluru, double kolom, double baris, double jangkauan,
              double jedaDetik, int dayaSerang, double tinggiLengkung, boolean area) {
            this.gambar = gambar;
            this.area = area;
            this.jenisPeluru = jenisPeluru;
            this.kolom = kolom;
            this.baris = baris;
            this.jangkauan = jangkauan;
            jedaTembak = jedaDetik * 1000;
            this.dayaSerang = dayaSerang;
            this.tinggiLengkung = tinggiLengkung;
        }

        private void fire(double milidetik, Enemy[] daftarMusuh, List<Projectile> shots) {
            sisaJeda -= milidetik;
            if (sisaJeda > 0) {
                return;
            }
            if (lockTarget && currentTarget != null && currentTarget.isAlive() && distanceTo(currentTarget) <= jangkauan) {
                shoot(currentTarget, shots);
                return;
            }
            Enemy sasaran = null;
            for (Enemy musuh : daftarMusuh) {
                if (!musuh.isAlive() || distanceTo(musuh) > jangkauan) {
                    continue;
                }
                if (area) {
                    shoot(musuh, shots);
                } else if (sasaran == null || musuh.distanceToBase() < sasaran.distanceToBase()) {
                    sasaran = musuh;
                }
            }
            currentTarget = sasaran;
            if (sasaran != null) {
                shoot(sasaran, shots);
            }
        }

        private void shoot(Enemy target, List<Projectile> shots) {
            sisaJeda = jedaTembak;
            shots.add(new Projectile(this, target, Math.max(230, distanceTo(target) * 210)));
        }

        private double distanceTo(Enemy musuh) {
            Road.Point titik = musuh.position();
            return Math.hypot(kolom - titik.kolom, baris - titik.baris);
        }
    }

    static final class Projectile {
        final Tower tower;
        final Enemy sasaran;
        private final double durasiTerbang;
        private double waktuTerbang;
        private Road.Point tujuan;

        Projectile(Tower tower, Enemy sasaran, double durasiTerbang) {
            this.tower = tower;
            this.sasaran = sasaran;
            this.durasiTerbang = durasiTerbang;
            tujuan = sasaran.position();
        }

        private boolean update(double milidetik) {
            waktuTerbang += milidetik;
            boolean bisaKena = sasaran.isAlive();
            if (bisaKena) {
                tujuan = sasaran.position();
            }
            if (waktuTerbang < durasiTerbang) {
                return false;
            }
            if (bisaKena) {
                sasaran.hit(tower.dayaSerang);
            }
            return true;
        }

        double progress() { return Math.min(1, waktuTerbang / durasiTerbang); }
        Road.Point destination() { return tujuan; }
    }
}

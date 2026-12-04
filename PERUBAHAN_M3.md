# Perubahan Member 3 (Faisal): Player, Power-Up, Score

Semua file sudah dikompilasi dengan Java 21 dan diuji otomatis (31 pengecekan lulus): batas nilai Player, damage + kebal, peluang drop Power-Up 30%, Remote Detonator pasti muncul, skor lewat EventBus, bonus WIN tidak terhitung dua kali, restart, dan LOSE saat nyawa 0.
Yang belum dicek: `make run` (Lanterna tidak bisa diunduh di lingkungan pengujian). Tolong jalankan `make run` dan `make run` dengan `--gui` sekali.

## File baru (milik M3)

| File | Isi |
|---|---|
| `player/Player.java` | `Player extends Entity implements Damageable`. Nyawa, kapasitas bomb, jangkauan, speed, kebal 1,5 dtk, remote. Semua batas (5/3/5/x2) dijaga di sini. |
| `powerup/PowerUp.java` | Interface: `symbol()` + `applyTo(Player)`. |
| `powerup/BombUp.java`, `FireUp.java`, `SpeedUp.java`, `RemoteDetonator.java`, `Heart.java` | 5 Power-Up (`+ f s r h`). |
| `powerup/RandomPowerUpSpawner.java` | Implementasi kontrak `PowerUpSpawner`. 1 blok D pasti Remote Detonator, blok D lain 30%. |
| `score/Score.java` | Observer: mendengarkan `EnemyDefeated`, `BossDefeated`, `Win` di EventBus. |

## Perubahan di file M1 (semua ditandai `// [M3]`)

### `core/GameEngine.java`
1. Field `playerPos`, `lives`, `bombCapacity`, `blastRange`, `remoteUnlocked`, `int score` diganti dengan objek `Player`, `RandomPowerUpSpawner`, dan `Score`.
2. Konstruktor: `score = new Score(eventBus)` (dibuat sekali, supaya listener tidak dobel).
3. `initializeEntitiesFromValidatedMap()`: buat spawner baru, kirim ke `GreenGardenMap` (sebelumnya `null`), buat `Player` baru, `score.reset()`. TODO spawner/Player/Score dihapus; sisa TODO: NormalEnemy, Draco, BombManager.
4. `update()`: `player.tick(dt)`, lalu player yang berdiri di api kena damage; nyawa 0 = LOSE.
5. `movePlayer()`: lewat Player (menghadap, jeda jalan sesuai speed, ambil Power-Up, cek api).
6. `placeBomb()`: pakai `player.canPlaceBomb()`, `player.getBlastRange()`, `player.onBombPlaced()`. Logika bom M4 lainnya tidak diubah.
7. `cycleBombType()`: REMOTE dilewati selama belum terbuka.
8. `addScore()` dihapus.
9. `createSnapshot()`: gambar Power-Up, ambil nyawa/skor/remote dari Player dan Score.
10. `detonateBomb()`: slot bomb kembali; ledakan dapat `activationId`; **`score += 100/500` diganti `eventBus.publish(new EnemyDefeated(100))` / `BossDefeated(500)`**. Saat NormalEnemy/Draco asli (M5) dipasang, baris publish ini dihapus karena Enemy mengirim event sendiri.
11. `checkWinCondition()`: tidak menambah bonus sendiri lagi; Score menambah saat menerima `Win`.
12. `ActiveExplosion`: tambah `activationId` dan `bombType`.

### `Main.java`
Dua listener sementara (`engine.addScore`) dihapus, karena Score sudah mendaftarkan listener sendiri.

## Keputusan yang perlu disepakati
- **Jeda jalan:** speed 1.0 = 0,2 detik per petak (spesifikasi tidak memberi angka). Speed Up memperpendek jeda. Sebelumnya player jalan tiap tombol ditekan.
- **Respawn (F01.2.4) belum dibuat:** setelah kena damage player tetap di tempat dan kebal 1,5 detik. Perlu dicek ke spesifikasi ke mana player dipindah.
- **Damage kontak musuh dan serangan Boss** belum tersambung, karena NormalEnemy/Draco asli belum dipakai GameEngine. `Player.takeDamage(...)` sudah siap dipanggil.
- **Power-Up di lantai yang terkena ledakan** tetap ada (spesifikasi perlu dicek).

# Bagian Buklet — F05 Enemy (Normal Enemy, Boss Draco, Event)

> Draf teks untuk buklet A5. Nama kelas mengikuti class diagram dan package `contract` di repo kelompok.

## 1. Fitur yang dibangun

| Fitur | Ringkasan | Kelas utama |
|---|---|---|
| Normal Enemy (5 per map) | 1 nyawa, skor 100. **Patrol Enemy** berjalan bolak-balik di jalurnya. **Chase Enemy** punya `EnemyState` PATROL dan CHASE: mengejar saat player berjarak ≤ 3 tile (jarak jalan kaki), kembali ke jalur saat player menjauh. | `NormalEnemy`, `EnemyState`, `PatrolMovement`, `ChaseMovement`, `Pathfinder` |
| Boss Draco | 8 health, 2 fase (fase 2 saat health ≤ 4), 4 serangan: `FireBreathAttack`, `BiteAttack`, `SwoopAttack`, `WingGustAttack`. Siklus COOLDOWN → WARNING (1 dtk, tile `!`) → ACTIVE → COOLDOWN (5 dtk). Rentan 4 dtk pertama cooldown setelah Fire Breath atau Swoop. | `Boss`, `Draco`, `AttackPattern` |
| Damage | `takeDamage(DamageSource)`: Pumped Bomb = 2 damage, bomb lain = 1. Setiap `activationId` hanya dihitung sekali, jadi satu Explosion (0,5 dtk) tidak melukai berulang. Id serangan boss diambil dari `DamageSource.nextActivationId()` sehingga tidak kembar dengan id ledakan. | `Enemy`, `Boss` (memakai `Damageable`, `DamageSource` dari `contract`) |
| Event | `EnemyDefeated(100)` dan `BossDefeated(500)` dipublikasikan tepat sekali lewat `EventBus` milik kelompok. | `Enemy.applyDamage` |
| Jembatan ke Map | `GameMapWorldView` membungkus `GameMap` (milik Map) menjadi `WorldView` yang dibutuhkan musuh. | `WorldView`, `GameMapWorldView`, `Tiles` |
| Integrasi ke Game Engine | `GameEngine` (milik Core) membuat 5 `NormalEnemy` (3 Patrol, 2 Chase) dan `Draco` dari spawn point map, memanggil `update(dt, worldView)` tiap siklus, dan mengirim `DamageSource` ke Player saat menyentuh musuh atau terkena serangan boss. Player yang terkena damage respawn dengan kebal sementara. | `GameEngine`, memakai `NormalEnemy`, `Draco`, `WorldView` |

## 2. Design Pattern

| Pattern | Di mana | Kenapa dipilih |
|---|---|---|
| **Strategy** | `MovementStrategy` (`PatrolMovement`, `ChaseMovement`) dan `AttackPattern` (empat kelas serangan Draco) | Perilaku musuh berbeda-beda tanpa `if/else` per jenis di `NormalEnemy` / `Boss`. Boss baru cukup menyediakan kumpulan `AttackPattern`. |
| **Observer** | `Enemy` sebagai publisher ke `EventBus`; Score dan Game Flow sebagai `GameEventListener` (di `Main`, `EnemyDefeated` dan `BossDefeated` di-subscribe ke `engine.addScore`) | Musuh tidak mengenal Score atau Game Flow. Skor musuh bertambah lewat event ini, bukan ditambah langsung oleh musuh. Menambah subscriber tidak mengubah kode musuh. |
| **Template Method** | `Enemy.applyDamage()` dengan hook `canTakeDamage`, `afterDamage`, `onDefeated`, `createDefeatEvent` | Alur damage → kalah → publish event ditulis sekali. Normal Enemy selalu menerima damage, Boss hanya saat rentan, dan perpindahan fase hanyalah hook. |
| **Adapter** | `GameMapWorldView` (`GameMap` → `WorldView`) | Musuh butuh batas map dan posisi player yang tidak ada di `GameMap`; adapter menambahkannya tanpa mengubah kelas Map. |

Catatan jujur: `Boss.State` memakai enum + `switch` (state machine sederhana, bukan GoF State). `NormalEnemy.patrol()/chaser()` adalah static factory method sederhana. Keduanya tidak diklaim sebagai pattern.

## 3. SOLID

| Prinsip | Bukti di kode |
|---|---|
| **S**ingle Responsibility | `Enemy` mengurus state dan damage; `MovementStrategy` gerak; `Pathfinder` pencarian jalur; tiap kelas `*Attack` satu pola serangan; `GameMapWorldView` hanya menerjemahkan map. |
| **O**pen/Closed | Boss baru = subclass `Boss` + `AttackPattern` baru tanpa mengubah `Boss`. Perilaku gerak baru = `MovementStrategy` baru tanpa mengubah `NormalEnemy`. |
| **L**iskov Substitution | `NormalEnemy` dan `Draco` dapat diperlakukan sebagai `Enemy` / `Damageable`; kontrak "event defeat tepat satu kali" berlaku untuk semuanya. |
| **I**nterface Segregation | `WorldView` hanya 3 method yang dibutuhkan musuh, bukan seluruh `GameMap`/`Game`. |
| **D**ependency Inversion | `Enemy` bergantung pada abstraksi `EventBus` dan `WorldView`, bukan `SimpleEventBus` / `GameEngine`. `Draco` menerima `Random` dan daftar pola lewat konstruktor, sehingga tes deterministik. `GameEngine` menyuntikkan `WorldView` ke musuh lewat `update(dt, worldView)`, jadi arah ketergantungan tetap dari Core ke F05, tidak sebaliknya. |

## 4. Concurrency pada bagian ini

- `update()` musuh hanya dipanggil dari thread **Enemy Loop**.
- `takeDamage()` dipanggil dari thread **Bomb & Map Loop**. `Entity.position` dan `Entity.active` tidak volatile, jadi `Enemy` menimpa getter/setter dengan salinan `volatile`. Damage memakai `AtomicInteger`, `AtomicBoolean` (`compareAndSet`), dan set `ConcurrentHashMap` untuk `activationId`. Dua Explosion yang mengenai musuh bersamaan tetap menghasilkan **tepat satu** event defeat.
- Tidak ada lock yang dipegang saat memanggil kode lain (`WorldView`, `EventBus`), sehingga tidak ada risiko deadlock dari bagian ini.
- Catatan integrasi: pada `GameEngine` saat ini, `update()` musuh dan `takeDamage()` dari ledakan sama-sama dipanggil dari satu game-loop di bawah `stateLock`. Rancangan thread-safe di atas tetap berlaku dan tetap aman bila loop musuh dan loop bom nanti dipisah ke thread berbeda.

## 5. Pengujian

**Unit test** (JUnit 5), 64 kasus, memakai layout Green Garden asli dan fake `WorldView`/`EventBus` sehingga F05 teruji tanpa menunggu bagian lain. Seluruh tes dijalankan dengan `.\gradlew test`.

| Kelas tes | Jumlah | Yang diuji |
|---|---|---|
| `NormalEnemyTest` | 22 | 1 nyawa, skor 100; event kalah tepat sekali; hanya damage BOMB yang berlaku; `DamageSource` null ditolak; patrol memantul di ujung jalur dan saat terhalang, tidak masuk block, tidak mengejar; jalur tidak valid ditolak; lag (dt besar) tidak membuat teleport; chase: batas 3 tile, mengejar sampai player, kembali ke jalur, memutari tembok tanpa bolak-balik CHASE↔PATROL, deteksi jarak jalan kaki, player menghilang saat respawn; BFS tak terjangkau; 8 thread × 50 putaran → event tepat 1. |
| `DracoTest` | 35 | 8 health, fase 1, tidak rentan di awal; damage diabaikan saat tidak rentan; siklus 5/1/aktif; arah dan target terkunci saat warning; `activationId` berubah tiap serangan dan tidak kembar dengan id bom; serangan tidak berulang bila ada alternatif; jendela rentan 4 dtk (Fire Breath/Swoop) dan tidak ada (Bite/Wing Gust); damage 1/1/2 per `BombType`; satu aktivasi Explosion hanya melukai sekali; fase 2 saat health = 4; Fire Breath/Swoop 0,5 dtk di fase 2; Bite jangkauan 1→2; Wing Gust 8→24 tile dan melewati block; garis serangan berhenti di Block. |
| `DefeatEventTest` | 3 | Lima Normal Enemy Green Garden → 5 event bernilai total 500; Normal Enemy hanya memicu `EnemyDefeated` (100); Draco memicu `BossDefeated` (500). |
| `GameMapWorldViewTest` | 4 | Luar map tidak bisa dilalui dan menghalangi serangan; Block menghentikan serangan sampai dihancurkan; tile kosong tidak menghalangi; posisi player dari supplier (boleh kosong). |

**Uji manual terintegrasi** (dijalankan lewat game, `.\gradlew run --args="--gui"`):

| Skenario | Hasil yang diharapkan |
|---|---|
| Menunggu boss menyerang | Tanda `!` muncul 1 dtk sebelum serangan, lalu area bahaya aktif |
| Player terkena serangan boss atau menabrak musuh | Nyawa berkurang 1, Player respawn di posisi aman dan kebal sementara (1,5 detik) |
| Bom mengenai boss saat tidak rentan | Health boss tidak berubah |
| Bom mengenai boss setelah Fire Breath atau Swoop | Health berkurang 1 (Pumped: 2) dan panel boss menampilkan "Rentan" (GUI) atau "RENTAN!" (CLI) |
| Semua musuh dan boss kalah, Player ke Exit | Status WIN, skor bertambah 100 per musuh dan 500 untuk boss |

## 6. Asumsi (spesifikasi tidak eksplisit)

1. Jarak deteksi 3 tile = **jarak jalan kaki** (BFS), bukan garis lurus.
2. Cooldown pertama boss juga 5 detik.
3. Fire Breath, Swoop, dan Bite hanya dipilih bila player sebaris/sekolom dan garisnya tidak terhalang Block (Bite juga harus dalam jangkauan). Wing Gust selalu dapat dipakai.
4. Area bahaya Swoop adalah seluruh jalur luncurannya; target dikunci di awal WARNING.
5. Tile Block tidak ikut terkena Wing Gust; tile di balik Block tetap terkena (serangan area).
6. Durasi Bite tidak berubah di fase 2 (hanya jangkauan), sesuai tabel.
7. Musuh hanya menerima damage bertipe `BOMB`.
8. Koordinat map 0-based: 0 ≤ x < lebar, 0 ≤ y < tinggi (Map 14×10), dengan y bertambah ke bawah, sesuai `Direction.UP(0, -1)`.
9. Pada integrasi ke `GameEngine` (dikerjakan anggota Core): dari 5 spawn musuh, nomor genap berperilaku Patrol (3) dan nomor ganjil Chase (2); jalur patrol berupa garis lurus maksimal 2 tile dari spawn point; Player respawn dengan kebal 1,5 detik setelah kehilangan nyawa.

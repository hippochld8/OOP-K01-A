# B05 - Design Patterns & SOLID Principles (Nangor Blast · K01-A)

Dokumen ringkasan penerapan **6 Design Pattern** pada Nangor Blast (melebihi target minimal 2 wajib dan maksimal 5 bonus B05) beserta tujuan, alasan pemilihan, dan lokasi kodenya.

---

## 1. Command Pattern
- **Lokasi**: `nangorblast.contract.Command`, `nangorblast.core.GameEngine.enqueueCommand(...)`, `nangorblast.Main`, `nangorblast.view.SwingView`
- **Tujuan**: Membungkus setiap aksi pemain (gerak 4 arah, pasang bom, pilih bom, detonate remote, pause, restart) menjadi objek perintah yang dikirim ke antrean thread-safe (`ConcurrentLinkedQueue<Command>`).
- **Alasan**: Baik tampilan CLI (Lanterna) maupun GUI (Swing) menghasilkan `Command` yang identik tanpa menyentuh state game secara langsung dari thread input/EDT, mencegah *race condition* dan memenuhi **DIP**.

## 2. Observer Pattern
- **Lokasi**: `nangorblast.contract.EventBus`, `nangorblast.contract.GameEvent`, `nangorblast.contract.GameEventListener`, `nangorblast.core.SimpleEventBus`, `nangorblast.score.Score`, `nangorblast.score.ComboTracker`, `nangorblast.audio.RetroSoundEngine`
- **Tujuan**: Mempublikasikan event permainan (`EnemyDefeated`, `BossDefeated`, `Win`) secara *decoupled* ke beberapa subscriber sekaligus (penghitung skor, pelacak combo streak, dan efek suara retro).
- **Alasan**: Entitas `NormalEnemy`, `Draco`, dan `GameEngine` tidak perlu memiliki referensi langsung ke `Score`, `ComboTracker`, maupun `RetroSoundEngine` (**OCP** & **SRP**).

## 3. Strategy Pattern
- **Lokasi**:
  - Pergerakan Musuh: `nangorblast.enemy.MovementStrategy` (`PatrolMovement`, `ChaseMovement`)
  - Serangan Boss Draco: `nangorblast.boss.AttackPattern` (`FireBreathAttack`, `BiteAttack`, `SwoopAttack`, `WingGustAttack`)
- **Tujuan**: Memisahkan algoritma pergerakan musuh dan pola serangan Boss ke kelas strategi terpisah yang dapat dipertukarkan saat runtime.
- **Alasan**: Memungkinkan penambahan pola serangan Boss atau perilaku musuh baru tanpa memodifikasi kelas `Boss` atau `NormalEnemy` (**OCP**).

## 4. Factory Method / Simple Factory Pattern
- **Lokasi**: `nangorblast.map.block.BlockFactory.createFromSymbol(...)`, `nangorblast.enemy.NormalEnemy.patrol(...)`, `nangorblast.enemy.NormalEnemy.chaser(...)`
- **Tujuan**: Memusatkan logika pembuatan subclass konkret (`IndestructibleBlock`, `DestructibleBlock`, `ReinforcedBlock`, serta variasi `NormalEnemy`) dari simbol karakter peta (`#`, `D`, `R`).
- **Alasan**: `GreenGardenMap` cukup berinteraksi dengan abstraksi `Block` tanpa `new` tersebar di banyak tempat.

## 5. State Pattern
- **Lokasi**: `nangorblast.contract.GameState` (`MENU`, `PLAYING`, `PAUSED`, `WIN`, `LOSE`), `nangorblast.enemy.EnemyState` (`PATROL`, `CHASE`), dan siklus status Boss (`COOLING` / `WARNING` / `ATTACKING` + Fase 1/2 & `vulnerable`).
- **Tujuan**: Mengatur transisi perilaku game, AI musuh, dan siklus serangan Boss secara eksplisit berdasarkan status aktifnya.
- **Alasan**: Menghindari kondisi bercabang yang ambigu dan memastikan pause benar-benar menghentikan timer, musuh, dan fuse bom.

## 6. Adapter & MVC Pattern
- **Lokasi**:
  - **Adapter**: `nangorblast.world.GameMapWorldView` mengadaptasi kontrak `GameMap` menjadi `WorldView` yang dibutuhkan modul Enemy/Boss.
  - **MVC**: `GameEngine` (Model/Controller) berkomunikasi dengan `GameView` (`CliView` & `SwingView`) hanya lewat `GameSnapshot` immutable.
- **Tujuan**: Memungkinkan pergantian tampilan CLI ↔ GUI (`--gui`) dan isolasi pengujian unit modul Enemy/Boss tanpa ketergantungan langsung pada `GameEngine`.

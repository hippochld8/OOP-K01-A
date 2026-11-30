public interface PowerUpSpawner {
    void onBlockDestroyed(Position where);
}
/* Ini bisa diliat di docs tapi yauda gw tarok sini juga:
[Member 1] Saat inisialisasi: kumpulkan posisi semua block D, buat new RandomPowerUpSpawner(daftarPosisi), lalu berikan ke bomb manager milik Member 4.
[Member 1] Pemilik daftar powerUps. Sediakan cara untuk menambah Power-Up (misalnya addPowerUp(PowerUp p)) yang aman dari race condition. (Perlu konfirmasi Member 1.)
[Member 4] Bomb manager menyimpan spawner dan meneruskannya ke setiap Explosion baru. Setiap Destructible block hancur: panggil spawner.onBlockDestroyed(posisiBlock).
[Member 3] Membuat RandomPowerUpSpawner. Saat dibuat: pilih 1 block D acak sebagai tempat Remote Detonator. Setiap block hancur: tempat rahasia → Remote Detonator; selain itu 30% → 1 Power-Up acak dari 5 jenis.
*/

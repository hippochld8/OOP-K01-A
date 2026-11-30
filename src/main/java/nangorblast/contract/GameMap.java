package nangorblast.contract;

/*
 Semua karakter (Player, musuh, Boss, dan bom) pakai interface ini untuk cek apakah suatu petak bisa dilewati dan ada blok apa di sana.
 */
public interface GameMap {

/* Mengecek apakah petak boleh dilewati.*/
boolean isWalkable(Position position);

/*Mengambil blok penghalang yang ada di petak tertentu.
Mengembalikan null jika petak kosong (tidak ada blok)*/
Block getBlockAt(Position position);
}

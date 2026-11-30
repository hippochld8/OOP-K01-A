package nangorblast.contract;

/*
Daftar jenis bom:
NORMAL : bom biasa (3 detik)
PUMPED : bom kuat (4,5 detik , jangkauan lebih jauh, bisa hancurin batu keras)
REMOTE : bom dikendalikan dari jauh (meledak lewat perintah DETONATE)
 */
public enum BombType {
    NORMAL,
    PUMPED,
    REMOTE
}

package nangorblast.contract;

/*
activationId adalah nomor unik untuk satu kali ledakan/serangan,
supaya target yang masih berdiri di area api tidak kena kurangi nyawa berkali-kali dari ledakan yang sama.
 */
public class DamageSource {
    private static long counter = 0;
    private final DamageType type;
    private final BombType bombType;
    private final long activationId;

/*
Bikin nomor activationId baru yang +1 setiap dipanggil, supaya ID ledakan bom dan ID serangan boss nya tidak kembar.
*/
public static synchronized long nextActivationId() {
    counter = counter+ 1;
    return counter;
}

/*Membuat data sumber damage baru.
bombType boleh null jika type nya bukan BOMB (misalnya BOSS_ATTACK, CONTACT,HAZARD).*/
public DamageSource(DamageType type, BombType bombType, long activationId) {
    this.type = type;
    this.bombType = bombType;
    this.activationId = activationId;
}

public DamageType getType() {
    return type;
}

public BombType getBombType() {
    return bombType;
}

public long getActivationId() {
    return activationId;
}

/*Mengubah isi DamageSource jadi teks yg mudah dibaca saat dicatat di log.*/
public String toString() {
    return "DamageSource[type=" + type + ", bombType=" + bombType + ", activationId=" + activationId + "]";
}
}

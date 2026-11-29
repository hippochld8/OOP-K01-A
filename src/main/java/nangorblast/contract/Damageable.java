package nangorblast.contract;

/*Untuk semua objek yang bisa menerima damage. ledakan bom panggil takeDamage(source).*/
public interface Damageable {

/*Nerima damage dari sumber serangan*/
    void takeDamage(DamageSource source);
}

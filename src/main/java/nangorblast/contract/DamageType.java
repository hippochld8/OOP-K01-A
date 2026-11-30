package nangorblast.contract;

/**
Daftar jenis sumber damage yang bisa ngedamage karakter:
 BOMB        : terkena ledakan bom
 BOSS_ATTACK : terkena serangan Boss
 CONTACT     : bersentuhan dengan musuh
 HAZARD      : terkena jebakan
 */
public enum DamageType {
    BOMB,
    BOSS_ATTACK,
    CONTACT,
    HAZARD
}

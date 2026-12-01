package nangorblast.contract;

/*diimplementasikan IndestructibleBlock, DestructibleBlock, dan ReinforcedBlock*/
public abstract class Block extends Entity {
protected Block(Position position) {
        super(position);
    }
/*cek apakah blok bisa hancur kalau kena jenis bom tertentu.*/
    public abstract boolean isDestroyedBy(BombType type);

/* Menghancurkan blok dari map*/
    public abstract void destroy();
}

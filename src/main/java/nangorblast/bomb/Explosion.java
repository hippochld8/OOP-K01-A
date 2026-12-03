package nangorblast.bomb;

import nangorblast.contract.BombType;
import nangorblast.contract.DamageSource;
import nangorblast.contract.DamageType;
import nangorblast.contract.Damageable;
import nangorblast.contract.Entity;
import nangorblast.contract.Position;
import java.util.ArrayList;
import java.util.List;

public class Explosion extends Entity{
    private int blastRange;
    private double duration;
    private Entity owner;
    private BombType bombType;
    private DamageSource damageSource;
    private List<Position> affectedTiles;

    public Explosion(Position position, int blastRange, Entity owner, BombType bombType, List<Position> affectedTiles){
        super(position);
        this.blastRange = blastRange;
        this.duration = 0.5;
        this.owner= owner;
        this.bombType = bombType;
        this.damageSource = new DamageSource(DamageType.BOMB, bombType, DamageSource.nextActivationId());

        if(affectedTiles != null){this.affectedTiles = new ArrayList<Position>(affectedTiles);}
        else{ this.affectedTiles = new ArrayList<Position>();}
    }
//mengurangi sisa waktu ledakan, jika habis, ledakannya dinonaktifkan
    public  void update(double deltaTime){
        if(!active || deltaTime <= 0){return;}
        duration = duration - deltaTime;
        if(duration <= 0){
            duration = 0;
            deactivate();
        }
    }
//cek apakah suatu posisi terkena area ledakan
    public boolean containsPosition(Position pos){
        if (pos == null){
            return false;
        }
        return affectedTiles.contains(pos);
    }
//memberi damage ke entitas yang ada di area ledakan, hanya yang damageable
    public void applyDamageToEntities(List<Entity> entities){
        if(!active || entities == null){return;}
        
        for(Entity entity : entities){
            if(entity != null && entity.isActive() && entity instanceof Damageable){
                if(containsPosition(entity.getPosition())){
                    Damageable target = (Damageable) entity;
                    target.takeDamage(damageSource);
                }
            }
        }
    }
//getter
    public int getBlastRange() {
        return blastRange;
    }

    public double getDuration() {
        return duration;
    }

    public Entity getOwner() {
        return owner;
    }

    public BombType getBombType() {
        return bombType;
    }

    public DamageSource getDamageSource() {
        return damageSource;
    }

    public List<Position> getAffectedTiles(){
        return new ArrayList<Position>(affectedTiles);
    }

    public char getSymbol(){
        return '*';
    }
}

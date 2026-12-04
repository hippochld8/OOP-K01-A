package nangorblast.bomb;

import nangorblast.contract.BombType;
import nangorblast.contract.Direction;
import nangorblast.contract.Entity;
import nangorblast.contract.Position;

public abstract class Bomb extends Entity{
    public static final double SLIDE_STEP_SECONDS = 0.085;

    protected  BombType type;
    protected  Entity owner;
    protected double fuseTime;
    protected int blastRange;
    protected  boolean exploded;
    private Direction slideDirection;
    private double slideAccumulator;

    protected Bomb(Position position, BombType type, Entity owner, double fuseTime, int blastRange){
        super(position);
        this.type = type;
        this.owner = owner;
        this.fuseTime = fuseTime;
        this.blastRange = Math.max(1, blastRange);
        this.exploded = false;
    }

    public BombType getType() {
        return type;
    }

    public Entity getOwner() {
        return owner;
    }

    public double getFuseTime() {
        return fuseTime;
    }

    public int getBlastRange() {
        return blastRange;
    }

    public boolean isExploded() {
        return exploded;
    }
    //menandai bom yang sudah meledak
    public void markExploded(){
        this.exploded = true;
        stopSliding();
        deactivate();
    }

    // B02 - Bomb Kick: mulai menendang bom ke arah tertentu
    public void kick(Direction direction) {
        if (!active || exploded || direction == null) {
            return;
        }
        this.slideDirection = direction;
        this.slideAccumulator = 0.0;
    }

    public void stopSliding() {
        this.slideDirection = null;
        this.slideAccumulator = 0.0;
    }

    public boolean isSliding() {
        return active && !exploded && slideDirection != null;
    }

    public Direction getSlideDirection() {
        return slideDirection;
    }

    public boolean advanceSlideTimer(double deltaTime) {
        if (!isSliding() || deltaTime <= 0) {
            return false;
        }
        slideAccumulator += deltaTime;
        if (slideAccumulator >= SLIDE_STEP_SECONDS) {
            slideAccumulator -= SLIDE_STEP_SECONDS;
            return true;
        }
        return false;
    }
// mengurangi sisa waktu bom
    public void updateFuse(double deltaTime){
        if(!active || exploded || deltaTime <= 0){
            return;
        }
        fuseTime = fuseTime- deltaTime;
        if(fuseTime < 0){
            fuseTime = 0;
        }
    }
//bom siap meledak jika aktif, belum meledak, dan waktu fuse nya habis
    public boolean isReadyToExplode() {
        return active && !exploded && fuseTime <= 0;
    }

    public abstract boolean isRemote();

    public abstract char getSymbol();
}

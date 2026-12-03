package nangorblast.bomb;

import nangorblast.contract.BombType;
import nangorblast.contract.Entity;
import nangorblast.contract.Position;

public class NormalBomb extends Bomb{

    public NormalBomb(Position position, Entity owner, int playerBlastRange){
        // memastikan jangkauan ledakan minimal 1 tile
        super(position, BombType.NORMAL, owner, 3.0, Math.max(1, playerBlastRange));
    }

    public boolean isRemote(){return false;}
    public char getSymbol(){return 'o';}
    
}

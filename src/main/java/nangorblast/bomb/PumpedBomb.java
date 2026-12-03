package nangorblast.bomb;

import nangorblast.contract.BombType;
import nangorblast.contract.Entity;
import nangorblast.contract.Position;

public class PumpedBomb extends Bomb{
    public PumpedBomb(Position position, Entity owner, int playerBlastRange){
        super(position, BombType.PUMPED, owner, 4.5, calculateRange(playerBlastRange));
    }
    
    public static int calculateRange(int playerBlastRange){
        int baseRange = Math.max(1, playerBlastRange);
        int range = baseRange + 2;
        if(range > 7){
            return 7;
        }
        return range;
    }
    public boolean isRemote(){return false;}
    public char getSymbol(){return 'O';}

}

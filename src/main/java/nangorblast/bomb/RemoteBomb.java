package nangorblast.bomb;

import nangorblast.contract.BombType;
import nangorblast.contract.Entity;
import nangorblast.contract.Position;

public class RemoteBomb extends  Bomb{
   public RemoteBomb(Position position, Entity owner, int playerBlastRange){
    super(position, BombType.REMOTE, owner, -1.0, Math.max(1, playerBlastRange));
   } 

   public boolean isRemote(){return true;}
   public char getSymbol() {return '@';}

   public void updateFuse(double deltaTime){
   }

   public boolean isReadyToExplode(){
    return false;
   }
}

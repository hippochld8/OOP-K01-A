package nangorblast.bomb;

import nangorblast.contract.Block;
import nangorblast.contract.BombType;
import nangorblast.contract.Direction;
import nangorblast.contract.Entity;
import nangorblast.contract.GameMap;
import nangorblast.contract.Position;
import nangorblast.contract.PowerUpSpawner;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

//mengatur daftr bom ynag aktif, ledakan yang aktif, pemilihan jenis bom, pemasangan, detonasi remotebomb dan penyebaran rantai ledakan
public class BombManager {
    private int mapWidth = 14;
    private int mapHeight = 10;
    private int maxChain = 20;

    private List<Bomb> activeBombs = new ArrayList<Bomb>();
    private List<Explosion> activeExplosions = new ArrayList<Explosion>();
    private BombType selectedBombType = BombType.NORMAL;
    
    public BombManager(){}

    public BombManager(int mapWidth, int mapHeight){
        this.mapWidth = mapWidth;
        this.mapHeight = mapHeight;
    }

    public BombType getSelectedBombType(){return selectedBombType;}
// Memilih jenis bom
    public boolean selectBombType(BombType type, boolean remoteUnlocked){
        if(type == null){return false;}
        if(type == BombType.REMOTE && !remoteUnlocked){return false; }
        selectedBombType = type;
        return true;
    }
//ganti jenis bom
    public BombType cycleBombType(boolean remoteUnlocked){
        if(selectedBombType == BombType.NORMAL){
            selectedBombType = BombType.PUMPED;
        }
        else if(selectedBombType == BombType.PUMPED){
            if (remoteUnlocked) { selectedBombType = BombType.REMOTE; }
            else {selectedBombType = BombType.NORMAL;}

        }
        else {selectedBombType = BombType.NORMAL;}
        return selectedBombType;
    }

    public boolean hasBombAt(Position pos){ return getBombAt(pos) != null;}

    // B02 - Bomb Kick: menendang bom aktif ke arah tertentu hingga menabrak penghalang/entitas
    public boolean kickBombAt(Position bombPos, Direction dir, GameMap map, List<Entity> entities) {
        if (bombPos == null || dir == null || map == null) {
            return false;
        }
        Bomb bomb = getBombAt(bombPos);
        if (bomb == null) {
            return false;
        }
        Position next = bombPos.move(dir);
        if (!canBombSlideTo(next, bomb, map, entities)) {
            return false;
        }
        bomb.kick(dir);
        bomb.setPosition(next);
        return true;
    }

    private boolean canBombSlideTo(Position next, Bomb movingBomb, GameMap map, List<Entity> entities) {
        if (next == null || next.x() < 0 || next.x() >= mapWidth || next.y() < 0 || next.y() >= mapHeight) {
            return false;
        }
        if (map != null && map.getBlockAt(next) != null) {
            return false;
        }
        Bomb other = getBombAt(next);
        if (other != null && other != movingBomb) {
            return false;
        }
        if (entities != null) {
            for (Entity e : entities) {
                if (e != null && e.isActive() && next.equals(e.getPosition())) {
                    return false;
                }
            }
        }
        return true;
    }

    private void updateSlidingBombs(double deltaTime, GameMap map, List<Entity> entities) {
        for (Bomb b : activeBombs) {
            if (!b.isSliding()) {
                continue;
            }
            if (b.advanceSlideTimer(deltaTime)) {
                Position next = b.getPosition().move(b.getSlideDirection());
                if (canBombSlideTo(next, b, map, entities)) {
                    b.setPosition(next);
                } else {
                    b.stopSliding();
                }
            }
        }
    }

    public Bomb getBombAt(Position pos){
        if(pos == null){ return null;}
        for (Bomb b : activeBombs){
            if (b.isActive() && !b.isExploded() && b.getPosition().equals(pos)){return b;}
        }
        return null;
    }
//memasang bom baru di posisi player
    public Bomb placeBomb (Position position, Entity owner, int bombCapacity, int playerBlastRange, boolean remoteUnlocked, GameMap map){
        if( position == null || map == null){return null; }
        if(position.x() < 0 || position.x() >= mapWidth || position.y() < 0 || position.y() >= mapHeight){return null;}
        if(activeBombs.size() >= bombCapacity){ return null; }
        if( !map.isWalkable(position) || hasBombAt(position)){return null;}
        if(selectedBombType == BombType.REMOTE && !remoteUnlocked){ return null;}

        Bomb newBomb;
        if(selectedBombType == BombType.PUMPED){newBomb = new PumpedBomb(position, owner, playerBlastRange);}
        else if(selectedBombType == BombType.REMOTE){newBomb = new RemoteBomb(position, owner, playerBlastRange);}
        else {newBomb = new NormalBomb(position, owner, playerBlastRange); }

        activeBombs.add(newBomb);
        return newBomb;
    }
//meledakkan semua remote bomb yang aktif
    public int detonateRemoteBombs(GameMap map, List<Entity> entities){
        return detonateRemoteBombs(map, null, entities);
    }

    public int detonateRemoteBombs(GameMap map, PowerUpSpawner spawner, List<Entity> entities){
        Queue<Bomb> queue = new LinkedList<Bomb>();
        for (Bomb b : activeBombs){
            if (b.isActive() && !b.isExploded() && b.isRemote()){ queue.add(b);}
        }
        return explodeQueue(queue, map, spawner, entities);

    }
//Dipanggil setiap frame untuk update fuse bom dan durasi ledakannya
    public void update(double deltaTime, GameMap map, List<Entity> entities){
        update(deltaTime, map, null, entities);
    }

    public void update(double deltaTime, GameMap map, PowerUpSpawner spawner, List<Entity> entities){
        updateSlidingBombs(deltaTime, map, entities);

        for(int i = activeExplosions.size() -1; i>= 0; i--){
            Explosion exp = activeExplosions.get(i);
            exp.update(deltaTime);
            if( exp.isActive()){
                exp.applyDamageToEntities(entities);
            }
            else {activeExplosions.remove(i);}
        }

        Queue<Bomb> readyQueue = new LinkedList<Bomb>();

        for( Bomb b : activeBombs){
            b.updateFuse(deltaTime);
            if( b.isReadyToExplode()){readyQueue.add(b); }
        }

        if( !readyQueue.isEmpty()){
            explodeQueue(readyQueue, map, spawner, entities);
        }
    }
//meledakkan bom dalam antrian
        private int explodeQueue(Queue<Bomb> queue, GameMap map, PowerUpSpawner spawner, List<Entity> entities){
            int count = 0;
            while (!queue.isEmpty() && count < maxChain){
                Bomb bomb = queue.poll();
                if(bomb == null || !bomb.isActive() || bomb.isExploded()) {
                    continue;
                }

                bomb.markExploded();
                activeBombs.remove(bomb);
                count = count+1;

                List<Position> tiles = calculateSpread(bomb,map, spawner, queue);
                Explosion explosion = new Explosion( bomb.getPosition(), bomb.getBlastRange(), bomb.getOwner(), bomb.getType(), tiles);
                explosion.applyDamageToEntities(entities);
                activeExplosions.add(explosion);
            }
            return count;
        }
// menghitung petak yang kena ledakan dan memicu rantai bom
        private List<Position> calculateSpread(Bomb bomb, GameMap map, PowerUpSpawner spawner, Queue<Bomb> chainQueue){
            List<Position> tiles = new ArrayList<Position>();
            Position center = bomb.getPosition();
            tiles.add(center);

            for(Direction dir : Direction.values()){
                Position current = center;

                for(int step = 1; step <= bomb.getBlastRange(); step++ ){
                    current = current.move(dir);
                    if( current.x() < 0 || current.x() >= mapWidth || current.y() < 0 || current.y() >= mapHeight){
                        break;
                    }

                    if(map != null){
                        Block block = map.getBlockAt(current);
                        if (block != null && block.isActive()) {
                            if( block.isDestroyedBy(bomb.getType())) {
                                block.destroy();
                            }
                            break;
                        }
                    }

                    tiles.add(current);
                    Bomb hitBomb = getBombAt(current);
                    if(hitBomb != null && !hitBomb.isExploded()) {
                        chainQueue.add(hitBomb);
                    }
                }
            }
            return tiles;
        }
//mengembalikan kondisi bom dan ledakan ke awal
        public void reset(){
            activeBombs.clear();
            activeExplosions.clear();
            selectedBombType = BombType.NORMAL;
        }

        public List<Bomb> getActiveBombs(){ return new ArrayList<Bomb>(activeBombs); }

        public List<Explosion> getActiveExplosions(){ return new ArrayList<Explosion>(activeExplosions);}

        public int getActiveBombCount(){ return activeBombs.size(); }

}

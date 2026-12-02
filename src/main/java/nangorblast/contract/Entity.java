package nangorblast.contract;

public abstract class Entity {
    protected Position position;
    protected boolean active = true;

    protected Entity(Position position) {
        this.position = position;
    }

    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }
}

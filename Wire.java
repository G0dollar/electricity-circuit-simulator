import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public class Wire extends Component {
    public enum WireType {
        STRAIGHT,
        CORNER,
        T_JUNCTION,
        CROSS,
        DOTTED
    }

    private final WireType type;
    private static Map<WireType, BufferedImage> spritesOff = new HashMap<>();
    private static Map<WireType, BufferedImage> spritesOn = new HashMap<>();

    public Wire(int col, int row, WireType type) {
        super(col, row);
        this.type = type;
        loadSprites();
    }

    private void loadSprites() {
        if (spritesOff.isEmpty()) {
            spritesOff.put(WireType.STRAIGHT, SpriteLoader.load("Sprites/Wires/Straight dust(OFF).png"));
            spritesOff.put(WireType.CORNER, SpriteLoader.load("Sprites/Wires/Diagonal dust(OFF).png"));
            spritesOff.put(WireType.T_JUNCTION, SpriteLoader.load("Sprites/Wires/T-Junction dust(OFF).png"));
            spritesOff.put(WireType.CROSS, SpriteLoader.load("Sprites/Wires/Cross dust(OFF).png"));
            spritesOff.put(WireType.DOTTED, SpriteLoader.load("Sprites/Wires/Dotted dust(OFF).png"));

            // Load ON sprites (falling back to OFF if ON doesn't exist)
            BufferedImage straightOn = SpriteLoader.load("Sprites/Wires/Straight dust.png");
            spritesOn.put(WireType.STRAIGHT, straightOn != null ? straightOn : spritesOff.get(WireType.STRAIGHT));

            BufferedImage cornerOn = SpriteLoader.load("Sprites/Wires/Diagonal dust.png");
            spritesOn.put(WireType.CORNER, cornerOn != null ? cornerOn : spritesOff.get(WireType.CORNER));

            BufferedImage tOn = SpriteLoader.load("Sprites/Wires/T-Junction dust.png");
            spritesOn.put(WireType.T_JUNCTION, tOn != null ? tOn : spritesOff.get(WireType.T_JUNCTION));

            BufferedImage crossOn = SpriteLoader.load("Sprites/Wires/Cross dust.png");
            spritesOn.put(WireType.CROSS, crossOn != null ? crossOn : spritesOff.get(WireType.CROSS));

            BufferedImage dottedOn = SpriteLoader.load("Sprites/Wires/Dotted .png");
            spritesOn.put(WireType.DOTTED, dottedOn != null ? dottedOn : spritesOff.get(WireType.DOTTED));
        }
    }

    public WireType getType() {
        return type;
    }

    /**
     * Maps global direction to wire connection points based on wire geometry and orientation.
     */
    @Override
    public boolean connectsTo(Direction globalDir) {
        Direction localDir = globalToLocal(globalDir);

        switch (type) {
            case STRAIGHT:
                // Straight connects locally West and East
                return localDir == Direction.WEST || localDir == Direction.EAST;
            case CORNER:
                // Corner (diagonal) connects locally North and West (creates a 90 degree curve)
                return localDir == Direction.NORTH || localDir == Direction.WEST;
            case T_JUNCTION:
                // T-Junction connects locally West, North, and South (stem pointing West)
                return localDir == Direction.WEST || localDir == Direction.NORTH || localDir == Direction.SOUTH;
            case CROSS:
            case DOTTED:
                // Cross and Dotted connect all four sides
                return true;
        }
        return false;
    }

    @Override
    public void draw(Graphics2D g2d, int tileSize) {
        int x = col * tileSize;
        int y = row * tileSize;

        BufferedImage img = isActive ? spritesOn.get(type) : spritesOff.get(type);
        if (img == null) {
            img = spritesOff.get(type);
        }

        // Draw the background sprite
        SpriteLoader.drawRotated(g2d, img, x, y, tileSize, direction.degrees);
    }
}

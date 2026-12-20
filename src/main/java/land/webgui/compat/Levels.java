package land.webgui.compat;

import net.minecraft.world.level.Level;

/**
 * Levels, on either side. Kept apart from {@link Mc}, which is the client's and would take the
 * client's classes onto a dedicated server with it.
 */
public final class Levels {

    private Levels() {
    }

    /** The dimension a level is, as {@code minecraft:overworld}. */
    public static String dimension(Level level) {
        return level.dimension().identifier().toString();
    }
}

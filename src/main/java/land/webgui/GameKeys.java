package land.webgui;

import com.mojang.blaze3d.platform.InputConstants;
import land.webgui.compat.Mc;
import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.Set;

/**
 * The game's key mappings that do nothing for now: the ones the server switched off, by name
 * ({@code key.inventory}), whichever key the player has them on, and the ones on a key the page
 * registered for itself; see {@link PageHotkeys}.
 *
 * <p>The server's list arrives on join and is forgotten on disconnect. Esc is not a key mapping,
 * so the pause menu always opens and a player can always leave.
 */
public final class GameKeys {
    private static final String INVENTORY = "key.inventory";

    private static volatile Set<String> disabled = Set.of();

    private GameKeys() {}

    /** Replaces what the server switched off, from a newline-joined list of key mapping names. */
    public static void set(String joined) {
        Set<String> next = new HashSet<>();
        if (joined != null) {
            for (String line : joined.split("\n")) {
                String name = line.trim();
                if (!name.isEmpty()) next.add(name);
            }
        }
        disabled = Set.copyOf(next);
    }

    /** Called on disconnect: this may not carry across servers. */
    public static void clear() {
        disabled = Set.of();
    }

    /** Whether the game should not see this key mapping pressed. */
    public static boolean blocked(String mapping, InputConstants.Key key) {
        return disabled.contains(mapping) || PageHotkeys.holds(key);
    }

    /**
     * The same for a key event the game compares with a mapping. Screens do that too: a page's
     * keys are the screen's while one is open, and the inventory key still closes a chest.
     */
    public static boolean blockedEvent(String mapping, InputConstants.Key key) {
        return blockedEvent(mapping, key, Mc.screen(Minecraft.getInstance()) != null);
    }

    static boolean blockedEvent(String mapping, InputConstants.Key key, boolean screenOpen) {
        if (!screenOpen) return blocked(mapping, key);
        return disabled.contains(mapping) && !INVENTORY.equals(mapping);
    }
}

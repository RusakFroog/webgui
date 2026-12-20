package land.webgui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * The vanilla HUD elements a page has asked to hide, because it draws its own.
 *
 * <p>The choice starts empty when the page loads, so a page that closes, navigates away or
 * reloads gives the elements back, and the player is never left without a hotbar because of a
 * page that is no longer there.
 */
public final class WebVanillaHud {

    public enum Element {
        /** The nine slots and the offhand slot. */
        HOTBAR,
        /** Hearts, armor, food and air. */
        HEALTH,
        EFFECTS,
        CROSSHAIR,
        BOSSBAR,
        SIDEBAR,
        TITLE,
        ACTIONBAR
    }

    private static volatile Set<Element> hidden = EnumSet.noneOf(Element.class);

    private WebVanillaHud() {
    }

    /** Whether the game should leave this element out. Called while drawing the HUD. */
    public static boolean hidden(Element element) {
        return hidden.contains(element);
    }

    /**
     * Replaces what the page hides with the elements named in {@code names}; an empty list
     * shows everything again. Unknown names are ignored.
     */
    static void set(JsonArray names) {
        Set<Element> next = EnumSet.noneOf(Element.class);
        if (names != null) {
            for (JsonElement name : names) {
                if (!name.isJsonPrimitive()) {
                    continue;
                }
                try {
                    next.add(Element.valueOf(name.getAsString().trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException unknown) {
                    WebGUIMod.LOGGER.debug("webgui: unknown vanilla HUD element {}", name);
                }
            }
        }
        hidden = next;
    }

    /** The page closed or loaded a new document. */
    static void clear() {
        hidden = EnumSet.noneOf(Element.class);
    }
}

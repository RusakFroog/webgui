package land.webgui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Whether the server's page stands in for the vanilla death screen.
 *
 * The answer arrives on join, long before anyone dies, because it is needed the instant
 * Minecraft tries to open its screen. What the page shows, and the respawn itself, are
 * between the page and the server.
 */
public final class WebGUIDeathScreen {

    private static boolean hidden;

    private WebGUIDeathScreen() {}

    public static void setHidden(boolean value) {
        hidden = value;
    }

    public static boolean hidden() {
        return hidden;
    }

    static boolean playerDead(Minecraft client) {
        return client.player != null && client.player.isDeadOrDying();
    }

    /**
     * What to open instead of {@code opening}: the page in place of the vanilla death screen,
     * anything else as it is.
     *
     * Closing a screen counts too: for a dead player the game answers {@code setScreen(null)}
     * with a death screen it makes itself.
     *
     * A page that is not there, did not load or crashed leaves the vanilla screen alone:
     * without it the player would have no way to respawn.
     */
    public static Screen replace(Minecraft client, Screen opening) {
        if (!hidden || !WebSession.pageAlive()) {
            return opening;
        }
        boolean death = opening instanceof DeathScreen
                || opening == null && client.level != null && playerDead(client) && client.player.shouldShowDeathScreen();
        return death ? new WebViewScreen() : opening;
    }

    /** Called on disconnect: this may not carry across servers. */
    public static void clear() {
        hidden = false;
    }
}

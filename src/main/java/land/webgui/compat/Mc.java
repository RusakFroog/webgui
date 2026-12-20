package land.webgui.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screens, chat and the camera of the client, safe to ask for before there is one. */
public final class Mc {

    private Mc() {
    }

    /** The screen the player is looking at, or null for none. */
    public static Screen screen(Minecraft client) {
        if (client == null) {
            return null;
        }
        return client.screen;
    }

    /** Whether a screen of any kind is open. */
    public static boolean hasScreen(Minecraft client) {
        return screen(client) != null;
    }

    /** Opens a screen, or closes the current one when given null. */
    public static void openScreen(Minecraft client, Screen screen) {
        if (client == null) {
            return;
        }
        client.setScreen(screen);
    }

    /** Says something to the player, in their chat. */
    public static void tell(Minecraft client, Component message) {
        if (client == null) {
            return;
        }
        client.execute(() -> {
            if (client.player == null) {
                return;
            }
            client.player.displayClientMessage(message, false);
        });
    }

    /** The same, for a plain string, with the mod's own prefix on it. */
    public static void tell(String message) {
        tell(Minecraft.getInstance(), Component.literal("[WebGUI] " + message));
    }

    /**
     * Where the camera is, in the world: the point everything drawn in the world is drawn
     * relative to.
     */
    public static net.minecraft.world.phys.Vec3 cameraPosition(Minecraft client) {
        return client.gameRenderer.getMainCamera().position();
    }
}

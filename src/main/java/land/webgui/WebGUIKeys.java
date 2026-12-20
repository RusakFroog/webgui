package land.webgui;

import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class WebGUIKeys {

    static final InputConstants.Type KEY_TYPE = InputConstants.Type.KEYSYM;
    static final int KEY_F12 = GLFW.GLFW_KEY_F12;
    static final int KEY_GRAVE = GLFW.GLFW_KEY_GRAVE_ACCENT;
    private static KeyMapping hudInteractive;
    private static KeyMapping devtools;

    private WebGUIKeys() {}

    public static void register() {
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, "web"));
        hudInteractive = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.webgui.hud_interactive",
                KEY_TYPE,
                WebGUIKeys.KEY_GRAVE,
                cat));
        devtools = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.webgui.devtools",
                KEY_TYPE,
                WebGUIKeys.KEY_F12,
                cat));
    }

    public static void tick(Minecraft client) {
        while (hudInteractive.consumeClick()) {
            WebHudOverlay.toggleInteractive(client);
        }
        while (devtools.consumeClick()) {
            // The screen has its own F12: a page in a screen gets the key before any key
            // binding does, so this is only ever the page without focus.
            WebGUIDevToolsWindow.open(WebSession.browser());
        }
    }

}

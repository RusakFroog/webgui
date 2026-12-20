package land.webgui.compat;

import land.webgui.WebGUIMod;

/** Making an identifier. */
public final class Ids {

    private Ids() {
    }

    /** An identifier in this mod's own namespace. */
    public static net.minecraft.resources.Identifier of(String path) {
        return net.minecraft.resources.Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, path);
    }

    /** An identifier in someone else's namespace — the game's own, usually. */
    public static net.minecraft.resources.Identifier of(String namespace, String path) {
        return net.minecraft.resources.Identifier.fromNamespaceAndPath(namespace, path);
    }
}

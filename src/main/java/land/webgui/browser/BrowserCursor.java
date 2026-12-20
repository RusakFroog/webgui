package land.webgui.browser;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * The cursor a page asked for, on the game's window.
 *
 * <p>java-cef flattens Chromium's cursor to one of AWT's fourteen, so {@code grab} and
 * {@code zoom-in} arrive as a plain arrow. Reset on close, or the player keeps the page's
 * cursor in the world.
 */
final class BrowserCursor {

    /** GLFW's own, created once each and kept for as long as the game runs. */
    private static final Map<Integer, Long> SHAPES = new HashMap<>();

    /** Said once per name, not once per pixel the mouse crosses. */
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private String current = "default";

    /** Takes what the page asked for, if it is not what is already showing. */
    void set(String cssCursor) {
        String wanted = cssCursor == null ? "default" : cssCursor;
        if (wanted.equals(current)) {
            return;
        }
        current = wanted;
        // Once per distinct name. What a page writes in CSS and what arrives here are not the
        // same thing — java-cef turns Chromium's cursor into one of AWT's fourteen first — so
        // this is the only place the two can be compared.
        long handle = shapeFor(wanted);
        if (SEEN.add(wanted)) {
            land.webgui.WebGUIMod.LOGGER.debug("webgui: cursor \"{}\" -> {}",
                    wanted, handle == 0L ? "no shape, left as the arrow" : "a shape of its own");
        }
        apply(handle);
    }

    /** Back to the game's own pointer. */
    void reset() {
        if ("default".equals(current)) {
            return;
        }
        current = "default";
        apply(0L);
    }

    private static void apply(long cursor) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) {
            return;
        }
        long window = minecraft.getWindow().handle();
        GLFW.glfwSetCursor(window, cursor);
    }

    /**
     * @return the GLFW cursor to show, or zero for the window's own
     */
    private static long shapeFor(String cssCursor) {
        int shape = switch (cssCursor) {
            case "pointer", "grab", "grabbing" -> GLFW.GLFW_HAND_CURSOR;
            case "text", "vertical-text" -> GLFW.GLFW_IBEAM_CURSOR;
            case "crosshair", "cell" -> GLFW.GLFW_CROSSHAIR_CURSOR;
            case "e-resize", "w-resize", "ew-resize", "col-resize" -> GLFW.GLFW_HRESIZE_CURSOR;
            case "n-resize", "s-resize", "ns-resize", "row-resize" -> GLFW.GLFW_VRESIZE_CURSOR;
            case "nw-resize", "se-resize", "nwse-resize" -> GLFW.GLFW_RESIZE_NWSE_CURSOR;
            case "ne-resize", "sw-resize", "nesw-resize" -> GLFW.GLFW_RESIZE_NESW_CURSOR;
            case "move", "all-scroll" -> GLFW.GLFW_RESIZE_ALL_CURSOR;
            default -> 0;
        };
        if (shape == 0) {
            return 0L;
        }
        // Created once per shape. Making one per hover would leak a handle for every pixel the
        // mouse crosses a link.
        return SHAPES.computeIfAbsent(shape, GLFW::glfwCreateStandardCursor);
    }
}

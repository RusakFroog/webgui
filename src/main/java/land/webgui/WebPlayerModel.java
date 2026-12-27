package land.webgui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * The player's own model, drawn by the game over a rectangle of the page, as in the vanilla
 * inventory: with the skin, the armor and the held item the player really has.
 *
 * <p>Always above the page: a browser is one flat texture, there is nothing to put the model
 * between. Like {@link WebVanillaHud}, it goes away together with the page that asked for it.
 */
public final class WebPlayerModel {
    // Vanilla draws the model at size 30 in a box of 49 by 70.
    private static final float SIZE_TO_WIDTH = 30f / 49f;
    private static final float SIZE_TO_HEIGHT = 30f / 70f;
    private static final float Y_OFFSET = 0.0625f;

    /** In fractions of the page, so neither the zoom nor the GUI scale matters. */
    record Area(double x, double y, double width, double height) {}

    private static Area area;

    private WebPlayerModel() {}

    /** Shows the model where the page says, or hides it when that is not a rectangle. */
    static void set(JsonObject spec) {
        area = parse(spec);
    }

    /** The page closed or loaded a new document. */
    static void clear() {
        area = null;
    }

    /** The part of the rectangle that is on the page, or null when there is none. */
    static Area parse(JsonObject spec) {
        double x = number(spec, "x");
        double y = number(spec, "y");
        double width = number(spec, "width");
        double height = number(spec, "height");
        double left = Math.max(0, x);
        double top = Math.max(0, y);
        double right = Math.min(1, x + width);
        double bottom = Math.min(1, y + height);
        // Written so that NaN, which a missing number is, fails it too.
        if (!(right > left && bottom > top)) {
            return null;
        }
        return new Area(left, top, right - left, bottom - top);
    }

    private static double number(JsonObject spec, String name) {
        JsonElement value = spec.get(name);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
                ? value.getAsDouble() : Double.NaN;
    }

    static void draw(GuiGraphics context, Minecraft client) {
        Area shown = area;
        if (shown == null || client.player == null) {
            return;
        }
        var window = client.getWindow();
        int left = (int) Math.round(shown.x() * window.getGuiScaledWidth());
        int top = (int) Math.round(shown.y() * window.getGuiScaledHeight());
        int right = (int) Math.round((shown.x() + shown.width()) * window.getGuiScaledWidth());
        int bottom = (int) Math.round((shown.y() + shown.height()) * window.getGuiScaledHeight());
        int size = (int) Math.min((right - left) * SIZE_TO_WIDTH, (bottom - top) * SIZE_TO_HEIGHT);
        if (size <= 0) {
            return;
        }
        InventoryScreen.renderEntityInInventoryFollowsMouse(context, left, top, right, bottom, size, Y_OFFSET,
                (float) client.mouseHandler.getScaledXPos(window), (float) client.mouseHandler.getScaledYPos(window),
                client.player);
    }
}

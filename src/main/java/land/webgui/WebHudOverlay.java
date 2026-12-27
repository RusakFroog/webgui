package land.webgui;

import land.webgui.compat.Mc;
import land.webgui.browser.WebBrowser;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.resources.Identifier;

/**
 * Draws the page over the game, and lends it the mouse while the player holds the HUD key's
 * interactive mode. With a {@link WebViewScreen} open the screen draws it instead.
 */
public final class WebHudOverlay {
    private static boolean pageReady;
    private static boolean hudInteractive;
    private static int lastPixelW = -1;
    private static int lastPixelH = -1;
    private static boolean cursorUnlockedForWebHud;

    private WebHudOverlay() {}

    public static boolean isHudInteractive() {
        return hudInteractive;
    }

    public static boolean shouldDeliverHudBrowserInput(Minecraft client) {
        return client != null && hudInteractive && Mc.screen(client) == null && WebSession.browser() != null;
    }

    public static void tickCursor(Minecraft client) {
        if (Mc.screen(client) != null) {
            return;
        }
        if (hudInteractive) {
            client.mouseHandler.releaseMouse();
            cursorUnlockedForWebHud = true;
            return;
        }
        if (cursorUnlockedForWebHud) {
            client.mouseHandler.grabMouse();
            cursorUnlockedForWebHud = false;
        }
    }

    public static void toggleInteractive(Minecraft client) {
        WebBrowser browser = WebSession.browser();
        if (browser == null || Mc.screen(client) != null) {
            return;
        }
        hudInteractive = !hudInteractive;
        if (!hudInteractive) {
            browser.releaseInput();
        }
        tickCursor(client);
    }

    /**
     * Clears all overlay state. Called when leaving a world (disconnect / exit to title).
     * The browser is closed separately via {@link WebSession#dispose()}.
     */
    public static void reset() {
        pageReady = false;
        hudInteractive = false;
        cursorUnlockedForWebHud = false;
        lastPixelW = -1;
        lastPixelH = -1;
    }

    static void onBrowserOpened() {
        pageReady = false;
        lastPixelW = -1;
        lastPixelH = -1;
        resizeBrowser(Minecraft.getInstance());
    }

    /** The page has all the input now; when it gives it back, the mouse goes to the game. */
    static void onFocused() {
        hudInteractive = false;
        // Not grabbed here: the game does that itself when the screen closes, and grabbing it
        // under an open screen would close that screen.
        cursorUnlockedForWebHud = false;
    }

    static void onPageGone() {
        pageReady = false;
        hudInteractive = false;
    }

    static void onPageLoaded(WebBrowser browser) {
        if (browser == WebSession.browser()) {
            pageReady = true;
            WebViewLayout.applyZoom(browser);
        }
    }

    public static void register() {
        HudRenderCallback.EVENT.register(WebHudOverlay::onHudRender);
    }

    private static void onHudRender(GuiGraphics context, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (Mc.screen(client) instanceof WebViewScreen) {
            return;
        }
        draw(context);
        // Only while the page holds the mouse, or a player looking around gets its cursor.
    }

    // The page over the whole window, for the overlay and for WebViewScreen.
    static void draw(GuiGraphics context) {
        WebBrowser browser = WebSession.browser();
        if (browser == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        resizeBrowser(client);
        if (!pageReady || !browser.isTextureReady()) {
            return;
        }
        net.minecraft.resources.Identifier tex = browser.getTextureIdentifier();
        if (tex == null) return;
        int sw = client.getWindow().getGuiScaledWidth();
        int sh = client.getWindow().getGuiScaledHeight();
        context.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0f, 0f, sw, sh, sw, sh);
        WebPlayerModel.draw(context, client);
    }

    public static boolean containsMouse(double mouseX, double mouseY, Minecraft client) {
        int sw = client.getWindow().getGuiScaledWidth();
        int sh = client.getWindow().getGuiScaledHeight();
        return mouseX >= 0 && mouseY >= 0 && mouseX < sw && mouseY < sh;
    }

    public static int toBrowserLocalX(double mouseX, Minecraft client) {
        int sw = client.getWindow().getGuiScaledWidth();
        return (int) Math.round(mouseX * browserViewSize(client)[0] / (double) Math.max(1, sw));
    }

    public static int toBrowserLocalY(double mouseY, Minecraft client) {
        int sh = client.getWindow().getGuiScaledHeight();
        return (int) Math.round(mouseY * browserViewSize(client)[1] / (double) Math.max(1, sh));
    }

    static void resizeBrowser(Minecraft client) {
        WebBrowser browser = WebSession.browser();
        if (browser == null) {
            return;
        }
        int[] size = browserViewSize(client);
        int pxW = size[0];
        int pxH = size[1];
        if (pxW != lastPixelW || pxH != lastPixelH) {
            browser.resize(pxW, pxH);
            WebViewLayout.applyZoom(browser);
            lastPixelW = pxW;
            lastPixelH = pxH;
        }
    }

    // Browser view size = the GUI's size in physical px; page zoom keeps the CSS viewport logical.
    private static int[] browserViewSize(Minecraft client) {
        var window = client.getWindow();
        return WebViewLayout.browserSize(
                window.getGuiScaledWidth(), window.getGuiScaledHeight(), window.getGuiScale());
    }
}

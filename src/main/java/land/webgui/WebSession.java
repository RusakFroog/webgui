package land.webgui;

import land.webgui.browser.WebBrowser;
import land.webgui.compat.Mc;
import com.google.gson.Gson;
import net.minecraft.client.Minecraft;

/**
 * The player's one browser: the server's page, opened on join and kept until the player leaves.
 *
 * <p>It is always drawn over the game. What changes is who has the input: the page while a
 * {@link WebViewScreen} is open, which is what focus means here, and the game the rest of the
 * time. Pages on screens in the world have browsers of their own; see
 * {@link land.webgui.screen.WorldScreens}.
 *
 * <p>Everything here runs on the client thread, except {@link #browser()}.
 */
public final class WebSession {
    private static final Gson GSON = new Gson();

    private static volatile WebBrowser browser;
    private static String appUrl = "";
    /** A route the server opened before the page could take it. */
    private static String pendingRoute = "";
    /** Whether the page has said anything since it loaded: one that has not may be a blank error page. */
    private static boolean pageAlive;
    /** What the page was last told. */
    private static boolean focused;

    private WebSession() {}

    public static WebBrowser browser() {
        return browser;
    }

    /** Whether the page has the cursor: focused, or lent the mouse by the HUD key. */
    public static boolean hasCursor() {
        return Mc.screen(Minecraft.getInstance()) instanceof WebViewScreen || WebHudOverlay.isHudInteractive();
    }

    static boolean pageAlive() {
        return browser != null && pageAlive;
    }

    public static void dispose() {
        close();
        appUrl = "";
        pendingRoute = "";
        focused = false;
        WebviewClientBridge.clearCache();
    }

    private static void close() {
        WebBrowser closing = browser;
        browser = null;
        pageAlive = false;
        // Whatever the page hid comes back with it.
        WebVanillaHud.clear();
        WebPlayerModel.clear();
        if (closing != null) {
            closing.close();
        }
    }

    /**
     * The page the server runs its interface on. Sent on join and after every reload, each time
     * with a fresh token, so the same file again changes nothing.
     */
    static void setApp(Minecraft client, String url) {
        String next = url == null ? "" : url.trim();
        boolean same = filePart(next).equals(filePart(appUrl));
        appUrl = next;
        if (!next.isEmpty() && browser == null && !WebBrowser.ready()) {
            // tick() opens it once Chromium is up.
            Mc.tell(client, net.minecraft.network.chat.Component.translatable("message.webgui.mcef_not_ready"));
        }
        if (same || browser == null) {
            return;
        }
        if (next.isEmpty()) {
            unfocusForGood(client);
            close();
        } else {
            browser.loadURL(WebGUIAssetServer.resolve(next));
        }
    }

    static void tick(Minecraft client) {
        if (browser == null && !appUrl.isEmpty() && client.player != null && WebBrowser.ready()) {
            browser = WebBrowser.create(WebGUIAssetServer.resolve(appUrl), true,
                    WebviewScriptInject.bridgeSetup(WebGUIAssetServer.base()));
            WebHudOverlay.onBrowserOpened();
            WebviewClientBridge.clearCache();
        }
        // Compared with the screen that is really open rather than tracked through its opening and
        // closing: the game may replace it with another one at any moment.
        boolean now = Mc.screen(client) instanceof WebViewScreen;
        if (now != focused) {
            focused = now;
            reportFocus();
        }
    }

    private static void reportFocus() {
        String event = focused ? "focus" : "blur";
        execute("if(window.webgui)window.webgui.focused=" + focused + ";"
                + "window.dispatchEvent(new CustomEvent('webgui:" + event + "',{detail:null}));");
    }

    private static void execute(String js) {
        WebBrowser target = browser;
        if (target == null) {
            return;
        }
        try {
            String url = target.getURL();
            target.executeJavaScript("(function(){" + js + "})();", url != null ? url : "", 0);
        } catch (Throwable t) {
            WebGUIMod.LOGGER.debug("webgui session: {}", t.toString());
        }
    }

    /** Gives the page the cursor, the mouse and the keyboard. */
    static void focus(Minecraft client) {
        if (browser == null || client.player == null || Mc.screen(client) instanceof WebViewScreen) {
            return;
        }
        // A page has no business over the vanilla death screen: its Respawn button is the only one.
        if (WebGUIDeathScreen.playerDead(client) && !WebGUIDeathScreen.hidden()) {
            return;
        }
        Mc.openScreen(client, new WebViewScreen());
    }

    /** Gives the input back to the game, unless the player is dead and has nothing else to look at. */
    static void unfocus(Minecraft client) {
        if (Mc.screen(client) instanceof WebViewScreen && !WebGUIDeathScreen.playerDead(client)) {
            Mc.openScreen(client, null);
        }
    }

    /** For a page that is going away. The game puts its own death screen up if the player is dead. */
    private static void unfocusForGood(Minecraft client) {
        pageAlive = false;
        if (client.level != null && Mc.screen(client) instanceof WebViewScreen) {
            Mc.openScreen(client, null);
        }
    }

    /**
     * Shows {@code url}'s route in the page that is already open, and gives it the input. Only a
     * route of {@code appUrl}'s own file: any other would unload the whole interface.
     */
    static void openRoute(Minecraft client, String url) {
        String route = route(url);
        if (appUrl.isEmpty() || route.isEmpty() || !filePart(url).equals(filePart(appUrl))) {
            WebGUIMod.LOGGER.warn("webgui: not opening {} - only a route of the server's page can be opened: {}#/...",
                    filePart(url) + route, appUrl.isEmpty() ? "appUrl (not set)" : filePart(appUrl));
            return;
        }
        if (!pageAlive()) {
            pendingRoute = route;
            return;
        }
        execute("window.location.hash=" + GSON.toJson(route) + ";");
        focus(client);
    }

    /** The page sent something, so its scripts run. */
    static void pageSpoke(Minecraft client, int browserId) {
        WebBrowser current = browser;
        if (pageAlive || current == null || current.nativeId() != browserId) {
            return;
        }
        pageAlive = true;
        if (!pendingRoute.isEmpty()) {
            String route = pendingRoute;
            pendingRoute = "";
            execute("window.location.hash=" + GSON.toJson(route) + ";");
            focus(client);
        }
    }

    /** The document went away: another is loading in its place, or its process died. */
    static void pageGone(Minecraft client, WebBrowser which) {
        if (which != browser) {
            return;
        }
        unfocusForGood(client);
        WebVanillaHud.clear();
        WebPlayerModel.clear();
        WebHudOverlay.onPageGone();
    }

    /** The address without its query and fragment; {@code webgui://} alone is its index.html. */
    static String filePart(String url) {
        if (url == null) {
            return "";
        }
        String file = url.trim();
        int end = file.indexOf('#');
        if (end >= 0) {
            file = file.substring(0, end);
        }
        end = file.indexOf('?');
        if (end >= 0) {
            file = file.substring(0, end);
        }
        if (file.regionMatches(true, 0, "webgui://", 0, 9)) {
            String path = file.substring(9);
            while (path.startsWith("/")) {
                path = path.substring(1);
            }
            return "webgui://" + (path.isEmpty() ? "index.html" : path);
        }
        return file;
    }

    /** The fragment with its {@code #}, or empty when the address has none. */
    static String route(String url) {
        int hash = url == null ? -1 : url.indexOf('#');
        String route = hash < 0 ? "" : url.substring(hash).trim();
        return route.length() > 1 ? route : "";
    }

    /**
     * Refreshes the page if it came from the server's own files.
     *
     * The address does not change across a reload, only the bytes behind it, so nothing
     * would make the browser ask again on its own. A page from a web host is left alone.
     */
    public static void reloadBundledPages() {
        String origin = WebGUIAssetServer.origin();
        WebBrowser target = browser;
        if (origin.isEmpty() || target == null) {
            return;
        }
        String url = target.getURL();
        if (url == null || !url.startsWith(origin)) {
            return;
        }
        target.reload();
        // The bridge only pushes what changed, and a reloaded page has nothing.
        WebviewClientBridge.clearCache();
    }
}

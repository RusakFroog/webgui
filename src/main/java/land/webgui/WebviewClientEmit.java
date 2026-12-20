package land.webgui;

import land.webgui.browser.WebBrowser;
import com.google.gson.Gson;

public final class WebviewClientEmit {
    private static final Gson GSON = new Gson();

    /** The event name a server sends a toast under; see WebviewApi.showToast. */
    public static final String TOAST_EVENT = "webgui:toast";

    private WebviewClientEmit() {}

    private static void showToast(String jsonPayload) {
        try {
            com.google.gson.JsonElement spec = com.google.gson.JsonParser.parseString(jsonPayload);
            if (spec.isJsonObject()) {
                WebToast.show(spec.getAsJsonObject(), false);
            }
        } catch (RuntimeException e) {
            WebGUIMod.LOGGER.debug("webgui toast: {}", e.toString());
        }
    }

    /** Called on the Minecraft client thread after receiving a WebviewEmitS2CPayload. */
    public static void dispatch(String eventName, String jsonPayload) {
        // Reserved: the server asking for a toast. Handled before the check for an open
        // page, because a toast is exactly what a server sends when there is none.
        if (TOAST_EVENT.equals(eventName)) {
            showToast(jsonPayload);
            return;
        }
        // Reserved too: the screens in the world, which have nothing to do with the open page.
        if (land.webgui.protocol.Screens.EVENT.equals(eventName)) {
            land.webgui.screen.WorldScreens.onMessage(jsonPayload);
            return;
        }
        WebBrowser page = WebSession.browser();
        if (page == null) return;

        // GSON.toJson produces a properly escaped JS string literal, e.g. "\"my\\\"event\""
        String encodedName = GSON.toJson(eventName);
        String data = (jsonPayload == null || jsonPayload.isBlank()) ? "null" : jsonPayload;

        String js = "(function(){"
                + "var n=" + encodedName + ";"
                + "var d=" + data + ";"
                // Only the event. webgui.on() listens for it on window, so calling its
                // handlers here as well ran every one of them twice.
                + "window.dispatchEvent(new CustomEvent('webgui:'+n,{detail:d}));"
                + "})();";

        executeJs(page, js);
    }

    /**
     * Like {@link #dispatch}, but only to a page whose origin the server trusts — for what the
     * player would not want any page to see.
     */
    static void dispatchToTrusted(String eventName, String jsonPayload) {
        String js = "(function(){var d=" + jsonPayload + ";"
                + "window.dispatchEvent(new CustomEvent('webgui:'+" + GSON.toJson(eventName) + ",{detail:d}));"
                + "})();";
        WebBrowser page = WebSession.browser();
        if (page != null && WebGUITrustedOrigins.isTrusted(page.getURL())) executeJs(page, js);
    }

    private static void executeJs(WebBrowser browser, String js) {
        try {
            String url = browser.getURL();
            browser.executeJavaScript(js, url != null ? url : "", 0);
        } catch (Throwable t) {
            WebGUIMod.LOGGER.debug("webgui emit dispatch: {}", t.toString());
        }
    }
}

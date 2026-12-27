package land.webgui;

import land.webgui.browser.WebBrowser;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.browser.CefMessageRouter;
import org.cef.callback.CefQueryCallback;
import org.cef.handler.CefMessageRouterHandlerAdapter;

// Built-in channels: "focus" and "unfocus" — take the input from the game and give it back;
// "log" — logs to console;
// "toast" and "sound" — a toast or a game sound, both rate limited;
// "vanilla" and "player_model" — which HUD elements the game leaves out, where it draws the player;
// "command" — runs a command as the player, only from a trusted origin (see WebGUITrustedOrigins);
// "webgui:rpc" — a call of the server's, answered when the server answers (see PageRpc).
// Other channels are forwarded to the server as page events.
public final class WebviewPageToClientBridge {
    private WebviewPageToClientBridge() {}

    public static void register() {
        CefMessageRouter router = CefMessageRouter.create();
        router.addHandler(new CefMessageRouterHandlerAdapter() {
            @Override
            public boolean onQuery(CefBrowser browser, CefFrame frame, long queryId,
                                   String request, boolean persistent, CefQueryCallback callback) {
                try {
                    String screen = browser != null
                            ? land.webgui.screen.WorldScreens.screenOfNative(browser.getIdentifier()) : null;
                    if (screen != null) {
                        dispatchFromScreen(screen, request, callback);
                    } else {
                        dispatch(browser != null ? browser.getIdentifier() : -1, frame, queryId, request, callback);
                    }
                } catch (Throwable t) {
                    WebGUIMod.LOGGER.warn("[webgui page→game] handler error", t);
                    callback.failure(-1, t.getMessage() != null ? t.getMessage() : "error");
                }
                return true;
            }

            @Override
            public void onQueryCanceled(CefBrowser browser, CefFrame frame, long queryId) {
                PageRpc.canceled(queryId);
            }
        }, true);
        // Additive, unlike the display and load handlers: java-cef keeps a list of routers,
        // so this one sits beside the engine's own plumbing rather than on top of it.
        WebBrowser.client().addMessageRouter(router);
    }

    private static void dispatch(int browserId, CefFrame frame, long queryId, String request, CefQueryCallback callback) {
        if (request == null || request.isBlank()) {
            callback.failure(-2, "empty request");
            return;
        }

        Minecraft.getInstance().execute(() -> WebSession.pageSpoke(Minecraft.getInstance(), browserId));

        JsonObject obj = tryParseObject(request);

        if (obj == null) {
            WebGUIMod.LOGGER.debug("[webgui page→game] {}", request);
            callback.success("{\"ok\":true}");
            return;
        }

        String channel = obj.has("channel") && !obj.get("channel").isJsonNull()
                ? obj.get("channel").getAsString()
                : "message";

        switch (channel) {
            case "log" -> {
                String level = obj.has("level") ? obj.get("level").getAsString() : "info";
                String msg   = obj.has("message") ? obj.get("message").getAsString() : request;
                log(level, msg);
            }
            // A toast belongs to the game, not to the page, so it never reaches the server
            // and outlives the page that asked for it. Rate limited in WebToast.
            case "toast" -> {
                final JsonObject spec = obj;
                Minecraft.getInstance().execute(() -> WebToast.show(spec, true));
            }
            // Played by the game under the player's own volume settings; never reaches the
            // server. Rate limited in WebSound.
            case "sound" -> {
                final JsonObject spec = obj;
                Minecraft.getInstance().execute(() -> WebSound.play(spec));
            }
            // The vanilla HUD elements this page draws for itself. Only ever hides parts of
            // the player's own screen, and only while this page is on it; see WebVanillaHud.
            case "vanilla" -> {
                var names = obj.has("hide") && obj.get("hide").isJsonArray() ? obj.getAsJsonArray("hide") : null;
                Minecraft.getInstance().execute(() -> WebVanillaHud.set(names));
            }
            // The player's model over a part of the page; see WebPlayerModel.
            case "player_model" -> {
                final JsonObject spec = obj;
                Minecraft.getInstance().execute(() -> WebPlayerModel.set(spec));
            }
            // Spoken as the player, so only from where commands are allowed from too.
            case "chat" -> {
                if (frame == null || !frame.isMain() || !WebGUITrustedOrigins.isTrusted(frame.getURL())) {
                    WebGUIMod.LOGGER.warn("[webgui] blocked chat from untrusted origin: {}",
                            frame != null ? frame.getURL() : "?");
                    callback.failure(-4, "untrusted origin");
                    return;
                }
                String message = obj.has("message") && !obj.get("message").isJsonNull()
                        ? obj.get("message").getAsString() : null;
                String refused = WebviewChatBridge.send(message);
                if (refused != null) {
                    callback.failure(-6, refused);
                    return;
                }
            }
            // Keys the page listens for while it does not have the keyboard. Answered
            // here, with whether the key was taken, rather than forwarded anywhere.
            case "hotkey" -> {
                String op = string(obj, "op");
                String id = string(obj, "id");
                if ("unregister".equals(op)) {
                    PageHotkeys.unregister(browserId, id);
                    callback.success("true");
                } else {
                    String refused = PageHotkeys.register(browserId, id, string(obj, "key"));
                    if (refused != null) {
                        WebGUIMod.LOGGER.debug("[webgui] hotkey {} refused: {}", id, refused);
                    }
                    callback.success(refused == null ? "true" : "false");
                }
                return;
            }
            // A call of the server's: answered when the server answers, not here.
            case RPC_CHANNEL -> {
                JsonElement args = obj.get("args");
                PageRpc.call(queryId, string(obj, "method"), args == null ? "null" : args.toString(), callback);
                return;
            }
            case "focus" -> {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> WebSession.focus(mc));
            }
            case "unfocus" -> {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> WebSession.unfocus(mc));
            }
            case "command" -> {
                String cmd = obj.has("command") && !obj.get("command").isJsonNull()
                        ? obj.get("command").getAsString() : null;
                if (cmd == null || cmd.isBlank()) {
                    callback.failure(-3, "empty command");
                    return;
                }
                // Only the main frame of a server-declared trusted origin may run commands.
                if (frame == null || !frame.isMain() || !WebGUITrustedOrigins.isTrusted(frame.getURL())) {
                    WebGUIMod.LOGGER.warn("[webgui] blocked command from untrusted origin: {}",
                            frame != null ? frame.getURL() : "?");
                    callback.failure(-4, "untrusted origin");
                    return;
                }
                String raw = cmd.startsWith("/") ? cmd.substring(1) : cmd;
                if (raw.length() > WebviewPayloads.MAX_EVENT_DATA_LENGTH) {
                    callback.failure(-5, "command too long");
                    return;
                }
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> {
                    if (mc.player != null && mc.getConnection() != null) {
                        mc.player.connection.sendCommand(raw);
                    }
                });
            }
            default -> {
                if (request.length() > WebviewPayloads.MAX_EVENT_DATA_LENGTH) {
                    WebGUIMod.LOGGER.warn("[webgui page→game] [{}] payload too large ({} bytes), dropping", channel, request.length());
                    break;
                }
                Minecraft mc = Minecraft.getInstance();
                if (mc.getConnection() != null) {
                    String ch  = channel;
                    String pay = request;
                    mc.execute(() -> sendToServer(ch, pay));
                } else {
                    WebGUIMod.LOGGER.debug("[webgui page→game] [{}] {}", channel, request);
                }
            }
        }

        callback.success("{\"ok\":true}");
    }

    /**
     * A message from a page on a screen in the world.
     *
     * <p>Such a page is something the player walked past, not something they opened, so it
     * gets far less than a page they are looking at: it may log, play a sound while the player
     * stands near it, and send events to the server — marked with the screen they came from,
     * so the server knows which of its screens was used. Taking the input, hiding the HUD,
     * toasts, chat and commands all act on the player's own screen and are refused.
     */
    private static void dispatchFromScreen(String screen, String request, CefQueryCallback callback) {
        JsonObject obj = tryParseObject(request);
        if (obj == null) {
            callback.success("{\"ok\":true}");
            return;
        }
        String channel = obj.has("channel") && !obj.get("channel").isJsonNull()
                ? obj.get("channel").getAsString() : "message";
        Minecraft mc = Minecraft.getInstance();
        switch (channel) {
            case "log" -> {
                String level = obj.has("level") ? obj.get("level").getAsString() : "info";
                String msg   = obj.has("message") ? obj.get("message").getAsString() : request;
                log(level, "[screen " + screen + "] " + msg);
            }
            case "sound" -> mc.execute(() -> {
                if (land.webgui.screen.WorldScreens.distanceTo(screen) <= SCREEN_SOUND_RANGE) {
                    WebSound.play(obj);
                }
            });
            case "focus", "unfocus", "toast", "vanilla", "player_model", "chat", "command", RPC_CHANNEL -> {
                callback.failure(-7, "not available to a page on a screen in the world");
                return;
            }
            // Only the player's own page gets keys; a screen's registerHotkey resolves to false.
            case "hotkey" -> {
                callback.success("false");
                return;
            }
            default -> {
                // Set here, whatever the page put there: the server must be able to trust it.
                obj.addProperty("screen", screen);
                String payload = obj.toString();
                if (payload.length() > WebviewPayloads.MAX_EVENT_DATA_LENGTH) {
                    callback.failure(-5, "payload too large");
                    return;
                }
                if (mc.getConnection() != null) {
                    mc.execute(() -> sendToServer(channel, payload));
                }
            }
        }
        callback.success("{\"ok\":true}");
    }

    /** {@code webgui.callServerRpc}, answered through {@link PageRpc}. */
    private static final String RPC_CHANNEL = "webgui:rpc";

    /** How near a screen the player must be to hear the sounds its page plays. */
    private static final double SCREEN_SOUND_RANGE = 16;

    private static String string(JsonObject obj, String name) {
        var value = obj.get(name);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    private static JsonObject tryParseObject(String text) {
        try {
            JsonElement el = JsonParser.parseString(text);
            return el.isJsonObject() ? el.getAsJsonObject() : null;
        } catch (JsonSyntaxException e) {
            return null;
        }
    }

    /** A page event, to the server; call on the client thread. */
    public static void sendToServer(String channel, String jsonPayload) {
        if (ClientPlayNetworking.canSend(WebviewPayloads.WebviewPageEventC2SPayload.TYPE)) {
            ClientPlayNetworking.send(new WebviewPayloads.WebviewPageEventC2SPayload(channel, jsonPayload));
        }
    }

    private static void log(String level, String msg) {
        String line = "[webgui page→game] " + msg;
        switch (level.toLowerCase()) {
            case "warn", "warning" -> WebGUIMod.LOGGER.warn(line);
            case "error"           -> WebGUIMod.LOGGER.error(line);
            case "debug"           -> WebGUIMod.LOGGER.debug(line);
            default                -> WebGUIMod.LOGGER.info(line);
        }
    }
}

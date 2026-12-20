package land.webgui.paper;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import land.webgui.protocol.Payloads;
import land.webgui.protocol.Protocol;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

/**
 * Methods pages call with {@code webgui.callServerRpc(method, args)}, one handler each, registered
 * by other plugins through {@link WebGUI#registerRpc} and answered on
 * {@link Protocol.Channel#RPC_RESULT} by the id the client gave the call.
 *
 * <p>Every call is answered, a failed one with a short code: the page's promise waits on it, and
 * one that never settles is far worse to diagnose than one that says why. A plugin's methods go
 * when it is disabled, so it can register them again when it comes back.
 */
final class Rpc implements Listener {

    /** Answers to a call that did not get as far as a handler. */
    static final String UNKNOWN_METHOD = "unknown_method";
    static final String RATE_LIMITED = "rate_limited";
    static final String INTERNAL_ERROR = "internal_error";
    static final String RESULT_TOO_LARGE = "result_too_large";

    private static final TypeAdapter<JsonElement> ELEMENT = new Gson().getAdapter(JsonElement.class);

    private record Method(Plugin owner, WebGUI.AsyncRpcHandler handler) {}

    private final WebGUIPaper plugin;
    private final Map<String, Method> methods = new ConcurrentHashMap<>();

    Rpc(WebGUIPaper plugin) {
        this.plugin = plugin;
    }

    /** @throws IllegalStateException when the method already has a handler */
    void register(Plugin owner, String method, WebGUI.AsyncRpcHandler handler) {
        if (owner == null || handler == null) {
            throw new IllegalArgumentException("owner and handler are required");
        }
        if (method == null || method.isBlank() || method.length() > Protocol.MAX_EVENT_NAME_LENGTH) {
            throw new IllegalArgumentException("method must be 1 to " + Protocol.MAX_EVENT_NAME_LENGTH + " characters");
        }
        Method previous = methods.putIfAbsent(method, new Method(owner, handler));
        if (previous != null) {
            throw new IllegalStateException("RPC method " + method + " is already registered by "
                    + previous.owner().getName());
        }
    }

    boolean unregister(String method) {
        return method != null && methods.remove(method) != null;
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        forget(event.getPlugin());
    }

    /** Drops every method of one plugin. */
    void forget(Plugin owner) {
        methods.values().removeIf(m -> m.owner().equals(owner));
    }

    /** Calls the handler and answers; on the main thread, where a handler may use the Bukkit API. */
    void dispatch(Player player, Payloads.RpcRequest request) {
        Method method = methods.get(request.method());
        if (method == null) {
            fail(player, request.requestId(), UNKNOWN_METHOD);
            return;
        }
        CompletionStage<String> result;
        try {
            result = method.handler().handle(player, request.json());
        } catch (RuntimeException e) {
            result = CompletableFuture.failedFuture(e);
        }
        if (result == null) {
            result = CompletableFuture.completedFuture(null);
        }
        result.whenComplete((json, error) -> {
            if (error == null) {
                answer(player, request, json);
            } else {
                fail(player, request.requestId(), code(player, request.method(), error));
            }
        });
    }

    private void answer(Player player, Payloads.RpcRequest request, String json) {
        String out = json == null ? "null" : json;
        if (!isJson(out)) {
            plugin.getLogger().warning("RPC " + request.method() + " for " + player.getName()
                    + " returned something that is not JSON; a string has to be quoted");
            fail(player, request.requestId(), INTERNAL_ERROR);
            return;
        }
        if (out.length() > Protocol.MAX_EVENT_DATA_LENGTH) {
            plugin.getLogger().warning("RPC " + request.method() + " for " + player.getName() + " returned "
                    + out.length() + " characters, over " + Protocol.MAX_EVENT_DATA_LENGTH);
            fail(player, request.requestId(), RESULT_TOO_LARGE);
            return;
        }
        send(player, new Payloads.RpcResult(request.requestId(), true, out));
    }

    /**
     * Whether the page's {@code JSON.parse} will take it. Strict, unlike {@code JsonParser}, which
     * reads a bare {@code hello} as a string.
     */
    static boolean isJson(String text) {
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            reader.setLenient(false);
            ELEMENT.read(reader);
            return reader.peek() == JsonToken.END_DOCUMENT;
        } catch (IOException | RuntimeException notJson) {
            return false;
        }
    }

    void fail(Player player, int requestId, String code) {
        send(player, new Payloads.RpcResult(requestId, false, code));
    }

    private String code(Player player, String method, Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        if (cause instanceof RpcException rpc && rpc.code() != null && !rpc.code().isBlank()
                && rpc.code().length() <= Protocol.MAX_EVENT_NAME_LENGTH) {
            return rpc.code();
        }
        plugin.getLogger().warning("RPC " + method + " for " + player.getName() + ": " + cause);
        return INTERNAL_ERROR;
    }

    /** From any thread; sent from the main thread, and only to a player still there. */
    private void send(Player player, Payloads.RpcResult result) {
        byte[] bytes = result.encode();
        if (Bukkit.isPrimaryThread()) {
            if (player.isOnline()) {
                plugin.pages().send(player, Protocol.Channel.RPC_RESULT, bytes);
            }
        } else {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    plugin.pages().send(player, Protocol.Channel.RPC_RESULT, bytes);
                }
            });
        }
    }
}

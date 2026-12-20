package land.webgui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.cef.callback.CefQueryCallback;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@code webgui.callServerRpc(method, args)}: a page calls a method of the server and its promise
 * settles with what the server returns.
 *
 * <p>The page's query is held open here until the answer comes back, by the id this client gave
 * the request, so the answer reaches exactly the frame that asked and nothing else. A query the
 * page abandons (it went to another address, or closed) is dropped; one the server never answers
 * fails after {@link #TIMEOUT_MILLIS}; leaving the server fails them all.
 *
 * <p>Only the Paper plugin answers. Where the server has no such channel the call fails at once
 * with {@code unsupported} rather than waiting out the timeout.
 */
public final class PageRpc {
    /** The CEF error code of every failed call; the page switches on the message. */
    static final int FAILURE = -8;
    static final long TIMEOUT_MILLIS = 30_000;
    /** Calls waiting at once, across every page. */
    private static final int MAX_PENDING = 256;

    private record Pending(long queryId, CefQueryCallback callback, long deadline) {}

    // Added from the browser's thread, answered from the network's, expired on the game's.
    private static final Map<Integer, Pending> pending = new ConcurrentHashMap<>();
    private static final AtomicInteger nextId = new AtomicInteger();

    private PageRpc() {}

    /** Sends the call to the server; {@code callback} is answered later, exactly once. */
    static void call(long queryId, String method, String argsJson, CefQueryCallback callback) {
        if (method == null || method.isBlank() || method.length() > WebviewPayloads.MAX_EVENT_NAME_LENGTH) {
            callback.failure(FAILURE, "bad_method");
            return;
        }
        if (argsJson.length() > WebviewPayloads.MAX_EVENT_DATA_LENGTH) {
            callback.failure(FAILURE, "payload_too_large");
            return;
        }
        if (pending.size() >= MAX_PENDING) {
            callback.failure(FAILURE, "too_many_calls");
            return;
        }
        int id = nextId.incrementAndGet();
        pending.put(id, new Pending(queryId, callback, System.currentTimeMillis() + TIMEOUT_MILLIS));
        Minecraft.getInstance().execute(() -> send(id, method, argsJson));
    }

    private static void send(int id, String method, String argsJson) {
        if (Minecraft.getInstance().getConnection() == null
                || !ClientPlayNetworking.canSend(WebviewPayloads.WebviewRpcRequestC2SPayload.TYPE)) {
            fail(id, "unsupported");
            return;
        }
        ClientPlayNetworking.send(new WebviewPayloads.WebviewRpcRequestC2SPayload(id, method, argsJson));
    }

    /** The server's answer; one for a call no longer waiting is dropped. */
    static void onResult(int id, boolean ok, String json) {
        Pending p = pending.remove(id);
        if (p == null) {
            return;
        }
        if (ok) {
            p.callback().success(json);
        } else {
            p.callback().failure(FAILURE, json);
        }
    }

    /** The page gave up on the query: CEF has already told it, nobody is left to answer. */
    static void canceled(long queryId) {
        pending.values().removeIf(p -> p.queryId() == queryId);
    }

    /** Fails the calls the server has not answered in time; call on the client thread. */
    static void tick() {
        if (pending.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<Integer, Pending>> it = pending.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Pending> e = it.next();
            if (e.getValue().deadline() <= now) {
                it.remove();
                e.getValue().callback().failure(FAILURE, "timeout");
            }
        }
    }

    /** Leaving the server: nobody will answer what is still waiting. */
    static void clear() {
        for (Integer id : pending.keySet()) {
            fail(id, "disconnected");
        }
    }

    private static void fail(int id, String code) {
        Pending p = pending.remove(id);
        if (p != null) {
            p.callback().failure(FAILURE, code);
        }
    }
}

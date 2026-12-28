package land.webgui;

import land.webgui.server.WebviewServerConfig;
import land.webgui.server.WebviewServerEvents;
import land.webgui.server.WebviewSignedToken;
import land.webgui.server.WebviewUrlBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class WebviewNetworking {
    public static final int PROTOCOL_VERSION = land.webgui.protocol.Protocol.VERSION;
    public static final int MODE_GUI = land.webgui.protocol.Protocol.MODE_GUI;
    public static final int MODE_APP = land.webgui.protocol.Protocol.MODE_APP;
    public static final int MAX_URL_LENGTH = land.webgui.protocol.Protocol.MAX_URL_LENGTH;

    /** What the far end of a connection turned out to be. */
    public enum ClientKind {
        /** Speaks this protocol: the handshake channel is registered. */
        CURRENT,
        /** Has WebGUI, but an older build without the handshake channel. */
        OUTDATED,
        /** No WebGUI at all — a vanilla client, or one that simply does not have it. */
        ABSENT,
    }

    private WebviewNetworking() {}

    public static void registerPayloadTypes() {
        var toClient = PayloadTypeRegistry.playS2C();
        var toServer = PayloadTypeRegistry.playC2S();
        toClient.register(WebviewPayloads.OpenWebS2CPayload.TYPE, WebviewPayloads.OpenWebS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewEmitS2CPayload.TYPE, WebviewPayloads.WebviewEmitS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewEntityContextS2CPayload.TYPE, WebviewPayloads.WebviewEntityContextS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewTrustedOriginsS2CPayload.TYPE, WebviewPayloads.WebviewTrustedOriginsS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewHideDeathScreenS2CPayload.TYPE, WebviewPayloads.WebviewHideDeathScreenS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewHelloS2CPayload.TYPE, WebviewPayloads.WebviewHelloS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewAssetManifestS2CPayload.TYPE, WebviewPayloads.WebviewAssetManifestS2CPayload.STREAM_CODEC);
        toClient.register(WebviewPayloads.WebviewAssetChunkS2CPayload.TYPE, WebviewPayloads.WebviewAssetChunkS2CPayload.STREAM_CODEC);
        toServer.register(WebviewPayloads.WebviewPageEventC2SPayload.TYPE, WebviewPayloads.WebviewPageEventC2SPayload.STREAM_CODEC);
        toServer.register(WebviewPayloads.WebviewAssetRequestC2SPayload.TYPE, WebviewPayloads.WebviewAssetRequestC2SPayload.STREAM_CODEC);
        // Answered by the Paper plugin only: the mod's own server registers no receiver, so a
        // client there cannot send it and refuses the call at once.
        toClient.register(WebviewPayloads.WebviewRpcResultS2CPayload.TYPE, WebviewPayloads.WebviewRpcResultS2CPayload.STREAM_CODEC);
        toServer.register(WebviewPayloads.WebviewRpcRequestC2SPayload.TYPE, WebviewPayloads.WebviewRpcRequestC2SPayload.STREAM_CODEC);
        // Sent by the Paper plugin only, as well.
        toClient.register(WebviewPayloads.WebviewDisabledVanillaKeysS2CPayload.TYPE, WebviewPayloads.WebviewDisabledVanillaKeysS2CPayload.STREAM_CODEC);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewPageEventC2SPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            String channel = payload.channel();
            String json    = payload.jsonPayload();
            // Checked here, off the server thread: scheduling first would put the flood on
            // the tick loop, which is the thing being protected.
            if (player == null || !land.webgui.server.WebviewRateLimiter.allowPageEvent(player.getUUID(), player.getName().getString())) {
                return;
            }
            context.server().execute(() ->
                    WebviewServerEvents.PAGE_EVENT.invoker().onPageEvent(player, channel, json));
        });

        ServerPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewAssetRequestC2SPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (player == null) {
                return;
            }
            // Reading and slicing a file has no business on the tick loop, and the
            // budget check inside is what keeps this from being a way to stall it.
            serveAsset(player, payload.path());
        });
    }

    public static void openGui(ServerPlayer player, String url) {
        clearEntityContext(player);
        ServerPlayNetworking.send(player, new WebviewPayloads.OpenWebS2CPayload(PROTOCOL_VERSION, MODE_GUI, withPlayerToken(player, url)));
    }

    /** The app page, opened once on the client and kept; empty closes it. */
    public static void openApp(ServerPlayer player, String url) {
        String signed = url.isEmpty() ? "" : withPlayerToken(player, url);
        ServerPlayNetworking.send(player, new WebviewPayloads.OpenWebS2CPayload(PROTOCOL_VERSION, MODE_APP, signed));
    }

    public static void openGuiWithContext(ServerPlayer player, String url, String contextJson) {
        ServerPlayNetworking.send(player, new WebviewPayloads.OpenWebS2CPayload(PROTOCOL_VERSION, MODE_GUI, withPlayerToken(player, url)));
        // The context goes out after the open, not before it. A page still loading
        // clears the client's push cache, and the context (the entity, block or item the page
        // was opened from) lives in that cache. Packets on one connection keep their order, so this arrives after.
        sendEntityContext(player, contextJson);
    }

    public static void sendEntityContext(ServerPlayer player, String entityJson) {
        ServerPlayNetworking.send(player, new WebviewPayloads.WebviewEntityContextS2CPayload(entityJson));
    }

    public static void clearEntityContext(ServerPlayer player) {
        sendEntityContext(player, "null");
    }

    public static void emitToPage(ServerPlayer player, String eventName, String jsonPayload) {
        String name = sanitizeStr(eventName, WebviewPayloads.MAX_EVENT_NAME_LENGTH);
        String data = (jsonPayload == null || jsonPayload.isBlank()) ? "null" : sanitizeStr(jsonPayload, WebviewPayloads.MAX_EVENT_DATA_LENGTH);
        ServerPlayNetworking.send(player, new WebviewPayloads.WebviewEmitS2CPayload(name, data));
    }

    /** Whether the app page stands in for the vanilla death screen. */
    public static void sendHideDeathScreen(ServerPlayer player, boolean hide) {
        ServerPlayNetworking.send(player, new WebviewPayloads.WebviewHideDeathScreenS2CPayload(hide));
    }

    /**
     * Tells the client which WebGUI the server runs. Silently skipped for a client that
     * has no such channel — that case is reported to the player as text instead.
     */
    public static void sendHello(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, WebviewPayloads.WebviewHelloS2CPayload.TYPE)) {
            return;
        }
        ServerPlayNetworking.send(player, new WebviewPayloads.WebviewHelloS2CPayload(PROTOCOL_VERSION, WebGUIVersion.current()));
    }

    /** Whether the player's client has WebGUI, and whether it is new enough to talk to us. */
    public static ClientKind clientKind(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, WebviewPayloads.WebviewHelloS2CPayload.TYPE)) {
            return ClientKind.CURRENT;
        }
        // No handshake channel but the original one is there: WebGUI, just an older build.
        return ServerPlayNetworking.canSend(player, WebviewPayloads.OpenWebS2CPayload.TYPE)
                ? ClientKind.OUTDATED
                : ClientKind.ABSENT;
    }

    /** Tells the client which pages this server ships. Skipped when it ships none. */
    public static void sendAssetManifest(ServerPlayer player) {
        if (!land.webgui.server.WebviewAssets.enabled()
                || !ServerPlayNetworking.canSend(player, WebviewPayloads.WebviewAssetManifestS2CPayload.TYPE)) {
            return;
        }
        land.webgui.protocol.AssetStore store = land.webgui.server.WebviewAssets.store();
        ServerPlayNetworking.send(player,
                new WebviewPayloads.WebviewAssetManifestS2CPayload(store.revision(), store.toManifest()));
    }

    /**
     * Answers one asset request, in slices.
     *
     * Always answers, even with nothing: the client has a browser request parked on this,
     * and a page that hangs forever is far worse to diagnose than one that reports a
     * missing file.
     */
    public static void serveAsset(ServerPlayer player, String requested) {
        String path = land.webgui.protocol.AssetStore.normalizeRequest(requested);
        java.util.List<byte[]> chunks = land.webgui.server.WebviewAssets.chunksFor(
                player.getUUID(), player.getName().getString(), path);

        if (chunks.isEmpty()) {
            sendAssetChunk(player, path, 0, 0, new byte[0]);
            return;
        }
        for (int i = 0; i < chunks.size(); i++) {
            sendAssetChunk(player, path, i, chunks.size(), chunks.get(i));
        }
    }

    private static void sendAssetChunk(ServerPlayer player, String path, int index, int count, byte[] bytes) {
        ServerPlayNetworking.send(player, new WebviewPayloads.WebviewAssetChunkS2CPayload(path, index, count, bytes));
    }

    /**
     * Sends a player every client-side copy of a server setting.
     *
     * One place, called both when a player joins and when {@code /webgui reload} runs.
     * These values live on the client once pushed, and each one the reload path forgot to
     * re-send was a setting that silently did not apply until the player reconnected —
     * which is how an edited page kept showing its old self.
     */
    public static void sendConfigSnapshot(ServerPlayer player) {
        sendTrustedOrigins(player, WebviewServerConfig.trustedCommandOriginsJoined());
        // Before any page URL: a page pointed at webgui:/ cannot resolve anything until
        // the client knows what the server ships.
        sendAssetManifest(player);
        // Pushed ahead of the death itself: the client has to know whether to suppress
        // the vanilla screen the instant it is opened.
        sendHideDeathScreen(player, WebviewServerConfig.hideDeathScreen());
        // Empty included, so clearing appUrl reaches a player who was given one.
        openApp(player, WebviewServerConfig.appUrl());
        // The screens in the world, from scratch: on join, and after a reload.
        land.webgui.server.WorldScreenStore.sync(player);
    }

    public static void sendTrustedOrigins(ServerPlayer player, String origins) {
        String o = origins == null ? "" : origins;
        ServerPlayNetworking.send(player, new WebviewPayloads.WebviewTrustedOriginsS2CPayload(o));
    }

    /** A page address as one player is sent it: placeholders filled in and their token added. */
    public static String withPlayerToken(ServerPlayer player, String url) {
        url = land.webgui.server.WebviewPlaceholderApi.expandUrl(player, url);
        if (!WebviewServerConfig.enableTokens()) {
            return sanitizeUrl(url);
        }
        String token = WebviewSignedToken.create(player);
        if (token.isEmpty()) {
            return sanitizeUrl(url);
        }
        String withParam = WebviewUrlBuilder.appendQueryParam(url == null ? "" : url, WebviewServerConfig.queryParamName(), token);
        return sanitizeUrl(withParam);
    }

    private static String sanitizeUrl(String url) {
        if (url == null) {
            return "";
        }
        if (url.length() > MAX_URL_LENGTH) {
            return url.substring(0, MAX_URL_LENGTH);
        }
        return url;
    }

    private static String sanitizeStr(String s, int maxLen) {
        if (s == null) return "";
        return s.length() > maxLen ? s.substring(0, maxLen) : s;
    }
}

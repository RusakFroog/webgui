package land.webgui;

import land.webgui.protocol.Protocol;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class WebviewPayloads {
    private WebviewPayloads() {}

    public static final int MAX_EVENT_NAME_LENGTH = Protocol.MAX_EVENT_NAME_LENGTH;
    public static final int MAX_EVENT_DATA_LENGTH = Protocol.MAX_EVENT_DATA_LENGTH;
    public static final int MAX_VERSION_LENGTH = Protocol.MAX_VERSION_LENGTH;
    /** One asset path. Longer than any sane bundle nests, short enough to bound the manifest. */
    public static final int MAX_ASSET_PATH_LENGTH = Protocol.MAX_ASSET_PATH_LENGTH;
    /** The whole file list, sent once per join. Half of a custom payload's 1 MiB ceiling. */
    public static final int MAX_MANIFEST_LENGTH = Protocol.MAX_MANIFEST_LENGTH;
    /**
     * Bytes per asset chunk.
     *
     * Well under the ceiling on either direction, and small enough that one player's
     * download does not sit in front of everyone else's gameplay packets.
     */
    public static final int ASSET_CHUNK_BYTES = Protocol.ASSET_CHUNK_BYTES;

    // Channel identifiers
    public static final Identifier OPEN_WEB_CHANNEL       = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.OPEN_WEB.path());
    public static final Identifier EMIT_TO_PAGE_CHANNEL   = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.EMIT_TO_PAGE.path());
    public static final Identifier PAGE_EVENT_CHANNEL     = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.PAGE_EVENT.path());
    public static final Identifier ENTITY_CONTEXT_CHANNEL = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.ENTITY_CONTEXT.path());
    public static final Identifier TRUSTED_ORIGINS_CHANNEL = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.TRUSTED_ORIGINS.path());
    public static final Identifier HIDE_DEATH_SCREEN_CHANNEL = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.HIDE_DEATH_SCREEN.path());
    public static final Identifier HELLO_CHANNEL          = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.HELLO.path());
    public static final Identifier ASSET_MANIFEST_CHANNEL = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.ASSET_MANIFEST.path());
    public static final Identifier ASSET_REQUEST_CHANNEL  = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.ASSET_REQUEST.path());
    public static final Identifier ASSET_CHUNK_CHANNEL    = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.ASSET_CHUNK.path());
    public static final Identifier RPC_REQUEST_CHANNEL    = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.RPC_REQUEST.path());
    public static final Identifier RPC_RESULT_CHANNEL     = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.RPC_RESULT.path());
    public static final Identifier DISABLED_VANILLA_KEYS_CHANNEL  = Identifier.fromNamespaceAndPath(WebGUIMod.MOD_ID, Protocol.Channel.DISABLED_VANILLA_KEYS.path());

    // S2C: server emits a named event to the page.
    public record WebviewEmitS2CPayload(String eventName, String jsonPayload) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewEmitS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(EMIT_TO_PAGE_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewEmitS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_EVENT_NAME_LENGTH), WebviewEmitS2CPayload::eventName,
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH), WebviewEmitS2CPayload::jsonPayload,
                        WebviewEmitS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // C2S: page sends a named event to the server.
    public record WebviewPageEventC2SPayload(String channel, String jsonPayload) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewPageEventC2SPayload> TYPE =
                new CustomPacketPayload.Type<>(PAGE_EVENT_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewPageEventC2SPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_EVENT_NAME_LENGTH), WebviewPageEventC2SPayload::channel,
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH), WebviewPageEventC2SPayload::jsonPayload,
                        WebviewPageEventC2SPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // displayMode: 0 = a route of the app page, 1 = the app page itself
    public record OpenWebS2CPayload(int protocolVersion, int displayMode, String url) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<OpenWebS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(OPEN_WEB_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenWebS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, OpenWebS2CPayload::protocolVersion,
                        ByteBufCodecs.VAR_INT, OpenWebS2CPayload::displayMode,
                        ByteBufCodecs.stringUtf8(WebviewNetworking.MAX_URL_LENGTH), OpenWebS2CPayload::url,
                        OpenWebS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: sets (or clears) the entity context for the currently open GUI.
    public record WebviewEntityContextS2CPayload(String entityJson) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewEntityContextS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(ENTITY_CONTEXT_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewEntityContextS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH),
                        WebviewEntityContextS2CPayload::entityJson,
                        WebviewEntityContextS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: whether the app page stands in for the vanilla death screen. Sent on join and on
    // config reload, so the client already knows before anyone dies; deciding that at death
    // time would race the vanilla death packet.
    public record WebviewHideDeathScreenS2CPayload(boolean hide) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewHideDeathScreenS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(HIDE_DEATH_SCREEN_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewHideDeathScreenS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, WebviewHideDeathScreenS2CPayload::hide,
                        WebviewHideDeathScreenS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: what the server is running, sent the moment a player joins. The client cannot
    // otherwise tell a server that speaks an older WebGUI protocol from one that speaks
    // none at all: Fabric lets the player in and silently drops every packet. This says plainly who is running what.
    public record WebviewHelloS2CPayload(int protocolVersion, String modVersion) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewHelloS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(HELLO_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewHelloS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, WebviewHelloS2CPayload::protocolVersion,
                        ByteBufCodecs.stringUtf8(MAX_VERSION_LENGTH), WebviewHelloS2CPayload::modVersion,
                        WebviewHelloS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: the list of pages this server ships, sent on join and after a reload. Paths
    // with hashes rather than content: a client that already holds a file from an earlier
    // session asks for nothing, and the same hash can be cached forever because changing
    // the file changes the name.
    public record WebviewAssetManifestS2CPayload(String revision, String manifest) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewAssetManifestS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(ASSET_MANIFEST_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewAssetManifestS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_VERSION_LENGTH), WebviewAssetManifestS2CPayload::revision,
                        ByteBufCodecs.stringUtf8(MAX_MANIFEST_LENGTH), WebviewAssetManifestS2CPayload::manifest,
                        WebviewAssetManifestS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // C2S: the client wants one file from the manifest.
    public record WebviewAssetRequestC2SPayload(String path) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewAssetRequestC2SPayload> TYPE =
                new CustomPacketPayload.Type<>(ASSET_REQUEST_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewAssetRequestC2SPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_ASSET_PATH_LENGTH), WebviewAssetRequestC2SPayload::path,
                        WebviewAssetRequestC2SPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: one slice of a requested file. A chunkCount of zero means the server has no
    // such file - the client is waiting on a browser request and needs an answer either
    // way, or the page hangs.
    public record WebviewAssetChunkS2CPayload(String path, int chunkIndex, int chunkCount, byte[] bytes)
            implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewAssetChunkS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(ASSET_CHUNK_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewAssetChunkS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_ASSET_PATH_LENGTH), WebviewAssetChunkS2CPayload::path,
                        ByteBufCodecs.VAR_INT, WebviewAssetChunkS2CPayload::chunkIndex,
                        ByteBufCodecs.VAR_INT, WebviewAssetChunkS2CPayload::chunkCount,
                        ByteBufCodecs.byteArray(ASSET_CHUNK_BYTES), WebviewAssetChunkS2CPayload::bytes,
                        WebviewAssetChunkS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // C2S: a page calls a method of the server. The id is the client's own and comes back
    // with the answer; json is the arguments.
    public record WebviewRpcRequestC2SPayload(int requestId, String method, String json) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewRpcRequestC2SPayload> TYPE =
                new CustomPacketPayload.Type<>(RPC_REQUEST_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewRpcRequestC2SPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, WebviewRpcRequestC2SPayload::requestId,
                        ByteBufCodecs.stringUtf8(MAX_EVENT_NAME_LENGTH), WebviewRpcRequestC2SPayload::method,
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH), WebviewRpcRequestC2SPayload::json,
                        WebviewRpcRequestC2SPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: the answer to one request. ok: json is the result; otherwise an error code.
    public record WebviewRpcResultS2CPayload(int requestId, boolean ok, String json) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewRpcResultS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(RPC_RESULT_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewRpcResultS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, WebviewRpcResultS2CPayload::requestId,
                        ByteBufCodecs.BOOL, WebviewRpcResultS2CPayload::ok,
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH), WebviewRpcResultS2CPayload::json,
                        WebviewRpcResultS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: newline-joined names of the key mappings that do nothing on this server.
    public record WebviewDisabledVanillaKeysS2CPayload(String keys) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewDisabledVanillaKeysS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(DISABLED_VANILLA_KEYS_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewDisabledVanillaKeysS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH), WebviewDisabledVanillaKeysS2CPayload::keys,
                        WebviewDisabledVanillaKeysS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    // S2C: newline-joined origins whose pages may run commands as the player.
    public record WebviewTrustedOriginsS2CPayload(String origins) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<WebviewTrustedOriginsS2CPayload> TYPE =
                new CustomPacketPayload.Type<>(TRUSTED_ORIGINS_CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, WebviewTrustedOriginsS2CPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.stringUtf8(MAX_EVENT_DATA_LENGTH),
                        WebviewTrustedOriginsS2CPayload::origins,
                        WebviewTrustedOriginsS2CPayload::new);
        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}

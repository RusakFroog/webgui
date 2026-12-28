package land.webgui.protocol;

import static land.webgui.protocol.Protocol.ASSET_CHUNK_BYTES;
import static land.webgui.protocol.Protocol.MAX_ASSET_PATH_LENGTH;
import static land.webgui.protocol.Protocol.MAX_EVENT_DATA_LENGTH;
import static land.webgui.protocol.Protocol.MAX_EVENT_NAME_LENGTH;
import static land.webgui.protocol.Protocol.MAX_MANIFEST_LENGTH;
import static land.webgui.protocol.Protocol.MAX_URL_LENGTH;
import static land.webgui.protocol.Protocol.MAX_VERSION_LENGTH;

/**
 * Every payload of the protocol, with the exact byte layout it travels in.
 *
 * <p>The layouts are the ones the mod has always sent, so a client of any 2.x version reads what
 * either server side writes. Each record encodes itself and decodes from the bytes of one
 * plugin message; decoding refuses anything malformed or with bytes left over.
 */
public final class Payloads {

    private Payloads() {
    }

    /** S2C on {@link Protocol.Channel#HELLO}: what the server runs. */
    public record Hello(int protocolVersion, String modVersion) {
        public byte[] encode() {
            return new Wire.Writer().varInt(protocolVersion).string(modVersion, MAX_VERSION_LENGTH).bytes();
        }

        public static Hello decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            Hello p = new Hello(r.varInt(), r.string(MAX_VERSION_LENGTH));
            r.end();
            return p;
        }
    }

    /** S2C on {@link Protocol.Channel#OPEN_WEB}: {@code url} as {@link Protocol#MODE_APP} or {@link Protocol#MODE_GUI}. */
    public record OpenWeb(int protocolVersion, int mode, String url) {
        public byte[] encode() {
            return new Wire.Writer().varInt(protocolVersion).varInt(mode).string(url, MAX_URL_LENGTH).bytes();
        }

        public static OpenWeb decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            OpenWeb p = new OpenWeb(r.varInt(), r.varInt(), r.string(MAX_URL_LENGTH));
            r.end();
            return p;
        }
    }

    /** S2C on {@link Protocol.Channel#EMIT_TO_PAGE}: a named event, with JSON data, for the open page. */
    public record EmitToPage(String eventName, String json) {
        public byte[] encode() {
            return new Wire.Writer().string(eventName, MAX_EVENT_NAME_LENGTH).string(json, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static EmitToPage decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            EmitToPage p = new EmitToPage(r.string(MAX_EVENT_NAME_LENGTH), r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /** C2S on {@link Protocol.Channel#PAGE_EVENT}: a page's {@code emitServer}, by channel, with JSON data. */
    public record PageEvent(String channel, String json) {
        public byte[] encode() {
            return new Wire.Writer().string(channel, MAX_EVENT_NAME_LENGTH).string(json, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static PageEvent decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            PageEvent p = new PageEvent(r.string(MAX_EVENT_NAME_LENGTH), r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /**
     * C2S on {@link Protocol.Channel#RPC_REQUEST}: a page's {@code callServerRpc}. {@code requestId}
     * is the client's own, echoed in the {@link RpcResult}; {@code json} is the arguments.
     */
    public record RpcRequest(int requestId, String method, String json) {
        public byte[] encode() {
            return new Wire.Writer().varInt(requestId).string(method, MAX_EVENT_NAME_LENGTH)
                    .string(json, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static RpcRequest decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            RpcRequest p = new RpcRequest(r.varInt(), r.string(MAX_EVENT_NAME_LENGTH), r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /**
     * S2C on {@link Protocol.Channel#RPC_RESULT}: the answer to one {@link RpcRequest}. When
     * {@code ok}, {@code json} is the result as JSON; otherwise it is a short error code a page can
     * switch on. {@code ok} is one byte, a boolean to the mod.
     */
    public record RpcResult(int requestId, boolean ok, String json) {
        public byte[] encode() {
            return new Wire.Writer().varInt(requestId).varInt(ok ? 1 : 0).string(json, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static RpcResult decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            RpcResult p = new RpcResult(r.varInt(), r.varInt() != 0, r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /** S2C on {@link Protocol.Channel#ENTITY_CONTEXT}: the entity a bound GUI was opened from, as JSON. */
    public record EntityContext(String json) {
        public byte[] encode() {
            return new Wire.Writer().string(json, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static EntityContext decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            EntityContext p = new EntityContext(r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /** S2C on {@link Protocol.Channel#TRUSTED_ORIGINS}: newline-joined origins. */
    public record TrustedOrigins(String origins) {
        public byte[] encode() {
            return new Wire.Writer().string(origins, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static TrustedOrigins decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            TrustedOrigins p = new TrustedOrigins(r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /**
     * S2C on {@link Protocol.Channel#HIDE_DEATH_SCREEN}: whether the app page stands in for the
     * vanilla death screen. Sent on join, so the client knows before anyone dies. One byte, a
     * boolean to the mod.
     */
    public record HideDeathScreen(boolean hide) {
        public byte[] encode() {
            return new Wire.Writer().varInt(hide ? 1 : 0).bytes();
        }

        public static HideDeathScreen decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            HideDeathScreen p = new HideDeathScreen(r.varInt() != 0);
            r.end();
            return p;
        }
    }

    /**
     * S2C on {@link Protocol.Channel#DISABLED_VANILLA_KEYS}: newline-joined names of the key mappings that
     * do nothing, {@code key.inventory} say. The whole list each time; empty gives them all back.
     */
    public record DisabledVanillaKeys(String keys) {
        public byte[] encode() {
            return new Wire.Writer().string(keys, MAX_EVENT_DATA_LENGTH).bytes();
        }

        public static DisabledVanillaKeys decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            DisabledVanillaKeys p = new DisabledVanillaKeys(r.string(MAX_EVENT_DATA_LENGTH));
            r.end();
            return p;
        }
    }

    /** S2C on {@link Protocol.Channel#ASSET_MANIFEST}: the hosted pages, by path and hash. */
    public record AssetManifest(String revision, String manifest) {
        public byte[] encode() {
            return new Wire.Writer().string(revision, MAX_VERSION_LENGTH).string(manifest, MAX_MANIFEST_LENGTH).bytes();
        }

        public static AssetManifest decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            AssetManifest p = new AssetManifest(r.string(MAX_VERSION_LENGTH), r.string(MAX_MANIFEST_LENGTH));
            r.end();
            return p;
        }
    }

    /** C2S on {@link Protocol.Channel#ASSET_REQUEST}: one file from the manifest. */
    public record AssetRequest(String path) {
        public byte[] encode() {
            return new Wire.Writer().string(path, MAX_ASSET_PATH_LENGTH).bytes();
        }

        public static AssetRequest decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            AssetRequest p = new AssetRequest(r.string(MAX_ASSET_PATH_LENGTH));
            r.end();
            return p;
        }
    }

    /**
     * S2C on {@link Protocol.Channel#ASSET_CHUNK}: one slice of a requested file. A
     * {@code chunkCount} of zero means there is no such file; the client still needs an answer,
     * or the page waiting on it hangs.
     */
    public record AssetChunk(String path, int chunkIndex, int chunkCount, byte[] bytes) {
        public byte[] encode() {
            return new Wire.Writer().string(path, MAX_ASSET_PATH_LENGTH).varInt(chunkIndex).varInt(chunkCount)
                    .byteArray(bytes, ASSET_CHUNK_BYTES).bytes();
        }

        public static AssetChunk decode(byte[] data) {
            Wire.Reader r = new Wire.Reader(data);
            AssetChunk p = new AssetChunk(r.string(MAX_ASSET_PATH_LENGTH), r.varInt(), r.varInt(),
                    r.byteArray(ASSET_CHUNK_BYTES));
            r.end();
            return p;
        }
    }
}

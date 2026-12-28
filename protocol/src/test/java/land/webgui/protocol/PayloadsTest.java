package land.webgui.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * The layouts, pinned byte for byte. The mod's own tests compare its codecs with these on every
 * Minecraft target; this pins them where no game is on the classpath, for the plugin.
 */
class PayloadsTest {

    @Test
    void openWebLayout() {
        byte[] bytes = new Payloads.OpenWeb(1, Protocol.MODE_APP, "https://a.b/").encode();
        byte[] url = "https://a.b/".getBytes(StandardCharsets.UTF_8);
        byte[] expected = new byte[3 + url.length];
        expected[0] = 1;            // protocol version
        expected[1] = 1;            // the app page
        expected[2] = (byte) url.length;
        System.arraycopy(url, 0, expected, 3, url.length);
        assertArrayEquals(expected, bytes);
    }

    @Test
    void helloLayout() {
        assertArrayEquals(new byte[] {1, 3, 'a', 'b', 'c'}, new Payloads.Hello(1, "abc").encode());
    }

    @Test
    void assetChunkLayout() {
        byte[] bytes = new Payloads.AssetChunk("a", 300, 2, new byte[] {9, 8}).encode();
        // "a", VarInt 300 = AC 02, VarInt 2, then length 2 and the bytes.
        assertArrayEquals(new byte[] {1, 'a', (byte) 0xAC, 0x02, 2, 2, 9, 8}, bytes);
    }

    @Test
    void rpcLayout() {
        // VarInt 300 = AC 02, then "m" and "1".
        assertArrayEquals(new byte[] {(byte) 0xAC, 0x02, 1, 'm', 1, '1'}, new Payloads.RpcRequest(300, "m", "1").encode());
        // VarInt 5, ok as one byte, then "x".
        assertArrayEquals(new byte[] {5, 1, 1, 'x'}, new Payloads.RpcResult(5, true, "x").encode());
        assertArrayEquals(new byte[] {5, 0, 1, 'x'}, new Payloads.RpcResult(5, false, "x").encode());
    }

    @Test
    void everyPayloadRoundTrips() {
        String text = "Привет — 🌍 \"x\"";
        assertEquals(new Payloads.Hello(1, "2.3.0+paper"), Payloads.Hello.decode(new Payloads.Hello(1, "2.3.0+paper").encode()));
        assertEquals(new Payloads.OpenWeb(1, 0, text), Payloads.OpenWeb.decode(new Payloads.OpenWeb(1, 0, text).encode()));
        assertEquals(new Payloads.EmitToPage("e", text), Payloads.EmitToPage.decode(new Payloads.EmitToPage("e", text).encode()));
        assertEquals(new Payloads.PageEvent("c", text), Payloads.PageEvent.decode(new Payloads.PageEvent("c", text).encode()));
        assertEquals(new Payloads.EntityContext(text), Payloads.EntityContext.decode(new Payloads.EntityContext(text).encode()));
        assertEquals(new Payloads.TrustedOrigins("a\nb"), Payloads.TrustedOrigins.decode(new Payloads.TrustedOrigins("a\nb").encode()));
        assertEquals(new Payloads.DisabledVanillaKeys("a\nb"), Payloads.DisabledVanillaKeys.decode(new Payloads.DisabledVanillaKeys("a\nb").encode()));
        assertEquals(new Payloads.HideDeathScreen(true), Payloads.HideDeathScreen.decode(new Payloads.HideDeathScreen(true).encode()));
        assertEquals(new Payloads.HideDeathScreen(false), Payloads.HideDeathScreen.decode(new Payloads.HideDeathScreen(false).encode()));
        assertEquals(new Payloads.AssetManifest("r", text), Payloads.AssetManifest.decode(new Payloads.AssetManifest("r", text).encode()));
        assertEquals(new Payloads.AssetRequest(text), Payloads.AssetRequest.decode(new Payloads.AssetRequest(text).encode()));
        assertEquals(new Payloads.RpcRequest(7, "shop.buy", text), Payloads.RpcRequest.decode(new Payloads.RpcRequest(7, "shop.buy", text).encode()));
        assertEquals(new Payloads.RpcResult(7, true, text), Payloads.RpcResult.decode(new Payloads.RpcResult(7, true, text).encode()));
        assertEquals(new Payloads.RpcResult(-1, false, "e"), Payloads.RpcResult.decode(new Payloads.RpcResult(-1, false, "e").encode()));
        Payloads.AssetChunk chunk = Payloads.AssetChunk.decode(new Payloads.AssetChunk("p", 1, 3, new byte[] {1, 2, 3}).encode());
        assertArrayEquals(new byte[] {1, 2, 3}, chunk.bytes());
        assertEquals(3, chunk.chunkCount());
    }

    @Test
    void decodingRefusesLeftoverAndShortData() {
        byte[] ok = new Payloads.PageEvent("c", "{}").encode();
        byte[] longer = new byte[ok.length + 1];
        System.arraycopy(ok, 0, longer, 0, ok.length);
        assertThrows(IllegalArgumentException.class, () -> Payloads.PageEvent.decode(longer));
        byte[] shorter = new byte[ok.length - 1];
        System.arraycopy(ok, 0, shorter, 0, shorter.length);
        assertThrows(IllegalArgumentException.class, () -> Payloads.PageEvent.decode(shorter));
    }

    @Test
    void encodingRefusesWhatAClientWouldDropTheConnectionOver() {
        assertThrows(IllegalArgumentException.class,
                () -> new Payloads.OpenWeb(1, 0, "x".repeat(Protocol.MAX_URL_LENGTH + 1)).encode());
        assertThrows(IllegalArgumentException.class,
                () -> new Payloads.EmitToPage("x".repeat(Protocol.MAX_EVENT_NAME_LENGTH + 1), "{}").encode());
    }

    @Test
    void channelIds() {
        assertEquals("webgui:open_web", Protocol.Channel.OPEN_WEB.id());
        assertEquals("webgui:hide_death_screen", Protocol.Channel.HIDE_DEATH_SCREEN.id());
        assertEquals("webgui:page_event", Protocol.Channel.PAGE_EVENT.id());
        assertEquals("webgui:rpc_request", Protocol.Channel.RPC_REQUEST.id());
        assertEquals("webgui:rpc_result", Protocol.Channel.RPC_RESULT.id());
        assertEquals("webgui:disabled_vanilla_keys", Protocol.Channel.DISABLED_VANILLA_KEYS.id());
        assertEquals(13, Protocol.Channel.values().length);
    }
}

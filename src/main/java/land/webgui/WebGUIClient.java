package land.webgui;

import land.webgui.browser.BrowserBoot;
import land.webgui.browser.WebBrowser;
import net.minecraft.client.Minecraft;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

public final class WebGUIClient
        implements ClientModInitializer
{

    @Override
    public void onInitializeClient() {
        BrowserBoot.start();

        // Attached before the engine is up: they are per-browser, and the first browser
        // cannot exist before this returns.
        WebBrowser.addListener(new WebviewBrowserConsoleLogger());
        WebviewPageLoadHooks.register();
        WebviewDownloadHandler.register();

        // The message router needs a CEF client, which exists only once the engine is up.
        WebBrowser.whenReady(() -> {
            WebviewPageToClientBridge.register();
            WebGUIMod.LOGGER.info("WebGUI bridge ready (console log, page↔game, client data).");
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.OpenWebS2CPayload.TYPE, (payload, context) -> {
            if (payload.protocolVersion() != WebviewNetworking.PROTOCOL_VERSION) {
                return;
            }
            context.client().execute(() -> handleOpenPayload(context.client(), payload.displayMode(), payload.url()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewEmitS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> WebviewClientEmit.dispatch(payload.eventName(), payload.jsonPayload()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewEntityContextS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> WebviewClientBridge.setEntityContext(payload.entityJson()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewTrustedOriginsS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> WebGUITrustedOrigins.set(payload.origins()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewHideDeathScreenS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> WebGUIDeathScreen.setHidden(payload.hide()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewDisabledVanillaKeysS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> GameKeys.set(payload.keys()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewHelloS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> WebGUIHandshake.onHello(payload.protocolVersion(), payload.modVersion()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewAssetManifestS2CPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> onAssetManifest(payload.revision(), payload.manifest()));
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewAssetChunkS2CPayload.TYPE, (payload, context) -> {
            // Straight through, off the render thread: a page pulls dozens of files and
            // every one of them would otherwise queue behind a frame.
            WebGUIAssetCache.onChunk(payload.path(), payload.chunkIndex(), payload.chunkCount(), payload.bytes());
        });

        ClientPlayNetworking.registerGlobalReceiver(WebviewPayloads.WebviewRpcResultS2CPayload.TYPE, (payload, context) ->
                PageRpc.onResult(payload.requestId(), payload.ok(), payload.json()));

        WebGUIClientConfig.load();
        WebGUIKeys.register();
        WebHudOverlay.register();
        land.webgui.screen.WorldScreens.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            WebSession.tick(client);
            WebHudOverlay.tickCursor(client);
            WebGUIKeys.tick(client);
            PageHotkeys.tick(client);
            PageRpc.tick();
            WebviewClientBridge.tick(client);
            land.webgui.screen.WorldScreens.tick(client);
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> WebBrowser.shutdown());

        // Chat for pages. The action bar arrives as a game message too, with overlay set;
        // it is not chat, and a server that animates it would flood the page.
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, receivedAt) -> {
            java.util.UUID id = sender != null ? sender.id() : null;
            String name = sender != null ? sender.name() : null;
            // No profile means a message no player sent, such as /say from the console:
            // system.
            WebviewChatBridge.onMessage(message, id != null ? "chat" : "system", id, name);
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                WebviewChatBridge.onMessage(message, "system", null, null);
            }
        });

        // Leaving a world (disconnect / exit to title) closes the server's page,
        // so it doesn't keep rendering in the background on the main menu.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(WebGUIClient::onLeaveWorld));
    }

    private static void onLeaveWorld() {
        // Before the pages go: their calls are answered while there is still a page to hear it.
        PageRpc.clear();
        WebHudOverlay.reset();
        WebSession.dispose();
        land.webgui.screen.WorldScreens.clear();
        WebGUITrustedOrigins.clear();
        PageHotkeys.clear();
        GameKeys.clear();
        WebGUIDeathScreen.clear();
        WebGUIHandshake.clear();
        WebGUIAssetCache.clear();
        WebGUIAssetServer.invalidateSession();
    }

    private static void handleOpenPayload(Minecraft client, int mode, String url) {
        if (mode == WebviewNetworking.MODE_APP) {
            WebSession.setApp(client, url);
        } else if (mode == WebviewNetworking.MODE_GUI) {
            WebSession.openRoute(client, url);
        }
    }

    /**
     * Takes the list of pages a server ships and gets ready to serve them.
     *
     * The local server starts here rather than at launch: a client that never joins a
     * server using this feature has no reason to be listening on anything.
     */
    private static void onAssetManifest(String revision, String manifest) {
        WebGUIAssetCache.useCacheDir(assetCacheDir());
        // Kept from before the manifest is replaced: a second manifest in one session
        // means the server reloaded, and only a different revision means the files
        // actually moved. Empty is the first manifest of a session, where there is
        // nothing open yet to refresh.
        String previous = WebGUIAssetCache.revision();
        WebGUIAssetCache.setManifest(revision, manifest);
        if (WebGUIAssetCache.isEmpty()) {
            WebGUIAssetServer.invalidateSession();
            return;
        }
        WebGUIAssetServer.ensureStarted();
        // These pages come from the server the player is on, so refusing them the command
        // channel would leave the one place a server fully controls as the one place it
        // cannot use — and unlike a web host, nobody else can put a file there.
        WebGUITrustedOrigins.allowAlso(WebGUIAssetServer.origin());
        if (!previous.isEmpty() && !previous.equals(WebGUIAssetCache.revision())) {
            WebSession.reloadBundledPages();
        }
    }

    /**
     * Where downloaded pages are kept between sessions.
     *
     * Under the game directory rather than the config directory: this is a cache, it can
     * be deleted at any time, and nothing in it is meant to be edited by hand.
     */
    private static java.nio.file.Path assetCacheDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("webgui-cache");
    }

    /**
     * Asks the server for one file.
     *
     * Called from the local page server's thread, so the send is handed to the client
     * thread rather than done here.
     */
    public static void requestAsset(String path) {
        net.minecraft.client.Minecraft.getInstance().execute(() -> sendAssetRequest(path));
    }

    private static void sendAssetRequest(String path) {
        if (ClientPlayNetworking.canSend(WebviewPayloads.WebviewAssetRequestC2SPayload.TYPE)) {
            ClientPlayNetworking.send(new WebviewPayloads.WebviewAssetRequestC2SPayload(path));
        }
    }
}

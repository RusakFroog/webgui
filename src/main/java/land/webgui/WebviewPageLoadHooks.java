package land.webgui;

import land.webgui.browser.WebBrowser;
import net.minecraft.client.Minecraft;

public final class WebviewPageLoadHooks {
    private WebviewPageLoadHooks() {}

    public static void register() {
        // Attached to every browser as it opens, rather than to the engine once: java-cef
        // keeps a single load handler per client and the engine's own is in that slot.
        WebBrowser.addListener(new WebBrowser.Listener() {

            @Override
            public void onLoadStart(WebBrowser browser, String url) {
                // Whatever keys the page that was here registered went with it.
                PageHotkeys.onLoadStart(browser);

                WebBrowser active = WebSession.browser();
                if (active == null || browser != active) return;

                // Here rather than where the browser is created: the protocol needs a
                // browser that exists natively, and the first load is the earliest point
                // where that is certainly true.
                WebGUIDevTools.attachOnce(active);
                WebGUIBrowserTuning.applyOnce(active);

                // A fallback now. The bridge is set up front, to run before each
                // document's own scripts (see WebBrowser.create); this message reaches the
                // renderer only after a small local page has already run its inline
                // scripts, which is why that was needed. It stays for a browser where the
                // up-front setup failed, and it is injected again at load end; the script
                // is idempotent, and a page that replaces its own document would otherwise
                // lose the bridge.
                injectBridgeScript(active);

                // A new document starts without the input and with every vanilla element shown;
                // it asks for what it needs once its scripts run.
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> WebSession.pageGone(mc, active));
            }

            @Override
            public void onLoadEnd(WebBrowser browser, String url, int httpStatusCode) {
                WebBrowser active = WebSession.browser();
                if (active == null || browser != active) return;

                injectBridgeScript(active);

                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> {
                    WebviewClientBridge.pushAfterDocumentLoad(mc);
                    WebHudOverlay.onPageLoaded(active);
                });
            }

            @Override
            public void onLoadFailed(WebBrowser browser, String failedUrl, int errorCode,
                                     String errorText) {
                WebBrowser active = WebSession.browser();
                if (active == null || browser != active) return;

                WebGUIMod.LOGGER.warn("webgui: the server's page failed to load ({}): {}", errorText, failedUrl);
                Minecraft.getInstance().execute(() -> WebHudOverlay.onPageLoaded(active));
            }

            @Override
            public void onRendererGone(WebBrowser browser, String reason) {
                WebBrowser active = WebSession.browser();
                if (active == null || browser != active) return;

                WebGUIMod.LOGGER.error("webgui: the server's page crashed ({})", reason);
                PageHotkeys.onLoadStart(browser);
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> WebSession.pageGone(mc, active));
            }
        });
    }

    private static void injectBridgeScript(WebBrowser browser) {
        try {
            String url = browser.getURL();
            browser.executeJavaScript(WebviewScriptInject.bridgeSetup(WebGUIAssetServer.base()), url != null ? url : "", 0);
        } catch (Throwable t) {
            WebGUIMod.LOGGER.debug("webgui bridge inject: {}", t.toString());
        }
    }
}

package land.webgui;

import land.webgui.server.WebviewServerConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WebGUIMod implements ModInitializer {
    public static final String MOD_ID = "webgui";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        WebviewNetworking.registerPayloadTypes();
        WebviewNetworking.registerServerReceivers();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            WebviewServerConfig.load();
            EntityBindingStore.load();
            BlockBindingStore.load();
            RuleBindings.load();
            land.webgui.server.WorldScreenStore.load(server);
            land.webgui.server.WebviewAssets.reload();
        });
        EntityInteractionListener.register();
        BlockItemInteractionListener.register();
        WebviewCommands.register();
        WebviewJoinHud.register();
        land.webgui.server.WebviewPlaceholderApi.register();
        land.webgui.server.WorldScreenStore.register();
        LOGGER.info("WebGUI common init (S2C payloads, commands).");
    }
}

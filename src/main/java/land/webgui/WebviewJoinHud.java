package land.webgui;

import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public final class WebviewJoinHud {

    private WebviewJoinHud() {}

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> {
                    if (handler.player != null) {
                        joined(handler.player);
                    }
                });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (handler.player != null) {
                land.webgui.server.WebviewRateLimiter.forget(handler.player.getUUID());
            }
        });
    }

    private static void joined(ServerPlayer player) {
        // First: everything below is pointless for a client that cannot receive it, and
        // this is also where such a client is told so.
        if (!land.webgui.server.WebviewClientCheck.onJoin(player)) {
            return;
        }

        WebviewNetworking.sendConfigSnapshot(player);
    }

}

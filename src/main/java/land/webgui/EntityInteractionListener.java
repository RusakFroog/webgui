package land.webgui;

import land.webgui.server.EntityBinding;
import land.webgui.server.WebviewEntityContext;
import land.webgui.server.WebviewPlaceholders;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;

public final class EntityInteractionListener {
    private EntityInteractionListener() {}

    public static void register() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (world.isClientSide()) return InteractionResult.PASS;

            var opt = EntityBindingStore.get(entity.getUUID());
            if (opt.isEmpty()) return InteractionResult.PASS;

            ServerPlayer sp = (ServerPlayer) player;
            EntityBinding b = opt.get();
            String url = WebviewPlaceholders.resolve(b.urlTemplate(), sp, entity);
            String entityJson = WebviewEntityContext.buildJson(entity);
            WebviewNetworking.openGuiWithContext(sp, url, entityJson);

            return b.cancelInteraction() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
    }
}

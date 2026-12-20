package land.webgui.mixin;

import land.webgui.WebGUIDeathScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Swaps the vanilla death screen for the server's page.
 *
 * Injects into the screen setter rather than the death packet handler, which
 * has moved between versions.
 *
 * Rewrites the argument instead of cancelling and calling setScreen again, to
 * avoid re-entering the method being injected into.
 */
@Mixin(Minecraft.class)
public class DeathScreenMixin {

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen webgui$replaceDeathScreen(Screen screen) {
        return WebGUIDeathScreen.replace(Minecraft.getInstance(), screen);
    }
}

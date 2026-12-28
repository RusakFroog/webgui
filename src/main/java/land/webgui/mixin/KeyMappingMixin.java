package land.webgui.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import land.webgui.GameKeys;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the keys the server switched off, or the page took, from the game; see {@link GameKeys}.
 *
 * <p>Hooked on the mapping rather than on the keyboard, so it holds for whichever key or mouse
 * button the player has bound, and for other mods' mappings too.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {

    @Shadow
    @Final
    private String name;

    @Shadow
    protected InputConstants.Key key;

    @Shadow
    private int clickCount;

    @Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
    private void webgui$notDown(CallbackInfoReturnable<Boolean> cir) {
        if (GameKeys.blocked(name, key)) {
            cir.setReturnValue(false);
        }
    }

    /** Releasing always goes through; a toggled key, sneak say, must not flip while blocked. */
    @Inject(method = "setDown", at = @At("HEAD"), cancellable = true)
    private void webgui$notPressed(boolean down, CallbackInfo ci) {
        if (down && GameKeys.blocked(name, key)) {
            ci.cancel();
        }
    }

    /** The clicks are dropped, not kept: they would all act at once when the key is given back. */
    @Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
    private void webgui$noClick(CallbackInfoReturnable<Boolean> cir) {
        if (GameKeys.blocked(name, key)) {
            clickCount = 0;
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"matches", "matchesMouse"}, at = @At("HEAD"), cancellable = true)
    private void webgui$noMatch(CallbackInfoReturnable<Boolean> cir) {
        if (GameKeys.blockedEvent(name, key)) {
            cir.setReturnValue(false);
        }
    }
}

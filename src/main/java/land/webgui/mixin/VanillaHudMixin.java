package land.webgui.mixin;

import land.webgui.WebVanillaHud;
import land.webgui.WebVanillaHud.Element;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Leaves out the vanilla HUD elements a page draws for itself; see {@link WebVanillaHud}.
 *
 * <p>Each element has a method of its own, cancelled at its head. The boss bars are in
 * {@link BossBarHideMixin}.
 */
@Mixin(net.minecraft.client.gui.Gui.class)
public abstract class VanillaHudMixin {

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void webgui$hideHotbar(CallbackInfo ci) {
        hide(Element.HOTBAR, ci);
    }

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"), cancellable = true)
    private void webgui$hideHealth(CallbackInfo ci) {
        hide(Element.HEALTH, ci);
    }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void webgui$hideEffects(CallbackInfo ci) {
        hide(Element.EFFECTS, ci);
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void webgui$hideCrosshair(CallbackInfo ci) {
        hide(Element.CROSSHAIR, ci);
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void webgui$hideSidebar(CallbackInfo ci) {
        hide(Element.SIDEBAR, ci);
    }

    @Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
    private void webgui$hideTitle(CallbackInfo ci) {
        hide(Element.TITLE, ci);
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void webgui$hideActionBar(CallbackInfo ci) {
        hide(Element.ACTIONBAR, ci);
    }

    @Unique
    private static void hide(Element element, CallbackInfo ci) {
        if (WebVanillaHud.hidden(element)) {
            ci.cancel();
        }
    }
}

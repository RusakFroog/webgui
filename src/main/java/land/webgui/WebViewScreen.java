package land.webgui;

import land.webgui.browser.WebBrowser;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Open while the page has the input: passes the mouse and the keyboard to the player's one
 * browser and draws it in the overlay's place. Closing it is losing focus, nothing more.
 */
public class WebViewScreen extends Screen {

    private boolean started;

    public WebViewScreen() {
        super(Component.translatable("screen.webgui.title"));
    }

    private static WebBrowser browser() {
        return WebSession.browser();
    }

    @Override
    protected void init() {
        super.init();
        WebBrowser browser = browser();
        if (started || browser == null) {
            return;
        }
        started = true;
        WebHudOverlay.onFocused();
        browser.setFocus(true);
    }

    // Here and not in onClose: a screen replaced by another is only ever removed.
    @Override
    public void removed() {
        WebBrowser browser = browser();
        if (browser != null) {
            browser.releaseInput();
        }
        super.removed();
    }

    private boolean isInBrowserBounds(double x, double y) {
        return x >= 0 && y >= 0 && x < this.width && y < this.height;
    }

    private int browserLocalMouseX(double x) {
        return WebHudOverlay.toBrowserLocalX(x, this.minecraft);
    }

    private int browserLocalMouseY(double y) {
        return WebHudOverlay.toBrowserLocalY(y, this.minecraft);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        WebHudOverlay.draw(context);
        // Every frame: the game takes the last request made during one and ignores the rest.
    }

    @Override
    public void renderBackground(GuiGraphics context, int mouseX, int mouseY, float deltaTicks) {
        // no darkening - web fills the entire screen
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        WebBrowser browser = browser();
        if (browser == null || !isInBrowserBounds(click.x(), click.y())) return false;
        browser.sendMousePress(browserLocalMouseX(click.x()), browserLocalMouseY(click.y()), click.button());
        browser.setFocus(true);
        return true;
    }
    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        WebBrowser browser = browser();
        if (browser == null) return false;
        browser.sendMouseRelease(browserLocalMouseX(click.x()), browserLocalMouseY(click.y()), click.button());
        browser.setFocus(true);
        return true;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        WebBrowser browser = browser();
        if (browser != null && isInBrowserBounds(mouseX, mouseY)) {
            browser.sendMouseMove(browserLocalMouseX(mouseX), browserLocalMouseY(mouseY));
        }
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        WebBrowser browser = browser();
        if (browser == null || !isInBrowserBounds(mouseX, mouseY)) {
            return false;
        }
        browser.sendMouseWheel(browserLocalMouseX(mouseX), browserLocalMouseY(mouseY), verticalAmount, 0);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        WebBrowser browser = browser();
        if (super.keyPressed(input)) return true;
        if (browser == null) return false;
        if (input.key() == WebGUIKeys.KEY_F12) {
            WebGUIDevToolsWindow.open(browser);
            return true;
        }
        browser.sendKeyPress(input.key(), input.scancode(), input.modifiers());
        browser.setFocus(true);
        return true;
    }
    @Override
    public boolean keyReleased(KeyEvent input) {
        WebBrowser browser = browser();
        if (super.keyReleased(input)) return true;
        if (browser == null) return false;
        browser.sendKeyRelease(input.key(), input.scancode(), input.modifiers());
        browser.setFocus(true);
        return true;
    }
    @Override
    public boolean charTyped(CharacterEvent input) {
        WebBrowser browser = browser();
        if (super.charTyped(input)) return true;
        if (browser == null || !input.isAllowedChatCharacter()) return false;
        int cp = input.codepoint();
        if (cp <= 0 || cp > 0xFFFF) return false;
        browser.sendKeyTyped((char) cp, input.modifiers());
        browser.setFocus(true);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * Escape is the mod's, so a page that hangs cannot keep the player. Not while they are
     * dead: the page stands in for the death screen, and vanilla does not let go of it either.
     */
    @Override
    public boolean shouldCloseOnEsc() {
        return !WebGUIDeathScreen.playerDead(this.minecraft);
    }
}

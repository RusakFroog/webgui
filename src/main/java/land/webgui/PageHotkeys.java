package land.webgui;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import land.webgui.browser.WebBrowser;
import land.webgui.compat.Mc;
import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Keys the page registers for itself: {@code webgui.registerHotkey({ id, key })}, and the
 * page hears {@code webgui:hotkey} when the key goes down and {@code webgui:hotkeyup} when it
 * comes back up, though it does not have the keyboard.
 *
 * <p>A dispatcher of this mod's own rather than key mappings of the game's: the game builds
 * its list of key mappings once, at start, and a server's keys come and go with its pages.
 * Any key will do, one of the game's included: while the page has it, whatever the game or
 * another mod does on that key does not happen, see {@link GameKeys}. The player can switch
 * page hotkeys off altogether in the mod's settings.
 *
 * <p>Only the player's own page can register, not one on a screen in the world. What it
 * registered is forgotten when it goes to another address or reloads, and when the player
 * leaves the server.
 */
public final class PageHotkeys {
    private static final Gson GSON = new Gson();
    /** More than any page has a use for, few enough that a page cannot make polling costly. */
    private static final int MAX = 32;
    private static final int MAX_ID_LENGTH = 64;

    private record Hotkey(String id, InputConstants.Key key) {}

    // Registered from the browser's thread, polled on the game's: every access holds the lock.
    private static final Map<String, Hotkey> hotkeys = new LinkedHashMap<>();
    private static final Set<String> held = new HashSet<>();
    /** Down since before the last screen closed: not a press until they are let go of. */
    private static final Set<String> waiting = new HashSet<>();
    private static boolean wasListening;
    /** The keys of {@link #hotkeys}, for the game to look at on every key it reads. */
    private static volatile Set<InputConstants.Key> taken = Set.of();
    /** The browser the keys belong to; another one in its place has registered nothing. */
    private static int owner = -1;

    private PageHotkeys() {}

    /**
     * Registers a key for the page; null when it was registered, otherwise why not.
     *
     * @param browserId the native id of the browser asking
     */
    static String register(int browserId, String id, String keySpec) {
        WebBrowser page = WebSession.browser();
        if (page == null || page.nativeId() != browserId) {
            return "only the player's own page can register hotkeys";
        }
        if (!WebGUIClientConfig.pageHotkeys()) return "the player has switched page hotkeys off";
        if (id == null || id.isBlank() || id.length() > MAX_ID_LENGTH) return "bad id";
        InputConstants.Key key = key(keySpec);
        if (key == null) return "unknown key: " + keySpec;
        synchronized (hotkeys) {
            if (owner != browserId) {
                hotkeys.clear();
                held.clear();
                waiting.clear();
                owner = browserId;
            }
            for (Hotkey other : hotkeys.values()) {
                if (!other.id().equals(id) && other.key().equals(key)) return "the key is already registered as " + other.id();
            }
            if (!hotkeys.containsKey(id) && hotkeys.size() >= MAX) return "too many hotkeys";
            hotkeys.put(id, new Hotkey(id, key));
            held.remove(id);
            updateTaken();
        }
        return null;
    }

    static void unregister(int browserId, String id) {
        synchronized (hotkeys) {
            if (owner != browserId || id == null) return;
            hotkeys.remove(id);
            held.remove(id);
            waiting.remove(id);
            updateTaken();
        }
    }

    private static void updateTaken() {
        Set<InputConstants.Key> keys = new HashSet<>();
        for (Hotkey hotkey : hotkeys.values()) keys.add(hotkey.key());
        taken = Set.copyOf(keys);
    }

    /** Whether the page has this key, and the game should leave it alone. */
    static boolean holds(InputConstants.Key key) {
        return taken.contains(key);
    }

    /** Forgets every key: the page closed or was left, or the player left the server. */
    public static void clear() {
        synchronized (hotkeys) {
            hotkeys.clear();
            held.clear();
            waiting.clear();
            taken = Set.of();
            owner = -1;
        }
    }

    /** Called when a browser starts loading a document: a page's keys do not outlive it. */
    static void onLoadStart(WebBrowser browser) {
        synchronized (hotkeys) {
            if (browser != null && browser.nativeId() == owner) clear();
        }
    }

    public static void tick(Minecraft client) {
        WebBrowser page = WebSession.browser();
        synchronized (hotkeys) {
            // Like the game's own keys: nothing while a screen is open, chat and inventory
            // included. A key held when one opens is let go of, so the page is not left
            // thinking it is still down.
            boolean listening = Mc.screen(client) == null && WebGUIClientConfig.pageHotkeys();
            // The key that closed a screen is still down on the first tick without it. Taken
            // for a press, E closing the page's menu would open it again.
            boolean resumed = listening && !wasListening;
            wasListening = listening;
            if (hotkeys.isEmpty()) return;
            if (page == null || page.nativeId() != owner) {
                clear();
                return;
            }
            for (Hotkey hotkey : hotkeys.values()) {
                boolean down = listening && isDown(client, hotkey.key());
                if (!down) {
                    waiting.remove(hotkey.id());
                } else if (resumed) {
                    waiting.add(hotkey.id());
                }
                if (waiting.contains(hotkey.id())) continue;
                if (down && held.add(hotkey.id())) {
                    send(page, "hotkey", hotkey.id());
                } else if (!down && held.remove(hotkey.id())) {
                    send(page, "hotkeyup", hotkey.id());
                }
            }
        }
    }

    private static void send(WebBrowser browser, String event, String id) {
        String detail = "{\"id\":" + GSON.toJson(id) + "}";
        String js = "try{window.dispatchEvent(new CustomEvent('webgui:" + event + "',{detail:" + detail + "}));}catch(e){}";
        try {
            String url = browser.getURL();
            browser.executeJavaScript(js, url != null ? url : "", 0);
        } catch (Throwable t) {
            WebGUIMod.LOGGER.debug("webgui hotkeys: {}", t.toString());
        }
    }

    private static boolean isDown(Minecraft client, InputConstants.Key key) {
        if (key.getType() == InputConstants.Type.MOUSE) return false;
        return InputConstants.isKeyDown(client.getWindow(), key.getValue());
    }

    /**
     * The key a page names, or null when it names none this accepts: a letter, a digit, F1 to
     * F25, the editing and arrow keys by their {@code KeyboardEvent.key} names, or any key but
     * Esc by its {@code KeyboardEvent.code}: {@code KeyJ}, {@code Digit7}, {@code Numpad7},
     * {@code ShiftLeft}, {@code Minus}.
     */
    static InputConstants.Key key(String spec) {
        String name = keyName(spec);
        if (name == null) return null;
        try {
            InputConstants.Key key = InputConstants.getKey(name);
            return key == null || key.equals(InputConstants.UNKNOWN) ? null : key;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The game's name for the key, {@code key.keyboard.j}; null when it is not one accepted. */
    static String keyName(String spec) {
        if (spec == null) return null;
        String s = spec.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("key") && s.length() == 4) s = s.substring(3);
        if (s.startsWith("digit") && s.length() == 6) s = s.substring(5);
        if (s.length() == 1) {
            char c = s.charAt(0);
            return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') ? "key.keyboard." + c : null;
        }
        if (s.startsWith("numpad") && s.length() == 7 && Character.isDigit(s.charAt(6))) {
            return "key.keyboard.keypad." + s.charAt(6);
        }
        if (s.matches("f([1-9]|1[0-9]|2[0-5])")) return "key.keyboard." + s;
        return switch (s) {
            case "tab" -> "key.keyboard.tab";
            case "space", "spacebar" -> "key.keyboard.space";
            case "enter" -> "key.keyboard.enter";
            case "backspace" -> "key.keyboard.backspace";
            case "insert" -> "key.keyboard.insert";
            case "delete" -> "key.keyboard.delete";
            case "home" -> "key.keyboard.home";
            case "end" -> "key.keyboard.end";
            case "pageup" -> "key.keyboard.page.up";
            case "pagedown" -> "key.keyboard.page.down";
            case "arrowup", "up" -> "key.keyboard.up";
            case "arrowdown", "down" -> "key.keyboard.down";
            case "arrowleft", "left" -> "key.keyboard.left";
            case "arrowright", "right" -> "key.keyboard.right";
            case "shiftleft" -> "key.keyboard.left.shift";
            case "shiftright" -> "key.keyboard.right.shift";
            case "controlleft" -> "key.keyboard.left.control";
            case "controlright" -> "key.keyboard.right.control";
            case "altleft" -> "key.keyboard.left.alt";
            case "altright" -> "key.keyboard.right.alt";
            case "metaleft" -> "key.keyboard.left.win";
            case "metaright" -> "key.keyboard.right.win";
            case "contextmenu" -> "key.keyboard.menu";
            case "capslock" -> "key.keyboard.caps.lock";
            case "scrolllock" -> "key.keyboard.scroll.lock";
            case "numlock" -> "key.keyboard.num.lock";
            case "printscreen" -> "key.keyboard.print.screen";
            case "pause" -> "key.keyboard.pause";
            case "backquote" -> "key.keyboard.grave.accent";
            case "minus" -> "key.keyboard.minus";
            case "equal" -> "key.keyboard.equal";
            case "bracketleft" -> "key.keyboard.left.bracket";
            case "bracketright" -> "key.keyboard.right.bracket";
            case "backslash" -> "key.keyboard.backslash";
            case "semicolon" -> "key.keyboard.semicolon";
            case "quote" -> "key.keyboard.apostrophe";
            case "comma" -> "key.keyboard.comma";
            case "period" -> "key.keyboard.period";
            case "slash" -> "key.keyboard.slash";
            case "numpadadd" -> "key.keyboard.keypad.add";
            case "numpadsubtract" -> "key.keyboard.keypad.subtract";
            case "numpadmultiply" -> "key.keyboard.keypad.multiply";
            case "numpaddivide" -> "key.keyboard.keypad.divide";
            case "numpaddecimal" -> "key.keyboard.keypad.decimal";
            case "numpadenter" -> "key.keyboard.keypad.enter";
            case "numpadequal" -> "key.keyboard.keypad.equal";
            default -> null;
        };
    }
}

package land.webgui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The key names a page may register, and the game's names they stand for. */
class PageHotkeysTest {

    @Test
    void lettersAndDigitsInEitherSpelling() {
        assertEquals("key.keyboard.j", PageHotkeys.keyName("J"));
        assertEquals("key.keyboard.j", PageHotkeys.keyName("j"));
        assertEquals("key.keyboard.j", PageHotkeys.keyName("KeyJ"));
        assertEquals("key.keyboard.7", PageHotkeys.keyName("7"));
        assertEquals("key.keyboard.7", PageHotkeys.keyName("Digit7"));
        assertEquals("key.keyboard.keypad.7", PageHotkeys.keyName("Numpad7"));
    }

    @Test
    void functionAndEditingKeys() {
        assertEquals("key.keyboard.f1", PageHotkeys.keyName("F1"));
        assertEquals("key.keyboard.f25", PageHotkeys.keyName("f25"));
        assertEquals("key.keyboard.tab", PageHotkeys.keyName("Tab"));
        assertEquals("key.keyboard.space", PageHotkeys.keyName(" Space "));
        assertEquals("key.keyboard.page.up", PageHotkeys.keyName("PageUp"));
        assertEquals("key.keyboard.left", PageHotkeys.keyName("ArrowLeft"));
    }

    @Test
    void theRestByCode() {
        assertEquals("key.keyboard.left.shift", PageHotkeys.keyName("ShiftLeft"));
        assertEquals("key.keyboard.grave.accent", PageHotkeys.keyName("Backquote"));
        assertEquals("key.keyboard.keypad.add", PageHotkeys.keyName("NumpadAdd"));
        assertEquals("key.keyboard.keypad.enter", PageHotkeys.keyName("NumpadEnter"));
    }

    /** A misspelt name would come back as null from the game, and the page would get no key. */
    @Test
    void theGameKnowsEveryName() {
        for (String code : new String[] {"KeyE", "Digit7", "Numpad7", "F25", "Tab", "Space", "Enter", "Backspace",
                "Insert", "Delete", "Home", "End", "PageUp", "PageDown", "ArrowUp", "ArrowDown", "ArrowLeft",
                "ArrowRight", "ShiftLeft", "ShiftRight", "ControlLeft", "ControlRight", "AltLeft", "AltRight",
                "MetaLeft", "MetaRight", "ContextMenu", "CapsLock", "ScrollLock", "NumLock", "PrintScreen", "Pause",
                "Backquote", "Minus", "Equal", "BracketLeft", "BracketRight", "Backslash", "Semicolon", "Quote",
                "Comma", "Period", "Slash", "NumpadAdd", "NumpadSubtract", "NumpadMultiply", "NumpadDivide",
                "NumpadDecimal", "NumpadEnter", "NumpadEqual"}) {
            assertNotNull(PageHotkeys.key(code), code);
        }
    }

    @Test
    void refusesWhatItDoesNotKnow() {
        assertNull(PageHotkeys.keyName(null));
        assertNull(PageHotkeys.keyName(""));
        assertNull(PageHotkeys.keyName("F26"));
        assertNull(PageHotkeys.keyName("F0"));
        assertNull(PageHotkeys.keyName("Escape"));
        assertNull(PageHotkeys.keyName("Shift"));
        assertNull(PageHotkeys.keyName("Ж"));
        assertNull(PageHotkeys.keyName("key.keyboard.j"));
    }
}

package land.webgui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** The game's own key mapping, with the mod's mixin in it: a switched off key does nothing. */
@Tag("launch")
class KeyMappingLaunchTest {

    private static final InputConstants.Key E = InputConstants.getKey("key.keyboard.e");

    private final KeyMapping inventory = new KeyMapping("key.inventory", E.getValue(), KeyMapping.Category.INVENTORY);

    @AfterEach
    void forget() {
        GameKeys.clear();
    }

    @Test
    void worksWhenNothingIsSwitchedOff() {
        press();
        assertTrue(inventory.isDown());
        assertTrue(inventory.consumeClick());
    }

    @Test
    void doesNothingWhenSwitchedOff() {
        GameKeys.set("key.inventory");
        press();
        assertFalse(inventory.isDown());
        assertFalse(inventory.consumeClick());
    }

    @Test
    void oldPressesDoNotComeBackWithTheKey() {
        GameKeys.set("key.inventory");
        press();
        assertFalse(inventory.consumeClick());
        GameKeys.clear();
        assertFalse(inventory.isDown());
        assertFalse(inventory.consumeClick());
    }

    private static void press() {
        KeyMapping.set(E, true);
        KeyMapping.click(E);
    }
}

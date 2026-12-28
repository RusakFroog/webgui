package land.webgui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Which key mappings the server's list holds back, and when. */
class GameKeysTest {

    private static final InputConstants.Key E = InputConstants.getKey("key.keyboard.e");
    private static final InputConstants.Key J = InputConstants.getKey("key.keyboard.j");

    @AfterEach
    void forget() {
        GameKeys.clear();
    }

    @Test
    void byNameWhicheverKeyItIsOn() {
        GameKeys.set("key.inventory\nkey.drop");
        assertTrue(GameKeys.blocked("key.inventory", E));
        assertTrue(GameKeys.blocked("key.inventory", J));
        assertFalse(GameKeys.blocked("key.jump", E));
    }

    @Test
    void anEmptyListGivesThemBack() {
        GameKeys.set("key.inventory");
        GameKeys.set("");
        assertFalse(GameKeys.blocked("key.inventory", E));
    }

    @Test
    void theInventoryKeyStillClosesAScreen() {
        GameKeys.set("key.inventory\nkey.drop");
        assertTrue(GameKeys.blockedEvent("key.inventory", E, false));
        assertFalse(GameKeys.blockedEvent("key.inventory", E, true));
        assertTrue(GameKeys.blockedEvent("key.drop", J, true));
    }
}

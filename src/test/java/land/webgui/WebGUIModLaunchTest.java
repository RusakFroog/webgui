package land.webgui;

import net.fabricmc.loader.api.FabricLoader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Launch smoke test: boots Minecraft + the mod loader in-process and asserts the
 * WebGUI mod loads and its entrypoint class is reachable.
 *
 * <p>Runs via {@code fabric-loader-junit} in the {@code launchTest} task.
 */
@Tag("launch")
class WebGUIModLaunchTest {

    private static final String MOD_ID = "webgui";

    @Test
    void minecraftBootsWithTheModLoaded() throws Exception {
        assertTrue(FabricLoader.getInstance().isModLoaded(MOD_ID),
                "WebGUI mod ('" + MOD_ID + "') should be loaded after launch");
    }

    @Test
    void modContainerHasExpectedMetadata() throws Exception {
        assertEquals(MOD_ID, FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow().getMetadata().getId());
    }

    @Test
    void mainEntrypointClassIsLoadable() throws Exception {
        Class<?> entry = Class.forName("land.webgui.WebGUIMod");
        assertEquals(MOD_ID, entry.getField("MOD_ID").get(null));
    }
}

package land.webgui.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NpcBindingsTest {

    @Test
    void npcVariablesAndContext() {
        assertEquals("webgui://shop.html?npc=7&n=Bob", NpcBindings.fillNpc("webgui://shop.html?npc={npc_id}&n={npc_name}", 7, "Bob"));
        String json = NpcBindings.contextJson(null, 7, "Bob");
        assertTrue(json.contains("\"npcId\":7") && json.contains("\"npcName\":\"Bob\""), json);
    }
}

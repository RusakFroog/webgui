package land.webgui.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The integrations' settings in server.json, as an operator writes them. */
class IntegrationSettingsTest {

    @TempDir
    Path dir;

    private PaperConfig load(String json) throws Exception {
        Path file = dir.resolve("server.json");
        Files.writeString(file, json, StandardCharsets.UTF_8);
        PaperConfig config = new PaperConfig(file, Logger.getLogger("test"));
        config.load();
        return config;
    }

    @Test
    void integrationDefaults() throws Exception {
        PaperConfig config = load("{\"tokenSecretBase64\": \"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=\"}");
        assertTrue(config.proxyServers().isEmpty());
        assertTrue(config.disabledVanillaKeys().isEmpty());
    }

    @Test
    void disabledVanillaKeysAsWritten() throws Exception {
        PaperConfig config = load("{\"disabledVanillaKeys\": [\" key.inventory \", \"\", \"key.swapOffhand\"]}");
        assertEquals(List.of("key.inventory", "key.swapOffhand"), config.disabledVanillaKeys());
    }

    @Test
    void proxyServersAPageMaySendTo() {
        assertTrue(ProxyRequests.allowed(List.of("lobby", "Survival"), "survival"));
        assertFalse(ProxyRequests.allowed(List.of("lobby"), "survival"));
        assertTrue(ProxyRequests.allowed(List.of("*"), "anything"));
        assertFalse(ProxyRequests.allowed(List.of("*"), " "));
        assertFalse(ProxyRequests.allowed(List.of(), "lobby"));
    }
}

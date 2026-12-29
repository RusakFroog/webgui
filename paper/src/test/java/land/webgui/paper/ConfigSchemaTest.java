package land.webgui.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The schema an editor checks server.json with. */
class ConfigSchemaTest {

    @TempDir
    Path dir;

    private Path file;

    @BeforeEach
    void file() {
        file = dir.resolve("server.json");
    }

    private JsonObject load() throws Exception {
        new PaperConfig(file, Logger.getLogger("test")).load();
        return read(file);
    }

    private static JsonObject read(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void describesEveryField() throws Exception {
        load();
        Set<String> fields = new TreeSet<>();
        for (Field field : PaperConfig.Data.class.getDeclaredFields()) {
            SerializedName name = field.getAnnotation(SerializedName.class);
            fields.add(name == null ? field.getName() : name.value());
        }
        JsonObject properties = read(dir.resolve("server.schema.json")).getAsJsonObject("properties");
        assertEquals(fields, new TreeSet<>(properties.keySet()));
    }

    @Test
    void newFilePointsToIt() throws Exception {
        assertEquals("./server.schema.json", load().get("$schema").getAsString());
    }

    @Test
    void keptWhenTheSecretIsGenerated() throws Exception {
        Files.writeString(file, "{\"$schema\": \"./mine.json\"}", StandardCharsets.UTF_8);
        JsonObject written = load();
        assertEquals("./mine.json", written.get("$schema").getAsString());
        assertFalse(written.get("tokenSecretBase64").getAsString().isEmpty());
    }

    @Test
    void outdatedSchemaIsReplaced() throws Exception {
        Files.writeString(dir.resolve("server.schema.json"), "{}", StandardCharsets.UTF_8);
        load();
        assertTrue(read(dir.resolve("server.schema.json")).has("properties"));
    }
}

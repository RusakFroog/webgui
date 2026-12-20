package land.webgui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Where bindings are kept between restarts: one JSON file each in the mod's config folder.
 *
 * <p>Shared by the entity and the block bindings, which differ in what they are keyed by and
 * in nothing about how they are read and written.
 */
final class BindingFiles {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private BindingFiles() {}

    static Path path(String fileName) {
        return FabricLoader.getInstance().getConfigDir().resolve("webgui").resolve(fileName);
    }

    /** The file's contents, or null when there is no file or it cannot be read. */
    static <T> T read(String fileName, Class<T> type) {
        Path path = path(fileName);
        if (!Files.isRegularFile(path)) return null;
        try {
            return GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), type);
        } catch (IOException | JsonParseException ex) {
            WebGUIMod.LOGGER.error("webgui: failed to load {}", fileName, ex);
            return null;
        }
    }

    static void write(String fileName, Object contents) {
        Path path = path(fileName);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(contents), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            WebGUIMod.LOGGER.error("webgui: failed to save {}", fileName, ex);
        }
    }
}

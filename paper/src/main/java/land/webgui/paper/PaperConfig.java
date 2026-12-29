package land.webgui.paper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.logging.Logger;

/**
 * {@code plugins/WebGUI/server.json}: the same fields, names and meanings as the mod's
 * {@code config/webgui/server.json}, so a file moves between the two and a backend that checks
 * tokens needs no change.
 *
 * <p>A field the plugin has no use for is read and written back untouched, so a file copied from
 * a mod server loads without complaint and keeps its settings.
 */
final class PaperConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String SCHEMA = "server.schema.json";

    /** The file as Gson reads and writes it. Boxed booleans tell "absent" from "false". */
    static final class Data {
        // For the editor of whoever writes the file; the plugin only keeps it.
        @SerializedName("$schema")
        String schema;

        Boolean enableTokens;
        int tokenTtlSeconds = 900;
        String queryParamName = "webgui_token";
        String tokenSecretBase64 = "";

        // The page the server runs its interface on: opened on join and kept until the player
        // leaves. Everything else opens as a route of it, webgui://index.html#/shop. Empty = none.
        String appUrl = "webgui://index.html";
        // Whether that page stands in for the vanilla death screen.
        Boolean hideDeathScreen;
        // The game's key mappings that do nothing on this server, by name and whichever key the
        // player has them on: "key.inventory", "key.swapOffhand". Empty = none.
        List<String> disabledVanillaKeys = new ArrayList<>();

        Boolean requireClientMod;
        int pageEventsPerSecond = 20;
        List<String> trustedCommandOrigins = new ArrayList<>();

        // Pages in plugins/WebGUI/<bundledPagesDir>, served to players as webgui:// URLs.
        Boolean serveBundledPages;
        String bundledPagesDir = "web";
        int assetBytesPerSecond = 4 * 1024 * 1024;
        // PlaceholderAPI placeholders a page may ask the value of. Empty = none.
        List<String> pagePlaceholders = new ArrayList<>();
        // Origins (scheme://host[:port]) an item's "webgui:url" may open, besides the server's own
        // webgui:// pages. Anyone in creative can make such an item and hand it to someone else,
        // and every page gets that player's signed token: an item may not send it just anywhere.
        // Empty = webgui:// pages only.
        List<String> itemUrlOrigins = new ArrayList<>();

        // Velocity or BungeeCord: the servers a page may send the player to. ["*"] = any server
        // the proxy has. Empty = none.
        List<String> proxyServers = new ArrayList<>();
    }

    private final Path path;
    private final Logger logger;
    private volatile Data data = new Data();

    PaperConfig(Path path, Logger logger) {
        this.path = path;
        this.logger = logger;
    }

    /** Reads the file, creating it, and a token secret, when missing. Keeps the old settings on a broken file. */
    void load() {
        try {
            Files.createDirectories(path.getParent());
            writeSchema();
            Data read = new Data();
            if (Files.isRegularFile(path)) {
                Data parsed = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), Data.class);
                if (parsed != null) {
                    read = parsed;
                }
            } else {
                read.schema = "./" + SCHEMA;
            }
            boolean write = !Files.isRegularFile(path);
            if (read.tokenSecretBase64 == null || read.tokenSecretBase64.isBlank()) {
                byte[] secret = new byte[32];
                new SecureRandom().nextBytes(secret);
                read.tokenSecretBase64 = Base64.getEncoder().encodeToString(secret);
                logger.info("Generated a token secret in " + path
                        + ". Give your web backend the same secret to verify tokens.");
                write = true;
            }
            clean(read);
            data = read;
            if (write) {
                Files.writeString(path, GSON.toJson(read), StandardCharsets.UTF_8);
            }
        } catch (IOException | JsonParseException e) {
            logger.severe("Could not read " + path + ", keeping the previous settings: " + e.getMessage());
        }
    }

    /** Puts this version's schema next to the file. An editor's help only, so a failure stops nothing. */
    private void writeSchema() {
        Path target = path.resolveSibling(SCHEMA);
        try (InputStream in = PaperConfig.class.getResourceAsStream("/" + SCHEMA)) {
            if (in == null) {
                return;
            }
            byte[] schema = in.readAllBytes();
            if (!Files.isRegularFile(target) || !Arrays.equals(schema, Files.readAllBytes(target))) {
                Files.write(target, schema);
            }
        } catch (IOException e) {
            logger.warning("Could not write " + target + ": " + e.getMessage());
        }
    }

    private static void clean(Data d) {
        if (d.tokenTtlSeconds < 60) {
            d.tokenTtlSeconds = 900;
        }
        if (d.queryParamName == null || d.queryParamName.isBlank()) {
            d.queryParamName = "webgui_token";
        }
        d.appUrl = d.appUrl == null ? "" : d.appUrl.trim();
        if (d.bundledPagesDir == null || d.bundledPagesDir.isBlank()) {
            d.bundledPagesDir = "web";
        }
        List<String> ids = new ArrayList<>();
        if (d.pagePlaceholders != null) {
            for (String id : d.pagePlaceholders) {
                if (id != null && !id.isBlank()) {
                    ids.add(Placeholders.strip(id));
                }
            }
        }
        d.pagePlaceholders = ids;
        d.trustedCommandOrigins = trimmed(d.trustedCommandOrigins);
        d.itemUrlOrigins = trimmed(d.itemUrlOrigins);
        d.proxyServers = trimmed(d.proxyServers);
        d.disabledVanillaKeys = trimmed(d.disabledVanillaKeys);
    }

    /** The list without blank entries and with the rest trimmed; empty for a missing list. */
    private static List<String> trimmed(List<String> list) {
        List<String> out = new ArrayList<>();
        if (list != null) {
            for (String o : list) {
                if (o != null && !o.isBlank()) {
                    out.add(o.trim());
                }
            }
        }
        return out;
    }

    boolean enableTokens() {
        return data.enableTokens == null || data.enableTokens;
    }

    int tokenTtlSeconds() {
        return Math.max(60, data.tokenTtlSeconds);
    }

    String queryParamName() {
        return data.queryParamName;
    }

    byte[] tokenSecret() {
        try {
            return Base64.getDecoder().decode(data.tokenSecretBase64.trim());
        } catch (IllegalArgumentException e) {
            logger.severe("tokenSecretBase64 in " + path + " is not valid base64; pages get no token.");
            return new byte[0];
        }
    }

    /** The page opened on join and kept until the player leaves; empty for none. */
    String appUrl() {
        return data.appUrl;
    }

    /**
     * Whether the app page stands in for the vanilla death screen. Opt-in on purpose: replacing
     * the death screen takes away the player's only way to respawn, so it happens only when a
     * server explicitly asks for it.
     */
    boolean hideDeathScreen() {
        return data.hideDeathScreen != null && data.hideDeathScreen;
    }

    /** The game's key mappings that do nothing on this server, by name. */
    List<String> disabledVanillaKeys() {
        return List.copyOf(data.disabledVanillaKeys);
    }

    boolean serveBundledPages() {
        return data.serveBundledPages == null || data.serveBundledPages;
    }

    String bundledPagesDir() {
        return data.bundledPagesDir;
    }

    int assetBytesPerSecond() {
        return data.assetBytesPerSecond;
    }

    List<String> pagePlaceholders() {
        return List.copyOf(data.pagePlaceholders);
    }

    boolean requireClientMod() {
        return data.requireClientMod != null && data.requireClientMod;
    }

    int pageEventsPerSecond() {
        return data.pageEventsPerSecond;
    }

    List<String> trustedCommandOrigins() {
        return List.copyOf(data.trustedCommandOrigins);
    }

    /** Where, besides {@code webgui://}, an item's {@code webgui:url} may lead. */
    List<String> itemUrlOrigins() {
        return List.copyOf(data.itemUrlOrigins);
    }

    /** Servers behind the proxy a page may send a player to; {@code *} for any. */
    List<String> proxyServers() {
        return List.copyOf(data.proxyServers);
    }

    /** Whether a player without the mod would miss something here, which decides whether to tell them. */
    boolean usesPages() {
        return !appUrl().isEmpty();
    }
}

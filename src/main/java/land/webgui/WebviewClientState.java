package land.webgui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import land.webgui.mixin.BossHealthOverlayAccessor;
import land.webgui.mixin.HudAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * The parts of {@code window.webgui.client} that describe what the player carries and what is
 * on their screen: items, armor and effects, the time, weather and biome, boss bars, the
 * sidebar, the title and the action bar.
 *
 * <p>Everything the game already has on the client, so a page that replaces the hotbar or the
 * boss bar does not need the server to send it the same data again. Built every tick with the
 * rest of the client state, which is sent only when something in it changed.
 */
final class WebviewClientState {

    /** Main inventory slots after the hotbar, as the game numbers them. */
    private static final int MAIN_FIRST = 9;
    private static final int MAIN_END = 36;
    /** As many lines as the game shows in the sidebar. */
    private static final int SIDEBAR_LINES = 15;

    private WebviewClientState() {
    }

    // --- the player: #45 ---------------------------------------------------------------------

    static void addPlayer(JsonObject o, LocalPlayer player) {
        Inventory inv = player.getInventory();
        o.addProperty("selectedSlot", inv.getSelectedSlot());
        JsonArray hotbar = new JsonArray();
        for (int i = 0; i < MAIN_FIRST; i++) {
            hotbar.add(item(inv.getItem(i)));
        }
        o.add("hotbar", hotbar);
        JsonArray main = new JsonArray();
        for (int i = MAIN_FIRST; i < MAIN_END; i++) {
            main.add(item(inv.getItem(i)));
        }
        o.add("inventory", main);
        o.add("offhand", item(player.getOffhandItem()));
        JsonObject armor = new JsonObject();
        armor.add("head", item(player.getItemBySlot(EquipmentSlot.HEAD)));
        armor.add("chest", item(player.getItemBySlot(EquipmentSlot.CHEST)));
        armor.add("legs", item(player.getItemBySlot(EquipmentSlot.LEGS)));
        armor.add("feet", item(player.getItemBySlot(EquipmentSlot.FEET)));
        o.add("armor", armor);
        o.addProperty("armorValue", player.getArmorValue());

        JsonArray effects = new JsonArray();
        for (MobEffectInstance effect : player.getActiveEffects()) {
            JsonObject e = new JsonObject();
            e.addProperty("id", String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value())));
            e.addProperty("amplifier", effect.getAmplifier());
            // In ticks; -1 for an effect without an end, such as a beacon's.
            e.addProperty("duration", effect.isInfiniteDuration() ? -1 : effect.getDuration());
            e.addProperty("ambient", effect.isAmbient());
            effects.add(e);
        }
        o.add("effects", effects);

        o.addProperty("air", player.getAirSupply());
        o.addProperty("maxAir", player.getMaxAirSupply());
        o.addProperty("xpProgress", player.experienceProgress);
    }

    /** An item stack, or null for an empty slot, so a page can tell "nothing" at a glance. */
    private static JsonElement item(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return JsonNull.INSTANCE;
        }
        JsonObject o = new JsonObject();
        o.addProperty("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        o.addProperty("count", stack.getCount());
        o.addProperty("name", stack.getHoverName().getString());
        if (stack.isDamageableItem()) {
            o.addProperty("damage", stack.getDamageValue());
            o.addProperty("maxDamage", stack.getMaxDamage());
        }
        o.addProperty("enchanted", stack.isEnchanted());
        return o;
    }

    // --- the world and the screen: #53 --------------------------------------------------------

    static void addWorld(JsonObject o, Minecraft client, LocalPlayer player) {
        ClientLevel level = client.level;
        if (level == null) {
            return;
        }
        JsonObject world = new JsonObject();
        // The overworld's clock, which is what the game's own day counter and /time query
        // daytime show in every dimension.
        long dayTime = level.getDayTime();
        world.addProperty("time", Math.floorMod(dayTime, 24_000L));
        world.addProperty("day", Math.floorDiv(dayTime, 24_000L));
        world.addProperty("weather", level.isThundering() ? "thunder" : level.isRaining() ? "rain" : "clear");
        BlockPos at = player.blockPosition();
        world.addProperty("biome", level.getBiome(at).unwrapKey().map(k -> k.identifier().toString()).orElse(""));
        JsonObject light = new JsonObject();
        light.addProperty("block", level.getLightEngine().getLayerListener(LightLayer.BLOCK).getLightValue(at));
        light.addProperty("sky", level.getLightEngine().getLayerListener(LightLayer.SKY).getLightValue(at));
        world.add("light", light);
        o.add("world", world);

        var hud = client.gui;
        o.add("bossBars", bossBars(((BossHealthOverlayAccessor) hud.getBossOverlay()).webgui$events().values()));
        o.add("sidebar", sidebar(level, player));

        HudAccessor screen = (HudAccessor) (Object) hud;
        Component title = screen.webgui$title();
        if (title != null && screen.webgui$titleTime() > 0) {
            JsonObject t = new JsonObject();
            t.addProperty("title", title.getString());
            Component subtitle = screen.webgui$subtitle();
            if (subtitle != null) {
                t.addProperty("subtitle", subtitle.getString());
            } else {
                t.add("subtitle", JsonNull.INSTANCE);
            }
            o.add("title", t);
        } else {
            o.add("title", JsonNull.INSTANCE);
        }
        Component actionBar = screen.webgui$actionBar();
        if (actionBar != null && screen.webgui$actionBarTime() > 0) {
            o.addProperty("actionBar", actionBar.getString());
        } else {
            o.add("actionBar", JsonNull.INSTANCE);
        }
    }

    private static JsonArray bossBars(Iterable<LerpingBossEvent> events) {
        JsonArray bars = new JsonArray();
        for (LerpingBossEvent bar : events) {
            JsonObject b = new JsonObject();
            b.addProperty("id", bar.getId().toString());
            b.addProperty("name", bar.getName().getString());
            b.add("json", WebviewChatBridge.toJson(bar.getName()));
            b.addProperty("progress", bar.getProgress());
            b.addProperty("color", bar.getColor().getName());
            b.addProperty("overlay", bar.getOverlay().getName());
            bars.add(b);
        }
        return bars;
    }

    /**
     * The sidebar as the game draws it: the objective of the player's team colour if there is
     * one, else the plain sidebar; at most fifteen lines, highest score on top, the score
     * formatted as the objective says. Null when there is no sidebar.
     */
    private static JsonElement sidebar(ClientLevel level, LocalPlayer player) {
        Scoreboard board = level.getScoreboard();
        Objective objective = null;
        PlayerTeam team = board.getPlayersTeam(player.getScoreboardName());
        if (team != null) {
            var slot = net.minecraft.world.scores.DisplaySlot.teamColorToSlot(team.getColor());
            if (slot != null) {
                objective = board.getDisplayObjective(slot);
            }
        }
        if (objective == null) {
            objective = board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
        }
        if (objective == null) {
            return JsonNull.INSTANCE;
        }

        JsonArray lines = new JsonArray();
        var format = objective.numberFormatOrDefault(net.minecraft.network.chat.numbers.StyledFormat.SIDEBAR_DEFAULT);
        List<net.minecraft.world.scores.PlayerScoreEntry> entries = new ArrayList<>();
        for (var entry : board.listPlayerScores(objective)) {
            if (!entry.isHidden()) {
                entries.add(entry);
            }
        }
        entries.sort(Comparator.<net.minecraft.world.scores.PlayerScoreEntry>comparingInt(e -> e.value()).reversed()
                .thenComparing(e -> e.owner(), String.CASE_INSENSITIVE_ORDER));
        for (int i = 0; i < Math.min(SIDEBAR_LINES, entries.size()); i++) {
            var entry = entries.get(i);
            Component name = PlayerTeam.formatNameForTeam(board.getPlayersTeam(entry.owner()), entry.ownerName());
            lines.add(line(name, entry.formatValue(format).getString()));
        }

        JsonObject sidebar = new JsonObject();
        sidebar.addProperty("title", objective.getDisplayName().getString());
        sidebar.add("json", WebviewChatBridge.toJson(objective.getDisplayName()));
        sidebar.add("lines", lines);
        return sidebar;
    }

    private static JsonObject line(Component name, String score) {
        JsonObject line = new JsonObject();
        line.addProperty("text", name.getString());
        line.add("json", WebviewChatBridge.toJson(name));
        line.addProperty("score", score);
        return line;
    }
}

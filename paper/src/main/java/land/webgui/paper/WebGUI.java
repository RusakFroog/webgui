package land.webgui.paper;

import java.util.Optional;
import land.webgui.protocol.Protocol;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * WebGUI for other plugins: talk to the page, and hear back through
 * {@link PageEventReceivedEvent}. The counterpart of the mod's {@code WebviewApi}, with the same
 * behaviour: every page URL gets the player's signed token, and nothing is sent to a client that
 * cannot receive it.
 *
 * <p>Depend on the WebGUI plugin ({@code depend: [WebGUI]} in your {@code plugin.yml}) and call
 * these from the main thread.
 */
public final class WebGUI {

    private WebGUI() {
    }

    private static WebGUIPaper plugin() {
        WebGUIPaper p = WebGUIPaper.instance();
        if (p == null) {
            throw new IllegalStateException("WebGUI is not enabled");
        }
        return p;
    }

    /**
     * Sends an event to the player's page, where {@code webgui.on(eventName, ...)} receives it.
     *
     * @param json the event's data, as JSON text
     * @return false when the client cannot receive it
     */
    public static boolean emitWeb(Player player, String eventName, String json) {
        return plugin().pages().emit(player, eventName, json);
    }

    // --- methods pages call ----------------------------------------------------------------

    /** Answers a page's {@code webgui.callServerRpc(method, args)} straight away. */
    @FunctionalInterface
    public interface RpcHandler {
        /**
         * Called on the main thread.
         *
         * @param json the page's {@code args} as JSON text, {@code "null"} when it gave none
         * @return the result as JSON text ({@code "\"text\""} for a string), or null for {@code null}
         * @throws RpcException to fail the call with a code of your own
         */
        String handle(Player player, String json);
    }

    /** Answers a page's {@code webgui.callServerRpc(method, args)} when the future completes, on any thread. */
    @FunctionalInterface
    public interface AsyncRpcHandler {
        /**
         * Called on the main thread; the future may complete on any.
         *
         * @param json the page's {@code args} as JSON text, {@code "null"} when it gave none
         * @return the result as JSON text, or null for {@code null}; completed with an
         *         {@link RpcException} to fail the call with a code of your own
         */
        java.util.concurrent.CompletionStage<String> handle(Player player, String json);
    }

    /**
     * Gives a method pages can call with {@code await webgui.callServerRpc(method, args)}: what the
     * handler returns is what the promise resolves to. One handler per method; the method goes away
     * when {@code owner} is disabled.
     *
     * <p>Every call counts against {@code pageEventsPerSecond}, the same as an event. A call the
     * server does not answer within 30 seconds rejects with {@code timeout} on the page.
     *
     * @throws IllegalStateException    when the method already has a handler
     * @throws IllegalArgumentException when the name is empty or longer than 256 characters
     */
    public static void registerRpc(org.bukkit.plugin.Plugin owner, String method, RpcHandler handler) {
        if (handler == null) {
            throw new IllegalArgumentException("owner and handler are required");
        }
        plugin().rpc().register(owner, method,
                (player, json) -> java.util.concurrent.CompletableFuture.completedFuture(handler.handle(player, json)));
    }

    /** {@link #registerRpc}, for a handler that answers later: a database, another server. */
    public static void registerRpcAsync(org.bukkit.plugin.Plugin owner, String method, AsyncRpcHandler handler) {
        plugin().rpc().register(owner, method, handler);
    }

    /** Takes a method away; pages calling it get {@code unknown_method}. False when there was none. */
    public static boolean unregisterRpc(String method) {
        return plugin().rpc().unregister(method);
    }

    /**
     * Switches off keys of the game for one player: {@code Set.of("key.inventory")} and the
     * inventory does not open, whichever key they have it on. Names are the game's own, as in
     * {@code options.txt} without the leading {@code key_}: {@code key.drop},
     * {@code key.swapOffhand}, {@code key.hotbar.1}; other mods' work too. A page still hears a
     * key it registered.
     *
     * <p>Replaces what an earlier call switched off; an empty collection gives the keys back. Adds
     * to {@code disabledVanillaKeys} in {@code server.json} and lasts until the player leaves, so it may
     * be called as they join, before their client is ready.
     *
     * <p>The client mod is what holds the keys back. Do not rely on it against a modified client:
     * cancel the action itself where the server hears of it.
     *
     * @return false when the client cannot receive it, or not yet
     */
    public static boolean setDisabledVanillaKeys(Player player, java.util.Collection<String> keys) {
        return plugin().clients().disableVanillaKeys(player, keys);
    }

    /**
     * Shows a toast in the corner of the player's screen, drawn like an advancement, with no page
     * open. It stays up after any page closes.
     *
     * @param description the second line, or null
     * @param icon        an item id such as {@code minecraft:diamond}, or null
     * @return false when the client cannot receive it
     */
    public static boolean showToast(Player player, String title, String description, String icon) {
        return plugin().pages().toast(player, title, description, icon);
    }

    /**
     * Binds a page to an entity: right-clicking it opens {@code urlTemplate} as a GUI, with the
     * entity's details as {@code webgui.entity}. {@code {entity_id}}, {@code {entity_type}},
     * {@code {player_name}}, {@code {player_uuid}} and {@code {player_language}} in the URL are
     * filled in at the click. Stored on the entity, so it lasts as long as the entity does.
     *
     * @param cancelInteraction whether to stop the vanilla interaction, a villager's trades say
     */
    public static void bindEntity(Entity entity, String urlTemplate, boolean cancelInteraction) {
        plugin().bindings().bind(entity, new Bindings.Binding(urlTemplate, cancelInteraction));
    }

    /** Removes an entity's binding; false when it had none. */
    public static boolean unbindEntity(Entity entity) {
        return plugin().bindings().unbind(entity);
    }

    /** The URL template an entity is bound to, if any. */
    public static Optional<String> getEntityBinding(Entity entity) {
        return plugin().bindings().get(entity).map(Bindings.Binding::urlTemplate);
    }

    /**
     * Binds a page to a block: right-clicking it with the main hand opens {@code urlTemplate} as a
     * GUI, with the block's details as {@code webgui.block}. {@code {block_pos}} ({@code 12,64,-3}),
     * {@code {block_id}}, {@code {block_dimension}} and the player variables of
     * {@link #bindEntity} in the URL are filled in at the click. The binding belongs to the
     * position, not to the block standing there, and is saved with the world.
     *
     * @param cancelInteraction whether to stop the vanilla interaction, a lectern's book say
     */
    public static void bindBlock(org.bukkit.block.Block block, String urlTemplate, boolean cancelInteraction) {
        plugin().bindings().bind(block, new Bindings.Binding(urlTemplate, cancelInteraction));
    }

    /** Removes a block's binding; false when it had none. */
    public static boolean unbindBlock(org.bukkit.block.Block block) {
        return plugin().bindings().unbind(block);
    }

    /** The URL template a block is bound to, if any. */
    public static Optional<String> getBlockBinding(org.bukkit.block.Block block) {
        return plugin().bindings().get(block).map(Bindings.Binding::urlTemplate);
    }

    /**
     * Binds a page to every block of a type, or of a tag, in every world: right-clicking any of
     * them opens {@code urlTemplate} as {@link #bindBlock} does. A block bound by its position
     * wins over this, and this wins over a bound item in the player's hand. Saved in
     * {@code plugins/WebGUI/block_type_bindings.json}.
     *
     * @param block {@code minecraft:lectern}, or {@code #minecraft:signs} for a tag
     * @throws IllegalArgumentException when {@code block} is not a block or tag id
     */
    public static void bindBlockType(String block, String urlTemplate, boolean cancelInteraction) {
        String key = land.webgui.protocol.BlockTypeRules.normalize(block);
        if (key == null) {
            throw new IllegalArgumentException("not a block or tag id: " + block);
        }
        RuleBindings rules = plugin().rules();
        rules.blockTypes().put(new land.webgui.protocol.BlockTypeRules.Rule(key, null, urlTemplate, cancelInteraction));
        rules.saveBlockTypes();
    }

    /** Removes the binding of a block type or tag made for every world; false when there was none. */
    public static boolean unbindBlockType(String block) {
        String key = land.webgui.protocol.BlockTypeRules.normalize(block);
        RuleBindings rules = plugin().rules();
        if (key == null || !rules.blockTypes().remove(key, null)) {
            return false;
        }
        rules.saveBlockTypes();
        return true;
    }

    /**
     * Binds a page to a Citizens NPC by its id: right-clicking the NPC opens {@code urlTemplate} as
     * a GUI, with the entity's details plus {@code npcId} and {@code npcName} as
     * {@code webgui.entity}. {@code {npc_id}}, {@code {npc_name}} and the variables of
     * {@link #bindEntity} are filled in at the click. Survives restarts and the NPC respawning;
     * saved in {@code plugins/WebGUI/npc_bindings.json}. Does nothing while Citizens is absent.
     */
    public static void bindNpc(int npcId, String urlTemplate, boolean cancelInteraction) {
        plugin().npcs().bind(npcId, new Bindings.Binding(urlTemplate, cancelInteraction));
    }

    /** Removes an NPC's binding; false when it had none. */
    public static boolean unbindNpc(int npcId) {
        return plugin().npcs().unbind(npcId);
    }

    /** Whether the player's client speaks this server's WebGUI protocol. */
    public static boolean hasWebGUI(Player player) {
        return Clients.kind(player) == Clients.Kind.CURRENT;
    }

    /** The protocol version this plugin speaks. */
    public static int protocolVersion() {
        return Protocol.VERSION;
    }

    /** The longest URL a client accepts, token included. */
    public static int maxUrlLength() {
        return Protocol.MAX_URL_LENGTH;
    }

    // --- screens in the world -------------------------------------------------------------

    /**
     * Puts a page on a screen in the world, or replaces the screen with the same id; every player
     * with WebGUI sees it, now and whenever they join. Saved in {@code plugins/WebGUI/screens.json}.
     *
     * <p>Events the page sends arrive as {@link PageEventReceivedEvent} with a {@code "screen"}
     * field holding the screen's id, set by the client: a page cannot pretend to be on another
     * screen.
     *
     * <p>A screen takes the crosshair and the player's clicks within reach; one made
     * {@link land.webgui.protocol.Screens.Screen#withInteractive withInteractive(false)} lets them
     * through to the world, for a banner or a sign that only shows something.
     *
     * @throws IllegalStateException when there are already {@link land.webgui.protocol.Screens#MAX_SCREENS}
     */
    public static void putScreen(land.webgui.protocol.Screens.Screen screen) {
        plugin().screens().put(screen);
    }

    /**
     * A screen facing one of the six directions, for {@link #putScreen}.
     *
     * @param facing north, south, east, west, up or down: the way its face points
     * @param url    the page; {@code webgui://} for one the server ships
     * @throws IllegalArgumentException for an id, size, facing or URL that does not make sense
     */
    public static land.webgui.protocol.Screens.Screen screen(String id, org.bukkit.Location centre, String facing,
                                                              double width, double height, String url) {
        float[] f = land.webgui.protocol.Screens.facing(facing);
        if (f == null) {
            throw new IllegalArgumentException("facing must be north, south, east, west, up or down");
        }
        return new land.webgui.protocol.Screens.Screen(id, centre.getWorld().getKey().toString(),
                centre.getX(), centre.getY(), centre.getZ(), f[0], f[1], width, height, url,
                land.webgui.protocol.Screens.DEFAULT_RESOLUTION, false);
    }

    /** @return whether there was such a screen */
    public static boolean removeScreen(String id) {
        return plugin().screens().remove(id);
    }

    public static Optional<land.webgui.protocol.Screens.Screen> getScreen(String id) {
        return plugin().screens().get(id);
    }

    public static java.util.List<land.webgui.protocol.Screens.Screen> screens() {
        return plugin().screens().all();
    }

    /**
     * An event for the page on one screen, for every player who has it loaded; it arrives as
     * {@code webgui.on(eventName, ...)} does for any page.
     *
     * @return whether there is such a screen
     */
    public static boolean emitToScreen(String id, String eventName, String json) {
        return plugin().screens().emit(id, eventName, json);
    }
}

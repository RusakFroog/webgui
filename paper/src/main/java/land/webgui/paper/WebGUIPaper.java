package land.webgui.paper;

import java.nio.file.Path;
import land.webgui.protocol.Payloads;
import land.webgui.protocol.Protocol;
import land.webgui.protocol.RateLimiter;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * WebGUI's server side on Paper: the same protocol, config and commands as the mod's, so players
 * keep the WebGUI client mod they have and a server picks whichever side suits it.
 */
public final class WebGUIPaper extends JavaPlugin implements PluginMessageListener {

    private static volatile WebGUIPaper instance;

    private PaperConfig config;
    private Pages pages;
    private Clients clients;
    private RateLimiter limiter;
    private PaperAssets assets;
    private Placeholders placeholders;
    private Bindings bindings;
    private RuleBindings rules;
    private NpcBindings npcs;
    private WorldScreens screens;
    private PageRequests requests;
    private ProxyRequests proxy;
    private Rpc rpc;

    static WebGUIPaper instance() {
        return instance;
    }

    @Override
    public void onEnable() {
        config = new PaperConfig(configPath(), getLogger());
        config.load();
        placeholders = new Placeholders(this);
        pages = new Pages(this, config, placeholders);
        assets = new PaperAssets(this);
        assets.reload();
        clients = new Clients(this);
        limiter = new RateLimiter((player, bucket, limit) -> getLogger().warning("Dropping " + bucket.what()
                + " from " + player + ": over " + limit + "/s. Raise or disable " + bucket.setting()
                + " in " + configPath() + " if this is legitimate."));

        Messenger messenger = getServer().getMessenger();
        for (Protocol.Channel channel : Protocol.Channel.values()) {
            if (channel == Protocol.Channel.PAGE_EVENT || channel == Protocol.Channel.ASSET_REQUEST
                    || channel == Protocol.Channel.RPC_REQUEST) {
                messenger.registerIncomingPluginChannel(this, channel.id(), this);
            } else {
                messenger.registerOutgoingPluginChannel(this, channel.id());
            }
        }
        requests = new PageRequests(this);
        proxy = new ProxyRequests(this);
        proxy.enable();
        requests.register(ProxyRequests.CHANNEL, proxy);
        rpc = new Rpc(this);
        getServer().getPluginManager().registerEvents(rpc, this);
        getServer().getPluginManager().registerEvents(clients, this);
        screens = new WorldScreens(this);
        screens.load();
        rules = new RuleBindings(this);
        rules.load();
        bindings = new Bindings(this);
        getServer().getPluginManager().registerEvents(bindings, this);
        npcs = new NpcBindings(this);
        npcs.load();
        npcs.enable();
        PluginCommand command = getCommand("webgui");
        if (command != null) {
            Commands commands = new Commands(this);
            command.setExecutor(commands);
            command.setTabCompleter(commands);
        }
        instance = this;
        getLogger().info("WebGUI " + version() + " for Paper, protocol " + Protocol.VERSION);
    }

    @Override
    public void onDisable() {
        instance = null;
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }

    /** Re-reads the config and sends every greeted player the settings their client holds. */
    void reload() {
        config.load();
        assets.reload();
        // An item refused before may be allowed now, or still refused, which is worth saying again.
        bindings.items().forgetRefused();
        rules.load();
        npcs.load();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (clients.greeted(player)) {
                clients.sendConfig(player);
            }
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (Protocol.Channel.ASSET_REQUEST.id().equals(channel)) {
            String path;
            try {
                path = Payloads.AssetRequest.decode(message).path();
            } catch (IllegalArgumentException malformed) {
                getLogger().warning("Malformed page file request from " + player.getName() + ": " + malformed.getMessage());
                return;
            }
            assets.serve(player, path);
            return;
        }
        if (Protocol.Channel.RPC_REQUEST.id().equals(channel)) {
            onRpcRequest(player, message);
            return;
        }
        if (!Protocol.Channel.PAGE_EVENT.id().equals(channel)) {
            return;
        }
        Payloads.PageEvent event;
        try {
            event = Payloads.PageEvent.decode(message);
        } catch (IllegalArgumentException malformed) {
            getLogger().warning("Malformed page event from " + player.getName() + ": " + malformed.getMessage());
            return;
        }
        if (!limiter.allow(player.getUniqueId(), player.getName(), RateLimiter.Bucket.PAGE_EVENTS, 1,
                config.pageEventsPerSecond())) {
            return;
        }
        if (Placeholders.CHANNEL.equals(event.channel())) {
            // WebGUI's own request, answered here; other plugins have nothing to add to it.
            placeholders.answer(player, event.json());
            return;
        }
        if (land.webgui.protocol.Screens.URL_REQUEST.equals(event.channel())) {
            // The client asking for a screen's address again; not a page event of anyone's.
            screens.answer(player, event.json());
            return;
        }
        if (requests.dispatch(player, event.channel(), event.json())) {
            // One of WebGUI's own requests (proxy), answered there.
            return;
        }
        getServer().getPluginManager().callEvent(new PageEventReceivedEvent(player, event.channel(), event.json()));
    }

    private void onRpcRequest(Player player, byte[] message) {
        Payloads.RpcRequest request;
        try {
            request = Payloads.RpcRequest.decode(message);
        } catch (IllegalArgumentException malformed) {
            getLogger().warning("Malformed RPC request from " + player.getName() + ": " + malformed.getMessage());
            return;
        }
        // The same budget as events: a call is as cheap to send. Refused out loud, not dropped,
        // or the page's promise would wait out the client's timeout.
        if (!limiter.allow(player.getUniqueId(), player.getName(), RateLimiter.Bucket.PAGE_EVENTS, 1,
                config.pageEventsPerSecond())) {
            rpc.fail(player, request.requestId(), Rpc.RATE_LIMITED);
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            rpc.dispatch(player, request);
        } else {
            Bukkit.getScheduler().runTask(this, () -> {
                if (player.isOnline()) {
                    rpc.dispatch(player, request);
                }
            });
        }
    }

    /** This plugin's version, which is the mod version it is released with. */
    @SuppressWarnings("deprecation") // getPluginMeta is Paper 1.20.5+; this jar loads on 1.20.1.
    String version() {
        return getDescription().getVersion();
    }

    /** What the handshake reports, as the mod reports {@code 2.3.0+mc1.21.11}. */
    String helloVersion() {
        return version() + "+paper";
    }

    Path configPath() {
        return getDataFolder().toPath().resolve("server.json");
    }

    PaperConfig config() {
        return config;
    }

    Pages pages() {
        return pages;
    }

    Clients clients() {
        return clients;
    }

    RateLimiter limiter() {
        return limiter;
    }

    PaperAssets assets() {
        return assets;
    }

    Placeholders placeholders() {
        return placeholders;
    }

    Bindings bindings() {
        return bindings;
    }

    RuleBindings rules() {
        return rules;
    }

    NpcBindings npcs() {
        return npcs;
    }

    WorldScreens screens() {
        return screens;
    }

    PageRequests requests() {
        return requests;
    }

    Rpc rpc() {
        return rpc;
    }
}

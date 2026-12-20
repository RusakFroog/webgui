package land.webgui.paper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.concurrent.CompletableFuture;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

/** The registry of methods pages call, and what counts as an answer. */
class RpcTest {

    private static final WebGUI.AsyncRpcHandler NOTHING = (player, json) -> CompletableFuture.completedFuture(null);

    private static Plugin plugin(String name) {
        return (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[] {Plugin.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> name;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> null;
                });
    }

    @Test
    void oneHandlerPerMethod() {
        Rpc rpc = new Rpc(null);
        Plugin shop = plugin("Shop");
        rpc.register(shop, "shop.buy", NOTHING);
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> rpc.register(plugin("Other"), "shop.buy", NOTHING));
        assertTrue(e.getMessage().contains("Shop"));
        assertThrows(IllegalStateException.class, () -> rpc.register(shop, "shop.buy", NOTHING));
    }

    @Test
    void anUnregisteredMethodCanBeRegisteredAgain() {
        Rpc rpc = new Rpc(null);
        rpc.register(plugin("Shop"), "shop.buy", NOTHING);
        assertTrue(rpc.unregister("shop.buy"));
        assertFalse(rpc.unregister("shop.buy"));
        assertDoesNotThrow(() -> rpc.register(plugin("Shop"), "shop.buy", NOTHING));
    }

    @Test
    void aDisabledPluginTakesItsMethodsWithIt() {
        Rpc rpc = new Rpc(null);
        Plugin shop = plugin("Shop");
        Plugin bank = plugin("Bank");
        rpc.register(shop, "shop.buy", NOTHING);
        rpc.register(bank, "bank.balance", NOTHING);
        rpc.forget(shop);
        assertDoesNotThrow(() -> rpc.register(plugin("Shop"), "shop.buy", NOTHING));
        assertThrows(IllegalStateException.class, () -> rpc.register(shop, "bank.balance", NOTHING));
    }

    @Test
    void badNamesAreRefused() {
        Rpc rpc = new Rpc(null);
        assertThrows(IllegalArgumentException.class, () -> rpc.register(plugin("A"), " ", NOTHING));
        assertThrows(IllegalArgumentException.class, () -> rpc.register(plugin("A"), "x".repeat(257), NOTHING));
        assertThrows(IllegalArgumentException.class, () -> rpc.register(null, "a", NOTHING));
    }

    @Test
    void onlyWhatAPageCanParseIsAnAnswer() {
        assertTrue(Rpc.isJson("null"));
        assertTrue(Rpc.isJson("42"));
        assertTrue(Rpc.isJson("\"hello\""));
        assertTrue(Rpc.isJson("{\"a\":[1,2]}"));
        assertFalse(Rpc.isJson("hello"));
        assertFalse(Rpc.isJson("{a:1}"));
        assertFalse(Rpc.isJson("{} {}"));
        assertFalse(Rpc.isJson(""));
    }
}

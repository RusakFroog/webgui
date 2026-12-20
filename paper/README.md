# WebGUI for Paper

The server side of WebGUI as a Paper plugin. Players use the same WebGUI client mod as on a Fabric server; the plugin speaks the same protocol, from the same sources (`../protocol`), and is released with the mod under the same version.

User documentation of the original, which the fork has partly left: <https://webgui.space/guide/paper.html>. What differs is in [CHANGELOG.md](../CHANGELOG.md) under Unreleased.

## Layout

| | |
|---|---|
| `WebGUIPaper` | The plugin: channels, page events, reload. |
| `PaperConfig` | `plugins/WebGUI/server.json`, with the mod's field names. |
| `Clients` | The handshake, what a client gets on join (the settings and the app page), and players without WebGUI. |
| `Pages` | Everything sent to a client, with the player's signed token on page URLs. |
| `Commands` | `/webgui gui`, `emit`, `toast`, `bind`, `unbind`, `reload`, `status`; `bind blocktype`, `item` and `npc` in `RuleCommands`. |
| `Bindings` | GUIs bound to entities (in each entity's persistent data) and blocks (in their chunk's), and opened by items. |
| `BoundItems`, `Nbt` | Items whose custom data holds `webgui:url`, and the origins they may open. |
| `RuleBindings`, `RuleCommands` | Pages for every block of a type or tag and for items matched by rule, with the matching shared with the mod (`../protocol`). |
| `NpcBindings` | Pages bound to Citizens NPCs by id, heard only when Citizens is there. |
| `PaperAssets` | Pages the server hosts, from `plugins/WebGUI/web/`, as `webgui://` URLs. |
| `Placeholders` | PlaceholderAPI in page URLs and for `resolvePlaceholders`. |
| `PageRequests` | Requests pages make on WebGUI's own channels, answered with the request's `id`. |
| `ProxyRequests` | `webgui:proxy`: Velocity and BungeeCord through the `BungeeCord` plugin channel. |
| `Rpc`, `RpcException` | Methods pages call with `callServerRpc`, one handler each, registered through `WebGUI.registerRpc`. |
| `WebGUI`, `PageEventReceivedEvent` | The API for other plugins. |

## Build

From the repository root:

```bash
./gradlew :paper:build
```

The jar is `paper/build/libs/webgui-paper-<version>.jar`. It is compiled against the Paper 1.20.1 API for Java 17, so one jar runs on every Paper from 1.20.1 to 26.x. The protocol tests in `../protocol/src/test` run as part of this build.

## Testing against a real server

`.github/scripts/paper-smoke-test.sh <minecraft-version> <jar>` downloads that Paper, boots it with the plugin and checks it enables, answers `/webgui status` and stops cleanly. CI runs it on every Paper release from 1.20.1 on.

For a manual test, put the jar in a Paper server's `plugins/` and join with a client running the WebGUI mod. `/webgui status` shows which players have WebGUI and which channels their client registered.


# WebGUI

[![WebGUI: any web page as a Minecraft interface](https://webgui.space/showcase/banner.webp)](https://webgui.space/guide/showcase.html)

**A web page as the whole interface of a Minecraft server.**

This fork is a Fabric 1.21.11 mod and a Paper plugin that embeds a real Chromium browser directly in the game client. Server operators can display any React, Vue, or plain HTML app to their players: one page per player, opened on join and kept until they leave, always drawn over the game. It takes the cursor and the keyboard with `webgui.focus()` and gives them back with `webgui.unfocus()`.

[![Build](https://github.com/mc-webgui/webgui/actions/workflows/build.yml/badge.svg)](https://github.com/mc-webgui/webgui/actions/workflows/build.yml)
[![Modrinth](https://img.shields.io/modrinth/dt/webgui?logo=modrinth&label=Modrinth&color=1bd96a)](https://modrinth.com/project/webgui)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## Try it in game

Join **`play.webgui.space`** with WebGUI 2.8.0 or newer: a journey through three worlds and four multiplayer games, where every window, screen and HUD is a web page. A licensed Java Edition account is needed. More on the **[demo server](https://webgui.space/guide/demo-server.html)** page; its source is [mc-webgui/demo-server](https://github.com/mc-webgui/demo-server).

---

## Screenshots

Every screenshot is a web page rendered by WebGUI in Minecraft, captured in game. More, with how each one is wired: **[webgui.space/guide/showcase](https://webgui.space/guide/showcase.html)**.

[![HUD, NPC dialogue, quest journal, death screen, report window and staff panel](https://webgui.space/showcase/collage.webp)](https://webgui.space/guide/showcase.html)

Pages do not have to look like Minecraft: a tactical shooter and a city roleplay, driven by game-mode events from a mod or plugin.

[![Tactical shooter HUD and buy menu, city roleplay HUD, phone and vehicle menu](https://webgui.space/showcase/collage-genre.webp)](https://webgui.space/guide/showcase.html)

<sub>City scenes: Los Perrito City by Uospag (CC BY 4.0). Shooter scenes: Hanger by ItsMiiOlly, Frac and Zan, OvercastCommunity Public Maps (CC BY-SA 4.0). Shaders: Complementary Reimagined.</sub>

---

## Features

- **One page** — opened from `appUrl` on join, transparent over the game; HUD and menus are parts of it. Esc takes the focus away, `` ` `` lends the page the cursor
- **Routes** — `/webgui gui`, bound blocks, entities and items open a route of that page, `webgui://index.html#/shop`
- **Screens in the world** — hang a page on a wall or over a spawn; every player sees it and clicks it with the crosshair, or, for a banner or a sign, lets clicks through to the world
- **Death screen** — with `hideDeathScreen` the page stands in for the vanilla one; a page that did not load or crashed leaves the vanilla screen in place
- **Bound entities, blocks and items** — a right click on a villager, a lectern or a compass opens your page, which knows what it was opened from; one command binds every block of a type or tag, and rules pick up items other plugins made (ExecutableItems, Oraxen, ItemsAdder and others)
- **Hotkeys** — the page registers keys of its own, like `J` for a journal, and hears them while the player plays; a key of the game's, like `E`, stops doing what it did
- **Disabled vanilla keys** — on Paper, `disabledVanillaKeys` in `server.json` or `WebGUI.setDisabledVanillaKeys` for one player: with `key.inventory` in it the inventory does not open, whichever key it is on
- **Live client data** — the mod pushes `window.webgui.client` (position, look direction, health, food, XP level, gamemode, dimension, server info) to the page at 20 TPS
- **Signed tokens** — every URL the mod opens carries an HMAC-signed token so your backend can verify the player's identity
- **Proxy** — on Paper, pages send players across a Velocity or BungeeCord network
- **Mod API** — other mods can open WebGUI overlays programmatically via `WebviewApi`

---

## Compatibility

| Minecraft | Side |
|-----------|------|
| 1.21.11 | Fabric mod, client or server |
| 1.20.1 – 26.3 | Paper plugin, server only |

Chromium (~150 MB) is downloaded on first launch, once per machine, outside the game folder.

A Paper server can use the WebGUI plugin instead of the mod; players still need the client mod. See [WebGUI for Paper](https://webgui.space/guide/paper.html).

---

## Installation

1. Build the mod (below) and put `build/libs/webgui-fabric-<version>+mc1.21.11.jar` in `.minecraft/mods/`, next to Fabric API. The build on Modrinth speaks another protocol.
2. On a Paper server put `paper/build/libs/webgui-paper-<version>.jar` in `plugins/`.
3. Start the game.

---

## Quick setup (server)

Create or edit `config/webgui/server.json`:

```json
{
  "appUrl": "webgui://index.html",
  "hideDeathScreen": false
}
```

Restart the server and join to test.

---

## Server commands

```
/webgui gui <targets> <url>   — open a route of the page for players, webgui://index.html#/shop
/webgui screen here <id> <width> <height> <url>   — hang a page on the block you look at
/webgui screen interactive <id> false              — let clicks pass through a screen to the world
```

Requires operator level 2. Supports `fabric-permissions-api`.

---

## Client library

Pages talk to the game through `window.webgui` or the fork's `webgui-client` library, with Vue composables:

```vue
<script setup lang="ts">
import { useWebGUIClient } from '@webgui/client/vue';
const client = useWebGUIClient();
</script>

<template>
  <p v-if="client">Hello, {{ client.username }}</p>
</template>
```

---

## Building from source

```bash
./gradlew build
```

Outputs the mod to `build/libs/` and the Paper plugin to `paper/build/libs/`.

---

## Documentation

Full documentation at **[webgui.space](https://webgui.space)**.

---

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Bug fixes and translations are always welcome.

---

## License

[MIT](LICENSE) © KoSHeroff

# Contributing to WebGUI

Thank you for wanting to improve WebGUI!

## What we accept

| Type | Accepted |
|------|---------|
| Bug fixes | ✅ Always welcome |
| Translations | ✅ Always welcome |
| New features | ⚠️ Open an issue first |
| Refactors | ❌ Usually not |

For new features, please open a Feature Request issue and wait for a response before writing code.

## Development setup

```bash
git clone https://github.com/mc-webgui/webgui.git
cd webgui
./gradlew build          # the mod and the Paper plugin
./gradlew runClient      # launch game with the mod
```

Needs Java 21 and 25. The mod is built for Minecraft 1.21.11 on Fabric only.

## Pull request checklist

- [ ] `./gradlew build` passes
- [ ] Tested in-game
- [ ] `CHANGELOG.md` updated under `[Unreleased]`
- [ ] No unrelated formatting changes

## Code style

- Standard Java conventions
- No unused imports
- Keep it simple — this is a client mod

## License

By contributing you agree your code is licensed under [MIT](LICENSE).

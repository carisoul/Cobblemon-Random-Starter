# Random Starter (Fabric mod, works on NeoForge via Sinytra Connector)

Every new player gets a random Pokémon (level 10) when they first join.
It replaces Cobblemon's starter handler through Cobblemon's own API, so the starter selection
screen never shows and nothing in Cobblemon's config has to change.

- Players who already own a Pokémon (party or PC) are only marked as having a starter.
- The starter key / `/starter` gives the random starter to anyone who somehow has none.
- The `shinyStarters` gamerule, the `StarterChosenEvent` and the pick-starter advancement still work.

Config: `config/randomstarter.json`: `pool` (species list, default: 384 species),
`properties` (same syntax as `/pokegive`), `message`, `skipPlayersWithPokemon`.

Build: `./gradlew build` → `build/libs/random-starter-1.0.2+1.21.1.jar`

## License

Apache License 2.0. See [LICENSE](LICENSE).

## Disclosure

This mod was created using **Claude Opus 5.5**, an AI model by Anthropic.

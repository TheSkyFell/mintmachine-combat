# Create: Mint & Machine - Combat Rebalance

A NeoForge 1.21.1 mod, made for the Create: Mint & Machine modpack. Mod ID: `mintmachine_combat`.

Netherite-benchmarked damage, armor, toughness and durability for Mystical Agriculture, Forbidden & Arcanus, Ars Elemental, Ars Technica, Create: Ironworks, Protection Pixel, Create Stuff 'N Additions / Netherite Additions, The Undergarden, Create: Creator's Sword and Twilight Forest gear.

Damage caps (`max_damage`) limit gear whose damage grows beyond its base, such as the Aether's Zanite Sword as it wears and Deep Aether's Skyjade Sword when new: bonuses from other code are trimmed first.

Attack speed (`attack_speed`) is set as the tooltip shows it. The five Creator's Swords swing at 1.7.

**Settings:** `config/mintmachine_combat.json`

## Reporting a problem

Open an issue at [TheSkyFell/mintmachine-combat/issues](https://github.com/TheSkyFell/mintmachine-combat/issues/new/choose). The form asks for the mod and NeoForge versions and a link to the game log (`logs/latest.log`) or crash report.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. GitHub Actions builds every push; the latest jar and build log are pushed to the `ci-output` branch and attached to each run as an artifact.

MIT-licensed (`LICENSE`). Moved here from [TheSkyFell/mint-machine-mods](https://github.com/TheSkyFell/mint-machine-mods), with its history.

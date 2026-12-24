# Sleep Culprits

A client-side Minecraft mod for Fabric and NeoForge (1.21.1 to 26.4.1).

Looking at a bed shows a status line under the crosshair (monsters nearby, time until night, ready,
or that beds explode here). When the bed says *"You may not rest now; there are monsters nearby"*, Sleep Culprits outlines exactly
those monsters (through walls) and lists them in chat with distance and direction. Once they are all gone
it tells you that your bed is safe.

## How it works

The server refuses sleep if a monster is inside an 8 × 5 × 8 block box around the bed's head
(`ServerPlayer#startSleepInBed`). The mod listens for that message on the client, searches the same box
in the client world and marks the monsters it finds:

- `ChatListenerMixin` catches the message (`handleSystemMessage`, and `handleOverlay` on 26.x).
- `MinecraftMixin` makes the marked monsters glow (`shouldEntityAppearGlowing`) and ticks the tracker.
- `EntityMixin` gives the outline its colour (`getTeamColor`).
- `HudMixin` draws the bed status line. The HUD code moved three times, so there is one variant per
  layout in `common/src/hud/` (see `hud_variant` in `scripts/versions.py`).

All logic is in `common/src/main` and uses only vanilla code that is the same in every supported
version. What differs lives in `common/src/v1_21` / `v26` (`Compat`: chat output, day time) and in
`common/src/hud/<variant>`.

## Testing

`python testing/run_test.py --only fabric-1.21.1,neoforge-26.4.1 --parallel 3` starts hidden, muted dev
clients that build a night scene, check the bed status (day, monsters, ready, Nether), click the bed
and check which monsters get outlined. Results and screenshots land in `testing/results/`.

## Building

Requirements: JDK 21 and JDK 25 (Gradle itself runs on JDK 25, see `gradle.properties`).

```
python scripts/versions.py      # after changing the version tables
python scripts/build_all.py     # builds everything, jars land in dist/
python scripts/build_all.py 26.4   # only the builds whose name contains "26.4"
```

Single build: `gradlew :fabric-1_21_1:build` or `gradlew :neoforge-26_3:build`.

## Layout

- `common/` shared code, mixins, translations, icon
- `fabric/` `fabric.mod.json`, `fabric-common.gradle` and one folder per Minecraft version
- `neoforge/` entry class, `neoforge.mods.toml`, `neoforge-common.gradle` and one folder per version
- `scripts/` version tables, build script, Modrinth upload script
- `docs/modrinth-description.md` the Modrinth project page text

## License

- **Code** (Java sources, build scripts, translation files): [MIT](LICENSE).
- **Icon and gallery pictures**: all rights reserved, see [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
  If you fork the mod, please give it its own name and icon.

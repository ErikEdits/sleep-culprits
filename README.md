# Sleep Culprits

A client-side Minecraft mod for Fabric and NeoForge (1.21.1 to 26.4.1).

When the bed says *"You may not rest now; there are monsters nearby"*, Sleep Culprits outlines exactly
those monsters (through walls) and lists them in chat with distance and direction. Once they are all gone
it tells you that your bed is safe.

## How it works

The server refuses sleep if a monster is inside an 8 × 5 × 8 block box around the bed's head
(`ServerPlayer#startSleepInBed`). The mod listens for that message on the client, searches the same box
in the client world and marks the monsters it finds:

- `ChatListenerMixin` catches the message (`handleSystemMessage`, and `handleOverlay` on 26.x).
- `MinecraftMixin` makes the marked monsters glow (`shouldEntityAppearGlowing`) and ticks the tracker.
- `EntityMixin` gives the outline its colour (`getTeamColor`).

All logic is in `common/` and uses only vanilla code that is the same in every supported version, so
every build compiles the same sources.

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

Not chosen yet.

# Surf Resourcepack Debug

Client-side Fabric mod for diagnosing resource pack freezes in Minecraft Java 26.3 and 26.4.

1. Download the [latest JAR](https://github.com/SLNE-Development/surf-resourcepack-debug/releases/latest) and place it in your instanceÃ¢â‚¬â„¢s `mods` folder. Fabric Loader 0.19.5 or later is required.
2. Join the server. If Minecraft freezes, wait at least 30 seconds before closing it.
3. Attach the latest ZIP from `logs/surf-pack-debug/` to your private support ticket. Nothing is uploaded automatically.

In `diagnostics.log`, `timing` rows separate executor queue delays from task durations.
`totalUs` sums calls, including parallel work. `spanUs` includes gaps between calls.
Image decoding overlaps bitmap loading. Texture submission measures CPU time, excluding GPU completion.
`frameGapMs` records intervals of at least 100 ms between client ticks.

Match `fontTask longest` to `fontTask sample` by reload and task number. The watchdog samples
up to two preparation workers per tick after 100 ms, capped at 32 traces per reload.
Reports may include font and texture resource IDs.

Build with JDK 25 and `./gradlew build`. The JAR is in `build/libs/`.

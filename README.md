## OCCULTISM

Minecraft 1.12.2 mod workspace targeting Cleanroom exclusively. Ordinary Forge and Java 8 are no longer supported.

Environment:

- Minecraft 1.12.2
- Cleanroom 0.7.14-alpha
- Java 25 for compilation, tests, and game runtime (class-file major 69)
- Gradle 9.8.1
- CleanroomGradle 0.22.0
- `gradlew-local.bat` respects `JAVA_HOME`, otherwise selects `.jdks/jdk-25.0.5+8` when present. It does not install Java or change system settings.

Non-game checks and packaging:

```bat
.\gradlew-local.bat compileJava
.\gradlew-local.bat test --tests com.occultism.occultism.ritual.RitualLifecycleTest
.\gradlew-local.bat assemble
```

These commands do not start a Minecraft client or server. Do not execute `runClient`, `runServer`, or `tools/run_server_smoke.ps1` on the office computer.

`gradle.properties` intentionally does not set `org.gradle.java.home`; use a Java 25 `JAVA_HOME` on other machines. Gameplay code still uses the Forge-compatible interfaces provided by Cleanroom; switching Java versions does not supply newer Minecraft APIs.

See [the verification log](VERIFICATION.md) for the scope of targeted tests, artifact checks and outstanding in-game checks.

The wrapper optionally loads `.gradle-local-env.bat` (Git-ignored, scoped by `setlocal`) for machine-specific settings. On this Windows 10 LTSC machine, Java UNIX-domain sockets bind but fail to connect while TCP loopback works. The local file sets `jdk.net.unixdomain.tmpdir` to an intentionally nonexistent project path so the JDK selector falls back to TCP, and selects `Windows-ROOT` as the TLS trust store. Do not create that socket-directory path. These settings propagate to Gradle and its child Java processes without changing system Java, firewall rules, or certificate-validation requirements. Other machines do not need this file unless they have the same issue. Historical Forge verification results in other documents remain historical.

**Required dependency:** install [Farmer's Future Delight 1.7.4 or newer](https://www.curseforge.com/minecraft/mc-mods/farmers-future-delight/files/10130971) (xy177) separately on both client and server. Keep the required registrations enabled in FFD; another backport can take precedence in `AUTO` and suppress those IDs. Startup reports the missing registrations. For local game runs, install the official JAR in the instance’s `mods/` directory.

Occultism uses FFD's copper ore/block/ingot, amethyst block and budding amethyst, bee nest, bell, reinforced deepslate, nautilus shell and phantom membrane directly. FFD handles copper world generation and standard copper recipes. Occultism's dusts, bowls and possessed entities are still their own content. The Possessed Bee uses FFD's four honey products and the chicken sacrifice; chalk recipes use FFD's torchflower, glow berries, glow ink sac and tube coral. The Hoglin ritual uses real netherite scrap, and the old scrap-dust recipe now converts real scrap. Four Occultism amethyst dust can still craft an FFD amethyst block.

The integration also requires the FFD bee, goat, warden, ravager and four fish species. A Bee Nest upgrade transfers the Beehive's occupants and honey. Use a goat for the bell, a warden for reinforced deepslate and a ravager for each chalice. Guardian and drowned rituals take cod, salmon, tropical fish or pufferfish. Bees and enabled FFD allays also count as flying passives for the phantom ritual. Random rideable, small, special and aquatic summon pools include up to 20 FFD species, filtered by the active entity registry.

Crystallizing amethyst dust yields one shard. Djinni or higher can split amethyst and quartz blocks into four units. Marids can turn an amethyst cluster into budding amethyst, obsidian into crying obsidian and echo dust into an echo shard. These conversions ignore the output multiplier, as do crushing amethyst shards and Marid-tier crushing of echo shards. Crushers also accept raw iron, gold, copper and silver via the ore dictionary when available. The battlefield crafting ritual uses a netherite ingot; its Iesnium block is a separate offering.

Back up older worlds before upgrading. Old inventory IDs resolve through Forge remaps; seven old block IDs are reserved for reading existing chunks and have no ItemBlocks. Loaded chunks are migrated in batches to the matching FFD blocks, and old bees' nests and bells become the corresponding default FFD block states. Verify the migration on a copy of an existing world, especially if it previously contained both mods.

Afrit progression: mine natural Iesnium in the Nether with an infused pickaxe. Third Eye reveals tier-one resources, while natural Iesnium requires tier-two harvesting. To build the Afrit summoning pentacle without trading, convert diamonds to Spirit Attuned Gems in Spiritfire, then craft four gems in a 2×2 square for each Spirit Attuned Crystal. The pentacle needs four crystals (16 gems).

Marid progression: crush Otherrock made by throwing diorite into Spiritfire. Offer the Crushed Blackstone, Netherite Dust, a Wither Skeleton Skull and a Nether Star in the Afrit crafting pentacle. The three Witherite Dust make one Impure Black Chalk with an Impure White Chalk. Purify it in Spiritfire, then summon the unbound Marid using an Eye of Ender. Its essence is needed for Blue Chalk. A Marid crusher processes one iron ore into six dust at default settings; an echo shard always yields one Echo Dust.

Ritual inputs: regular, copper and silver offering bowls and their dark variants can be placed upright, against any wall face, or upside down. Sneak to place against another bowl; a new bowl pointed out of an identical bowl's mouth reverses to face it. Upright and wall bowls at the central bowl's height supply ritual ingredients and accept items by hand, hopper or Forge item pipe. Each empty bowl accepts one item and retains its NBT; a filled bowl refuses further input. Hoppers and pipes can also remove offerings, so keep extraction away from ingredients reserved for the ritual. Feed the central bowl separately after preparing the pentacle and offerings. It accepts one activation item only when a ritual can start, retains its NBT and uses the bowl's normal speed. Failed or simulated insertions do not start a ritual; a busy bowl refuses another item. Automation has no casting player and does not bypass sacrifice or item-use requirements.

Bowl purification: place an upright offering bowl directly above Spiritfire or a lit Spirit Campfire. Spiritfire itself is replaceable, so put the bowl on top of a temporary support, then remove the support and light Spiritfire in its place. Right-click with an item or feed it with a hopper. One newly inserted item runs through one recipe from the same registry as ground Spiritfire. For example, insert impure chalk and take the purified chalk by hand or with a pipe connected to the side. Otherflower inputs, unmatched items and items inserted without heat stay unchanged. Relighting, extracting or reloading does not reprocess stored items; central and inverted bowls do not convert them.

Ritual outputs: place an offering bowl against a ceiling so it faces down, one to three blocks directly above the central ritual bowl. The nearest empty inverted bowl catches the full result, including its NBT; the automated interface only allows extraction. If all bowls are unavailable, tangible results still drop normally. Successful summons and resurrections can leave a Flame of Automation tagged with the ritual ID. A linked calling book takes priority over the flame; the flame never drops on the ground. The three-step hopper flow is covered by targeted in-memory tests; live-world timing, third-party pipes and multiplayer still need in-game validation.

Ritual satchels: fill the bag and anchor a Patchouli pentacle preview. With the bag in the main hand, right-click the top of the floor under a projected cell. The apprentice places that cell; the artisanal fills available empty cells from the bag, including the central golden bowl if supplied. Existing blocks are not replaced, and chalk keeps its last durability. Use the artisanal bag on the central bowl of an intact pentacle to clear its marks and recover apparatus drops, not new chalk tools.

Ender Satchel: right-click an unlinked bag to open your own Ender Chest. Sneak and right-click in either hand to link it to yourself or clear the link without opening a window. Anyone holding a linked bag can deposit or take items from the owner's actual Ender Chest across dimensions while the owner is online. Share only with people you trust. Offline and invalid links fail explicitly; they never open the holder's chest instead. Removing or replacing the held bag or disconnecting the owner ends access; reopen after the owner reconnects.

Dimensional Battlefield: each successful battle exchanges previously stored experience for bottles (10 XP each, up to one stack per battle) and then credits the first defeat’s XP once. Extra loot rolls do not multiply XP. Unissued XP persists when the output is full. Ordinary loot overflow is discarded; keep the 25 output slots or the extractor destination clear.

Miner upgrades accept a used lamp of the required tier. The new miner starts at full durability and takes the name from its binding book. Unenchanted Foliot, Djinni, Afrit and Marid miners take 400, 300, 200 and 100 ticks per cycle respectively. For automated processing, put a dimensional extractor directly below the shaft and a chest below the extractor. Set a crusher to collect from that chest and deposit into a second chest. Set a smelter to collect from the second chest and deposit into the storage controller. In a linked terminal, transfer a recipe and Shift-click its result for a batch with automatic ingredient refill. Crafting stops when the next output no longer fits; the accessor retains the remaining grid.

Ancient miner: build Ronaza's Contact with cyan, light blue, green, pink, brown and magenta chalk. Put eight Marid miner lamps in separate offering bowls, activate the golden bowl with a Mining Dimension Core Piece from a Marid miner, then sacrifice a creeper. Used lamps are accepted. The unenchanted ancient lamp has 3200 durability and a 15-tick cycle. It produces nine diamond ores, emerald ores, Iesnium ores or Netherite Dust per ordinary roll, or one core piece.

Mineshaft behavior: a successful operation costs one durability; no recipe or insufficient combined output space costs none. Redstone resets progress. Replacing the miner restarts timing. Extractors only access loaded blocks and otherwise use internal output. This port uses deterministic enchantment formulas (30 fewer ticks per Efficiency level, extra rolls equal to Fortune level, count multiplier of Silk Touch level + 1) and always saves a miner when an operation leaves one durability; the corresponding modern upstream configuration toggles are not implemented. These are local compatibility semantics, not full upstream behavior parity.

High-tier storage: aim stabilizers at the block above the actuator, within five blocks on an unobstructed axis. Tier 0 is a crafting component. Tiers 1–5 add 256, 512, 1024, 2048 and 4096 slots by default. Six Tier 5 stabilizers bring an ordinary controller to 24,704 slots. A stabilized controller ignores external stabilizers and defaults to 32,896 slots (128 + 8 × 4096). The active capacity calculation is capped at 65,536 slots. Existing `config/occultism.cfg` values take precedence: with `stabilizerTier5Slots=1024` and `stabilizedControllerStabilizers=8`, a stabilized controller has 8,320 slots. Both controller upgrades consume their offerings together at completion, retaining the inventory of the controller actually consumed.

Storage behavior: active capacity is separate from the backing inventory. Slots hidden by stabilizer removal remain serialized but stay inaccessible across reloads; legacy saves without an explicit capacity still expand to retain their highest slot. Portable controllers recalculate capacity after placement. Lowering the stack limit or disabling stack-size overrides must not truncate an existing stack when extracting items. Stabilizer scans and notifications access loaded positions only. Remote terminals require the original accessor in its opening slot or the original nearby, loaded wormhole. Both can reach a controller in another loaded dimension and neither loads chunks. The accessor keeps its own crafting grid and order slot. If the controller is gone when a direct or wormhole terminal closes, the window does not return a second copy of the grid already persisted on the controller. The storage flow is covered by targeted in-memory tests; real world break/place events, packets and multiplayer still need runtime validation.

The development client loads JEI 4.16.1.1013 from Modrinth Maven automatically.
It is a dev dependency only and is not bundled into the generated mod jar.

Patchouli `1.0-23.6` (Minecraft 1.12) is resolved from BlameJared Maven for
compilation and the development runtime. Install Patchouli alongside Occultism
to use the new Dictionary of Spirits; it is not bundled into the Occultism jar.
The existing dictionary item opens the Patchouli book when present and retains
the legacy GUI fallback when absent.

The bilingual book lives in
`src/main/resources/assets/occultism/patchouli_books/dictionary_of_spirits`.
Regenerate it with Python 3.9+ using `python tools/generate_patchouli_book.py`;
add `--check` to verify generated files without writing them.
It uses the local dictionary index, translations, and crafting recipes.
Ritual and spirit-fire pages read the runtime registries, and pentacle previews
use the same patterns as the world detector.
Trade pages and trader entities also share the local trade registry. The fixed
stone trades convert at most four inputs per 15 world-second steps, and the
sapling trade converts one input per 20 steps, matching the pinned upstream
job timings. Shapeless trade recipes support up to nine costs through the Java
registry and `SpiritTrade.addShapelessRecipe`. Trader entities retain upstream's
single-held-stack execution: repeated costs for the same stack can execute,
while mixed item types require a caller of the multi-stack recipe API.
Trader recipe IDs and per-entity timing/batch settings persist using upstream
NBT field names. Named single-input trades can be replaced or removed through
`mods.occultism.SpiritTrade`; API usage and limits are in `SPIRIT_TRADE_1.12.md`.

Current development constraints: prioritize code, do not use Computer Use, and
do not run the full test suite. Batch relevant changes before targeted checks:

```bat
.\gradlew-local.bat test --tests com.occultism.occultism.resource.PatchouliBookPortTest
```

Current status and remaining gaps: `进度.md` and `PORTING_PROGRESS_1.12.2.md`.

Weather/time rituals now summon local tiered worker entities that cast once
and disappear, rather than mutating the world from the bowl. Timing, save state,
server configuration and remaining compatibility differences are documented in
`WEATHER_TIME_PORT_1.12.md`.

Sacrifice rituals wait for player-attributed kills near the bowl instead of
automatically killing nearby entities. Death cancellation, pending notifications,
the human tag and remaining integration limits are described in
`RITUAL_SACRIFICE_1.12.md`.

Active rituals now revalidate their pentacle, activation and remaining costs
while waiting and casting. Interrupted activations and accelerated ingredient
consumption are covered in `RITUAL_LIFECYCLE_1.12.md`.
Standard ritual costs now use a shared Forge matching plan for validation and
actual consumption; counted-script fallback limits and the deliberate upstream
bug fix are described in `RITUAL_MATERIAL_MATCHING_1.12.md`.
An empty ritual registry now stays empty after script removals or failed loads.
`Ritual.removeAll()` supports replacing the bundled table with a pack's own
recipes; initialization, explicit reloads and limits are documented in
`RITUAL_REGISTRY_1.12.md`.
Storage-terminal JEI transfer resolves unambiguous recipe IDs on the server,
with a bounded candidate fallback and upstream-shaped 3x3 ingredient layout.
The behavior and current Patchouli storage text are documented in
`STORAGE_RECIPE_TRANSFER_1.12.md`.

Build output is written to `build/libs/`. The normal mod jar is `occultism-<version>.jar`.

Main files:

- Mod metadata: `gradle.properties`
- Main mod class: `src/main/java/com/occultism/occultism/Occultism.java`
- Mod info resource: `src/main/resources/mcmod.info`
- Dependency declarations: `gradle/scripts/dependencies.gradle`

Porting notes:

- Upstream Occultism reference source is stored in `_reference/occultism-upstream`.
- Farmer's Future Delight reference code is stored separately in
  `_reference/farmers-future-delight`. Source revision, omitted audio and
  integration boundaries are recorded in `FARMERS_FUTURE_DELIGHT_REFERENCE.md`.
- Copied/ported upstream assets and references are covered by `THIRD_PARTY_NOTICES.md`.

For IntelliJ IDEA, select a Java 25 JDK as Gradle JVM before refreshing Gradle.

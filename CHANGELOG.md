# Changelog

All notable changes to Vectrum. Newest first.

## Unreleased

### Added
- One tiered **performance upgrade** (iron, gold, diamond, netherite) replaces the throughput, speed and types
  upgrades; a side takes one. It sets the amount per transfer, the time between transfers and the item types per
  transfer (see the README for the table and recipes). Saved worlds: the old upgrades of a side become a stack of
  upgrade bases in the performance slot (they can be taken out); old throughput, speed and types items can be turned
  into an upgrade base in the crafting table. `/vectrum upgrade` takes `iron`, `gold`, `diamond` and `netherite`.
- Energy: push and pull are told apart again (no "push and pull" any more), with a start role from what the
  neighbour reports (gives only: pull; takes or both: push; reports nothing: pull). A block that pushes energy by
  itself and reports neither flag (for example a Flux Networks point) gets a small energy storage from the cable on
  that side; it passes on what it receives at once, split evenly, up to the side's amount per tick.
- Energy moves every tick on every cable and the tier sets an amount per tick; targets share it evenly and a target
  that takes less leaves the rest to the others. The energy cable takes no smart upgrade (smart upgrades of older
  worlds drop as items); energy has no priorities and no redstone control.
- Filters tell potions, tipped arrows and enchanted books apart. A filter entry can name the item with its variant
  (`minecraft:potion@minecraft:healing`, `minecraft:enchanted_book@minecraft:sharpness=5`). Dropping a stack on a
  filter slot, a stack from JEI or EMI, or a stack carried with the mouse now stores the variant, and the slot shows
  that potion or book and not the plain item. An entry without a variant still covers every variant, so existing
  filters work as before. `/vectrum port <pos> <side> filter add|remove <id> [variant]` takes the variant as an
  optional last argument. Other components (name, durability, mod data) are still not compared.
- The diagnosis (`/vectrum diagnose`, diagnostic tool, WTHIT) tells when a source holds goods but gives none on that
  side ("Source holds goods but gives none on this side (check the side configuration of the block)"). Before it said
  "Ready (nothing to move)", which looked like an empty source.
- Sneak + right click with the wrench dismantles a cable, endpoint or coder at once (drops, protected areas and break
  events as when mining it). The cable and its installed upgrades go straight into your inventory as far as there is
  room; the rest drops. Before, it took the upgrades of the clicked side out; they can still be taken out in the port
  screen.
- The wrench is in the item tag `c:tools/wrench` (NeoForge 1.21.1) and in `forge:tools/wrench`, `c:tools/wrench` and
  `c:wrenches` (1.20.1), so other mods recognise it as a wrench.
- NeoForge 1.21.1 version (`1.21.1-neoforge`) next to Fabric and Forge 1.20.1: all blocks, networks, the coder, the
  network page, upgrades and the Mekanism (gas, heat), Ars Nouveau (source), JEI, EMI, Jade, WTHIT and The One Probe
  integrations. The hand-written recipes of the gas, heat and source pipe have their own 1.21 files. Existing 1.20.1
  worlds cannot be opened in 1.21.1 (Minecraft does not convert modded data between these versions).

<!-- TODO(docs): Before the first release, rewrite this section as release notes for 0.1.0 in a few sentences of prose (what the mod does, what is new, known problems) and add the release date. The bullet list below can stay as the detailed part. -->

### Changed
- The pause of a refusing target is halved (10, 20, 40, then 50 ticks). A `config/vectrum.toml` that still holds
  exactly the former default is moved once; other values stay.
- `config/vectrum.toml` has a `[tiers]` section (five values per list) in place of `[amount]` and `[upgrades]`; an old
  file is rewritten once with the defaults.
- The idle wait of an energy-only cable is at most half of `idle_interval_max`.
- The base amount per transfer without upgrades is 2000 mB for fluids (was 1000) and for gas (was 500). A
  `config/vectrum.toml` that still holds the former defaults (`fluid = 1000`, `gas = 500`) is moved to 2000 once;
  other values stay, and a marker line keeps the file from being changed again.

### Fixed
- Severing and reconnecting cables with the wrench did not work when you clicked the side of an arm: the wrench took
  the nearest port or the clicked face of the box instead of the arm, and answered "no inventory attached". The wrench
  now acts on the arm you click, wherever on the arm; a severed side is reconnected by clicking the face of the core
  that points at the neighbour.
- Priority with several item types in the source: a target with a higher priority takes only as many types per
  transfer as the pull side allows (one without the types upgrade). The rest of the amount went on to the target with
  the lower priority, which then received a type the higher one would have taken in the next transfer. Such a type now
  waits for the higher target; types it does not take (filter, full) still go on as before.
- Wrenches of other mods did not work on Vectrum blocks in NeoForge 1.21.1: they were only recognised by the old
  `wrench` item ability, which NeoForge 1.21 no longer uses. They are now recognised by the tag `c:tools/wrench` as
  well (on 1.20.1 also by `forge:tools/wrench`, `c:tools/wrench` and `c:wrenches`).
- Energy between two Mekanism energy cubes stopped when both had the same fill level, although one only gave and the
  other only took: Mekanism reports "can give" and "can take" for every face, so the pair was balanced like two
  batteries. A pair is now only balanced when both faces really give and take (checked by offering energy).
- Energy storages of Mekanism (energy cubes and others) were never used as a source: the check whether a storage can
  give energy asked for 1 FE, which Mekanism rounds to nothing. A full cube next to an empty one now moves energy.

### Changed
- Copy and paste in the cable screen no longer need the smart upgrade; the buttons are always there. What the smart
  upgrade unlocks (filter, redstone, access side, distribution mode) is still only taken over by a paste where the
  upgrade is installed.
- The screen of a cable, endpoint or wireless transporter opens with any item in the hand except Vectrum's own items
  (cables, wrench, upgrades, diagnostic tool), which act on the block themselves. Before, the hand had to be empty. To
  place a block against a cable, sneak.
- The wrench cycles the role of a side as Push, Pull, Off, then Push again (it was Pull, Push, Off on every cable but
  the energy cable).
- Gas and source move 500 per transfer by default (were 1000). An existing `vectrum.toml` that still says 1000 for
  them is changed once to 500; after that your own values are kept.
- With every throughput upgrade installed, fluid and energy ports are unlimited (the amount per transfer is no longer
  capped by the table).
- The universal pipe moves half of the amount of a single-type cable (items 2 instead of 4 without upgrades, with
  upgrades half of the table value, at least 1). Speed, types per transfer and channels are unchanged.
- The universal pipe works with channels like the single-type cables: nine channels per side, the same upgrades (smart,
  channel, throughput, speed, types) and the same smart gating. Each channel has its own resource type, chosen with the
  new type button (auto, item, fluid, energy, ...); auto takes the first type the neighbouring block offers. Filter,
  priority, redstone and access side of the universal pipe now need the smart upgrade, as on the other cables. Settings
  of existing universal pipes stay with channel 0 and its automatic type.
- Quantity, delay and priority are clicked instead of typed: left click adds, right click subtracts; step 1, with Shift
  10, with Ctrl 100, with Shift and Ctrl 1000. The priority of the endpoint screen works the same way. The unit button of
  the delay only changes how the delay is shown, and a right click on it goes backwards.
- Priority goes from -99999 to 99999 (was -9999 to 9999).
- The side button of the pipe screen also works backwards with a right click, and the side control sits one row lower.
- Upgrades are balanced for eight steps: throughput 4, 8, 16, 32, 64, 192, 576, 1728, 10000 items (eight upgrades),
  speed from 2 seconds down to 1 tick in eight steps of equal ratio, types one more per upgrade (up to nine), smart one,
  channel eight. Without upgrades a port transfers every 2 seconds (it was every half second). A config file with the
  tables of the first release is rewritten with these.
- Priority, copy and paste belong to the smart upgrade; without it the controls are hidden and the server ignores them.
- The filter and upgrade panels of the pipe screen are flush with the top edge of the main panel.
- Every upgrade is crafted from the new upgrade base.
- The wireless transporter works with channels like the cables: nine channels per side with the smart gating, a type per
  channel and the same pipe screen. Pull sends, push receives; a new channel receives. A side facing a storage takes from
  or fills it, a side facing a cable of that type connects the cable network to the air. It stays unlimited inside a
  dimension; the dimension upgrade is still needed across dimensions. Smart and channel upgrades are per side.
- Wireless transporters and coders are joined by networks instead of a frequency number: a block can be in several
  networks. Transporters reach every transporter that shares one; coders couple their cable networks with coders of
  the same digital network (joined by network cables) that share one. Networks have a name (names may repeat), are
  public (everybody can join) or private (owner only), and are not limited in number.
- The "Netze" button in the screens of the wireless transporter and the coder opens the network page: search, a button
  for a new network, the list with the member count (selected networks first; left click joins or leaves), and a form
  to rename, switch public or private, or delete a network (owner or operator). The page works through new messages
  (`net_query`, `net_action`, `net_page`).
- The upgrade base recipe makes one item (it made two).
- Networks are either transporter networks or coder networks. A transporter only lists and joins the first kind, a
  coder the second, so the list and the block count of a network are no longer mixed. Networks of older worlds count
  as transporter networks. `/vectrum network create` takes the kind (`transporter` or `coder`).
- The default role of a new cable side is push (it was pull). Sides whose role was never chosen change with it; chosen
  roles stay. Redstone cables keep deciding by the neighbouring block.
- `/vectrum port <pos> <side> role ...` also works for wireless transporters.
- The coder diagnosis and the tooltip lines show the networks of the coder instead of a frequency.

### Removed
- The send, receive, both and off modes and the frequency of the wireless transporter, the wrench actions for them and
  the `/vectrum wireless` command. Existing wireless transporters start as new blocks and have to join a network.
  The frequency of the coder, its buttons and copy and paste, the wrench action on the coder and
  `/vectrum frequency` are removed as well; coders choose networks like transporters. Existing coders start without a
  network and have to join one.

### Added
- `/vectrum network list | create <public|private> [<name>] | rename | visibility | delete | show | join | leave` for the wireless networks (show, join and leave also work for coders).

### Development
- Dev runs (`runClient`, `runServer`) include JEI by default, so the recipes can be looked at while testing;
  `-PruntimeMods=emi` swaps it for EMI, an empty value runs without a recipe viewer.

### Renamed
- The wireless port is now the Wireless Transporter (registry id `wireless_transporter`, texture
  `textures/block/wireless_transporter.png`). Wireless ports of existing worlds are gone.
- Names of the blocks: Item Pipe, Fluid Pipe, Energy Cable, Redstone Cable, Gas Pipe, Source Pipe, Heat Pipe, Universal
  Pipe and Network Cable (was Digital Cable); the same names in German. The registry ids follow the names (`item_pipe`, `fluid_pipe`, `gas_pipe`, `source_pipe`, `heat_pipe`,
  `universal_pipe`, `network_cable`; `energy_cable` and `redstone_cable` stay), as do the textures of the blocks
  (`textures/block/item_pipe.png` and so on). Blocks of the old ids in existing worlds are gone.

### Changed (recipes)
- New recipes: all cables craft 16 at a time (iron ingot and glass pane on the outside; chest or barrel, bucket, block
  of redstone, copper ingot, source gem, or osmium ingot with an infused alloy in the middle; redstone cable and network
  cable have their own pattern). Upgrades are crafted shaped: glass panes in the corners, the marker item four times at
  the sides, the upgrade base in the centre (chest or barrel, sugar, amethyst shard, paper, eye of ender).

### Fixed
- Items passing through several cables in a row no longer hop faster than the cables' intervals: goods a cable delivers
  stay in their storage until the interval has passed, so a ring of four cables with 10 ticks each takes 40 ticks per
  lap. Cables that skipped runs while idle no longer stall a chain: a delivery next to a cable ends its skipping.

### Added
- Upgrade base item (placeholder texture).
- Filter entries keep the order they were added in (they were sorted before) and each entry is a whitelist or a
  blacklist entry of its own (left click on an entry swaps it, right click removes it); the whitelist/blacklist button of
  the pipe screen is gone. The old screen's button sets all entries. Saved filters of earlier test worlds are not migrated.
- Pipe screen for the single-type cables (item, fluid, energy, gas, source, heat): edits the clicked cable side with up
  to nine channels (tabs), each with its own on/off switch, mode (pull or push), quantity, delay (number with unit t, s
  or m), priority, access face, redstone mode (torch picture), filter and distribution mode (advanced page). Panels and
  slots come from Minecraft's own texture; the text fields have a light sunken background. The universal cable, wireless
  port, redstone cable and coder keep the old screen.
- The filter panel of the pipe screen grows with its entries: five slots per row, always one empty slot and one plus slot
  after the last entry (at most 40 entries). With an empty hand the plus slot opens a field for a resource id (for
  example `mekanism:hydrogen`).
- Copy and paste of a channel's settings in the pipe screen (small buttons next to the gear); the name is not copied.
- Smart upgrade (unlocks side, redstone, advanced settings and filter of a channel) and channel upgrade (unlocks one
  more channel each, at most nine channels); the upgrade kinds decide which upgrades fit which block. Placeholder
  textures and recipes.
- Messages for numbers typed into the pipe screen (all three loaders).
- Port screen: name of the port (only shown in the screen, not copied by paste), redstone mode per port (ignore, with
  signal, without signal; not for wireless ports), priority as a typed number, one upgrade slot per upgrade kind,
  statistics (flow per type, sources and targets of the network), copy, paste and gear icons, and an advanced page
  that is still empty. Pull, Push and Off are the role buttons.
- Upgrades belong to a cable side instead of the block: speed, throughput and types apply to that
  side only. A wireless port keeps one set for the block. Saved upgrades of earlier test worlds are not migrated.
- Messages from client to server for the port name and priority (all three loaders).
- Source cable (Ars Nouveau, Forge/NeoForge): moves source between source jars, relays and other source blocks. Type
  `vectrum:source`, base amount 1000 per transfer (`amount.source`); filter, priority, modes and upgrades work as for
  the other quantity types. Recipe: source gem, energy cable, source gem in a row (2 cables). Only registered when Ars
  Nouveau is loaded.
- Heat cable (Mekanism, Forge/NeoForge): moves heat from the warmer to the cooler block until both reach one
  temperature. Type `vectrum:heat`, base amount 10000 heat units per transfer (`amount.heat`). Recipe: copper ingot,
  energy cable, copper ingot in a row (2 cables). Only registered when Mekanism is loaded.
- The universal cable, the coder and the wireless port carry source and heat when their modules are on; the port
  screens list the types that are on.
- Solid colours for the cables without a texture: redstone #f60444, fluid #2b63f1, gas #00b73c, energy #79a787,
  source #8535b2, universal #443f37, digital #89fffe, heat #e89223.
- Dev runs: `-PwithArs` adds Ars Nouveau, Curios, GeckoLib, MCLib (`mclib_version`) and MixinExtras (`mixinextras_version`) to the Forge and NeoForge runtime. GeckoLib is chosen by its Modrinth version id because the number 4.8.4 is also the Fabric build.
- Configuration file `config/vectrum.toml`: amounts per transfer, effect and maximum count of the throughput, speed and
  item type upgrades (one list each, indexed by the number of installed upgrades), intervals of wireless ports and
  redstone cables, and the performance entries below. Written with the defaults on the first start; wrong entries are
  logged and replaced by the defaults.
- Item cable: where three or more arms in one plane meet at a core (T piece, cross), a box 1 px larger than the cable is
  drawn around the core, with the texture of the plate front. Other cable types do not have it yet.
- Item cable texture (test texture `item_pipe.png`, 4 animation frames of 32x32 stacked vertically, 20 ticks per
  frame, colours blended between the frames): the cable is drawn as a picture seen from the front,
  every face looked at from outside and never mirrored (on the top face north is up, on the bottom face south is up).
  Arms: the arm to the right of the core shows the pixels [11,0]-[15,5] (5 px along the arm), the arm to the left
  [0,0]-[4,5]; an arm above the core is the right arm turned 90 degrees counter-clockwise, an arm below the core the left
  arm turned the same way. Cores: every core face shows one of 16 regions depending on which of its four sides (left,
  right, up, down, as seen from the front) have an arm: none, one, two (straight or corner), three or all four. Arms
  pointing towards or away from the viewer are not counted. An arm that is linked or an input shows the picture of a
  core without arms ([6,6]-[11,11]) on its end face. An output has a port plate (2 px deep, 2 px wider than the cable
  on every side): front [0,24]-[7,31] seen from outside, side faces [12,24]-[13,31] with x = 13 at the cable core.
  The back of the plate (towards the core) shows the same picture as the front. An input has no plate.
- Cable textures are now sized to the cable's real pixel thickness (6x6 for the 6 px cables, 10x10 for the universal
  cable) instead of a fixed 16x16 canvas, so painted pixels show at native size
  in-world instead of being squeezed onto a narrower face. The item cable is the exception: it is painted
  from regions of a single 32x32 texture (see below).
- Wrench interop (Forge/NeoForge): the wrench declares the common "wrench" tool action, so it now works as a real
  wrench on other mods' machines that check for it (AE2, Create, EnderIO, Mekanism, ...) just like their own
  wrenches. The reverse also works: any of their wrenches can operate Vectrum's cables, endpoints and wireless ports
  the same way Vectrum's own wrench does. Fabric has no equivalent convention and is unaffected.
- Cable severing: right click a linked cable side with the wrench to sever it from its neighbour, so two lines of the
  same type can run directly next to each other without merging into one network. Right click the same side again to
  reconnect it. Works on every cable and the digital cable; the coder is unaffected (its wrench click sets the
  frequency instead).

- Port GUI: right click on a cable side, coder or wireless port with an empty hand opens a screen for the
  clicked side. Role, distribution mode, filter (whitelist/blacklist, ghost slots), priority, frequency, wireless link
  mode per type, copy and paste of settings; live throughput and the current limit. Options whose upgrade is missing
  are not shown. The digital cable has no GUI. Held items keep their old behaviour (wrench, upgrades, diagnostic tool).
- Diagnosis: 13 reasons why goods do or do not flow (no source, no target, source empty, target full,
  filter blocks everything, target unloaded, dimension locked, limit reached ...). Shown by the diagnostic tool, by
  `/vectrum diagnose <pos> [side]`, in the GUI and in the tooltip mods.
- Tooltip mods: Jade and WTHIT (all loaders) and The One Probe (Forge/NeoForge) show role, side and the
  diagnosis of the looked-at cable or port.
- JEI and EMI: items and fluids can be dragged from the recipe viewer into the filter ghost slots.
- Gas module (Forge and NeoForge, with Mekanism): gas cable, plus gas in the universal cable, the coder and the wireless
  port. 1000 mB per transfer, filter with gas identifiers (`mekanism:hydrogen`), priority, modes and upgrades as with
  fluids. Without Mekanism (and on Fabric) the module stays off. Integrated through a compile-only Mekanism API
  dependency. Tested with real Mekanism 10.4.16.80 on a Forge and a NeoForge server. Recipe: 2 iron ingots + 1 fluid
  cable yield 2 gas cables. Universal cables and coders placed before Mekanism was installed have to be placed once more.
- Dimension upgrade for the wireless port (max. 1 per port). A wireless link between different dimensions works only
  if both the sending and the receiving port carry it; links within one dimension need no upgrade. Right click
  installs it, sneak + right click with the item removes it, breaking the port returns it; also
  `/vectrum upgrade <pos> add|remove dimension`. Receivers in unloaded chunks are skipped.
- Wireless port: a block directly at the storage (cables optional). All blocks with the same
  frequency belong together. Per type (items, fluids, energy) it can be set whether the block sends, receives, both
  or nothing (default: receive). No throughput limit, no operating cost (expensive recipe); filter, priority and
  distribution mode per side without an upgrade. Wrench: right click cycles the mode, sneak + right click raises the
  frequency. Command `/vectrum wireless <pos> [mode <type> <mode>]`.
- Digital cable and coder: coders with the same frequency in the same digital network couple their
  transport networks; goods from a source thereby also reach targets in other networks (items, fluids, energy).
  Frequencies are unbounded integers; wrench: right click +1, sneak + right click -1. Command
  `/vectrum frequency <pos> [<value>]`. No relaying across several coders. The diagnostic tool shows the digital
  network, the frequency and the coupling.
- Redstone cable: transmits signal strengths (0-15) between inputs and outputs of a network. The value is
  the greatest signal strength at an input; every output emits it. Next to levers, redstone blocks, dust etc. a side
  becomes an input by itself; an output is set with the wrench (or `/vectrum port <pos> <side> role in|out|off`).
  Reacts immediately to changes, no constant polling. Recipe: 2 redstone + 1 iron ingot yield 6 cables. The
  diagnostic tool shows the signal strength.
- Universal cable: one cable that carries items, fluids and energy at the same time. Each type forms
  its own network within it; the types do not mix. Recipe: 1 item, 1 fluid and 1 energy cable + 1 gold ingot yield
  2 universal cables. Filters only act on the type for which they have entries. The throughput limit exists per type
  (`/vectrum throughput <pos> type <item|fluid|energy>`).
- Upgrade system: five upgrade items (throughput, speed, types, filter, priority). They are inserted into a
  cable port with a right click, removed again with wrench + sneak + right click, and drop when the block is broken.
  Throughput quadruples the limit per upgrade, speed halves the interval, types allow one more item type per
  transfer, filter and priority unlock the settings of the same name.
- Command `/vectrum upgrade <pos> [add|remove <kind> [n]|clear]` (operators only).
- Filter, priority and distribution modes: every port side has a priority (higher number is supplied first),
  a distribution mode (sequential, round robin, balanced) and a filter (whitelist or blacklist for items and fluids).
  Configurable with `/vectrum port <pos> <side> ...` (operators only, until upgrades and interface follow); the
  settings are saved with the world. Full targets are asked less often for a while.
- Vanilla cauldrons can be filled and emptied with fluid cables on Forge and NeoForge (full bucket), as on Fabric.
- Fluids and energy: fluid cable and energy cable that work like the item cable (lay cables, switch ends with
  the wrench). Base limits: 1000 mB and 2000 FE per transfer and source side. On Fabric, Team Reborn Energy (MIT) is
  bundled.
- Throughput limit: every cable port has a stored limit (base value 4 items per transfer and source side).
  It is only looked up on transfer, never computed across the network, and is saved with the world.
- Command `/vectrum throughput <pos> [<value>|reset]` (operators only) to show and set the limit.
- The diagnostic tool shows the throughput limit of the clicked block.
- Recipe advancements (result of the first real datagen run).

### Fixed

- Digital cable: model and collision are 4 px thick again (E69).
- Source cable: the creative source jar can fill other jars (it always reports a full jar, so the transfer was counted as nothing, E118).
- Recipes, recipe advancements and loot tables of the optional cables (gas, heat, source) wrote parse errors to the log
  on Forge and NeoForge when the other mod was not installed. The condition key is now `conditions`, and the loot
  tables drop through an item tag whose entry is optional.

### Changed
- The settings of a cable side are kept per channel (nine per side); the side's arm and plate follow its channels. Only
  the clicked side is edited in the screen; "all sides at once" no longer exists for single-type cables. Saved roles of
  older worlds move into channel 1. Dev commands (`/vectrum port`, `role`) act on channel 1.
- Port roles are called **Pull** and **Push** (E115): Pull = the cable takes out of the adjacent block (the default),
  Push = the cable puts into it. The command is `/vectrum port ... role pull|push|off` (was `in|out`); saved worlds
  keep working as they were. Redstone: a lever is pulled, a lamp pushed.
- The port plate now marks **Pull** and exists on the fluid, energy, gas, source, heat and universal cable too, in the
  colour of the cable, 1 px larger than the cable and 2 px deep (E119). Push has no plate (the green plate is gone).
  The redstone cable keeps its old look for now.
- Fluid, gas and source cables get the junction box of the item cable, in their own colour (E120).
- The selection box of cables, endpoints and coders is core plus plain arms; the port plate is no longer part of it (E121).
- The digital cable's selection box is 4 px and widens to 6 px only while a cable, wrench, coder or wireless port is held (E69).
- The energy cable (E116): default **push & pull** (gives and takes, as the blocks allow), optional **pull** (only takes)
  and off. Batteries are balanced to the same fill level (E117).
- Optional modules are managed by `Modules` (gas, source, heat); `TransportType` has the new types `SOURCE` and `HEAT`,
  and the configuration file has the entries `amount.source` and `amount.heat`.
- Performance of large networks:
  - Sources that hold nothing the filters let through no longer ask any target, and an empty source no longer puts
    targets to sleep. Sources that moved nothing for 30 ticks wait longer between runs (up to `idle_interval_max`, default 40
    ticks); goods that arrive in a waiting source are noticed after that time at most.
  - Target lists, back-offs and flow records are kept per transport type instead of globally; a change in one
    network no longer rebuilds the caches of every other network and dimension. Wireless ports clear caches in
    `neighborChanged` only when the sides with a storage changed.
  - The connections of a cable are checked every `refresh_interval` ticks (default 100) and on every neighbour
    update, not on every run.
  - All transfers of a server tick share a time budget (`time_budget_micros`, default 10 ms); work over the limit
    continues in the next tick. One run of one cable has its own limit (`run_budget_micros`, default 2 ms); a cable
    with a huge throughput moves the rest later instead of delaying the server tick and the other cables.
  - Priority groups, filters reduced to a transport type and the values derived from a block's upgrades are computed
    once and cached; the transfer allocates far less per run.
  - Blocks start with an offset derived from their position, so sources placed together do not all run in the same
    tick.
  - Round-robin pointers no longer cause a rewrite of the save data; removing a block no longer scans all settings.
  - The Forge item port reads the occupied slots once per round and remembers refused stacks while moving.
- The throughput limit of a block is derived from its base amount and its throughput upgrades when read; only limits
  set with `/vectrum throughput` are stored. Worlds from before lose the stored derived values on first load.
- After a refusal a target waits for the pause given by `target_pause` (default 20, 40, 80, 100 ticks); only targets
  that refuse goods the source actually holds are put to sleep.
- The default role of a cable side next to an inventory is now input (was output). A newly placed cable therefore
  pulls from an adjacent inventory until a side is set to output with the wrench. Sides you already set keep their
  role. Existing worlds keep their behaviour: on first load, sides of existing cables that never had a role chosen are
  fixed to output (cables placed afterwards use input). The wrench now cycles input, output, off.
- Port plates have no hitbox to run into any more: they can only be clicked (wrench, port screen), and only on
  output sides. Cables are solid on every connected side, including sides with an inventory.
- Cables no longer have an inner layer and no longer render as cutout; all cable textures are one solid layer
  (`*_inner.png` of fluid, energy, gas, redstone, universal and digital cable removed).
- Item, fluid, energy, redstone and gas cables are thinner (6 px instead of 10 px), matching the digital cable. To
  keep them easy to click, the invisible target used for opening the port screen and the wrench widens back to 10 px
  while holding the wrench, a cable, a coder or a wireless port; an empty hand or anything else clicks past the
  cable at its real (thinner) size. The universal cable stays at the old fixed 10 px.
- Recipes rebalanced: the universal cable yields 1 cable per craft (1 item, 1 fluid, 1 energy cable + 1 gold
  ingot). The upgrades are now ring recipes: metal in the corners, redstone at the sides, marker item in the centre
  (throughput: iron + hopper, speed: copper + clock, types: iron + chest, filter: copper + paper, priority: copper +
  gold ingot, dimension: 4 diamonds + 4 gold ingots + eye of ender).
- Datagen generates all cable, coder and wireless port models and blockstates; new item tags `vectrum:cables` and
  `vectrum:upgrades`.
- Digital cable is 6 px thick in model, selection box and collision box (it could not be mined at its visible edges).
- The coder is a full block.
- The wireless port connects to cables and coders. A sending port passes the goods of its cable network to all
  receivers of its frequency; a receiving port offers the targets of its cable network to all senders. No relaying
  across several ports. Wireless ports placed earlier link after the next neighbour update (or re-place them).
- Redstone cables connect by default to blocks that read redstone signals (lamps, doors, trapdoors, pistons, rails,
  dispensers, hoppers, note blocks, bells, repeaters, comparators, TNT, command blocks); the wrench and
  `/vectrum port <pos> <side> role in|out|off` still override.
- The role of a cable side is now "not chosen" until the player switches it (quantity types: input,
  redstone: input next to signal sources). Existing worlds keep their roles.
- Fix: `/vectrum throughput <pos> <value>` did not work (only `... reset <value>`).
- The diagnostic tool and the wrench know the new blocks (coder, digital cable, wireless port).
- Without a types upgrade, only one item type is moved per transfer to a target.
- Filter and priority only act with the matching upgrade; `/vectrum port` refuses to set them without it.
- Cable ends take over the function of the former endpoints; an item cable alone is enough for basic setups.
- Base throughput lowered to 4 items every 0.5 seconds.
- The diagnostic tool is its own item (previously part of the wrench).
- Cable blockstate changed: worlds from earlier test builds are not compatible.

### Removed
- The filter upgrade and the priority upgrade: filter and priority of the universal cable and the wireless port need no
  upgrade any more; on the single-type cables the smart upgrade unlocks the filter and priority is free. Saved upgrades
  of earlier test worlds are not migrated.
- NeoForge for Minecraft 1.20.1 is no longer built (`settings.gradle.kts`); NeoForge returns with 1.21.1. The folder
  `versions/1.20.1-neoforge` is unused and can be deleted.
- The template example item and example block.

### First skeleton
- Project for Fabric, Forge and NeoForge (Minecraft 1.20.1), network core with tests, item cable with chest-to-chest
  transport, wrench, recipes, datagen, language files (DE and EN).

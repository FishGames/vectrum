# Vectrum

<!-- TODO(docs): Personal intro in your own words: why this mod exists and what makes it different (no storage network, no channel limits). A screenshot or short GIF of a working build directly below the title. -->

Logistics for Minecraft without a storage system: move **items, fluids, energy, redstone signals** and, with Mekanism,
**gases** and **heat**, with Ars Nouveau **source**, between your machines and chests with cables. Lay cables, set what goes in and what goes out, done.

Vectrum runs on **Fabric** and **Forge** (Minecraft 1.20.1) and on **NeoForge** (Minecraft 1.21.1) and needs no other mod. Texts are available
in English and German.

<!-- TODO(docs): Screenshots of the four connection types next to each other. Keep the list short and only name things that are visible in the game. -->

## Features

- Four ways to connect things: single-type pipes and cables, one universal pipe, a network of network cables, and wireless transporters. Every
  one of them can be crafted at any time and has its own strengths and drawbacks.
- Optional modules switch on when the other mod is installed: **gas pipe** and **heat pipe** with Mekanism, **source
  pipe** with Ars Nouveau. The universal pipe, the coder and the wireless transporter carry these types as well.
- One port screen for everything: role, filter, priority, distribution mode, live throughput.
- Filters by drag and drop from JEI or EMI.
- Upgrades instead of channel limits. There is no range limit, no distance cost, and nothing ever stops working
  because a quota ran out.
- A diagnostic tool and tooltips (Jade, WTHIT, The One Probe) that tell you *why* something does not flow.

<!-- TODO(docs): Download links (Modrinth / CurseForge / GitHub releases), tested loader versions, and a note about the modpack policy. The Mekanism and recipe viewer notes could move into a short 'Compatibility' section that says honestly what was tested (Mekanism yes; other mods not). -->

## Installation

| Loader | You need |
| --- | --- |
| Fabric | Fabric Loader 0.19.5 or newer and Fabric API |
| Forge | Forge 47 or newer |

Put the jar of your loader into the `mods` folder. Optional: JEI or EMI (filter by drag and drop), Jade, WTHIT or
The One Probe (tooltips; The One Probe on Forge only), Mekanism (gases and heat), Ars Nouveau (source); the last two on Forge only.

<!-- TODO(docs): A screenshot or GIF of the first chest-to-chest line, and a sentence about the most common first mistake (the chest that should receive must be set to push). -->

## Getting started

1. Craft a few **item pipes** and lay them from one chest to another chest.
2. A cable side that touches an inventory becomes a **port**. By default a port is a **push**:
   the cable puts goods into the inventory.
3. Right click the cable side at the *source* chest with the **wrench** until it says **pull** (the cable takes items out of the chest, the side shows a plate).
   Items now flow from every pull of the network into every push.
4. Right click a cable with an **empty hand** to open the port screen for that side (see below).

Fluid pipes work the same way. The energy cable has no roles: every side that touches an energy storage both gives
and takes energy, like Mekanism's cables, so connecting it to a source and a consumer is enough. The wrench only
switches a side on or off. Storages that can give and take (batteries) are balanced towards the same fill level.

Two cables of the same type that touch each other always link into one network. To run two lines of the same type
directly next to each other without merging them, right click the touching side with the wrench: it severs the link.
Right click the same side again to reconnect it.

<!-- TODO(docs): The honest comparison in your own words, ideally with two or three example builds (for instance a farm output, a machine room with a universal pipe, a base connected by coders, a wireless link between dimensions). Check that every 'Keep in mind' entry is still true after your own playtest. -->

## Which cable for what?

| Block | Good for | Keep in mind |
| --- | --- | --- |
| Item pipe, fluid pipe, energy cable and redstone cable | Simple, cheap lines for one job | One line per type; different types never mix |
| Universal pipe | Items, fluids and energy (and gas, heat, source when their modules are on) in one line, saves space | Costs the item pipe, fluid pipe and energy cable plus gold; each type still forms its own network; every channel carries one type, set with the type button; moves only half of the amount per transfer of a single-type cable |
| Network cable and coder | Joins separate cable networks; the network cable has no limit and needs no upgrades | Needs a coder at every connection point; does not cross dimensions |
| Wireless transporter | No cable at all, also across dimensions (with an upgrade) | Expensive; both transporters must be in loaded chunks and in a common network |

<!-- TODO(docs): Recipe pictures or a link to JEI/EMI instead of the text table. Re-check the amounts after playtesting, the balancing is not final. -->

## Crafting

| Item | Recipe |
| --- | --- |
| Item pipe (16) | 3x3: iron ingot, glass pane, iron ingot / chest or barrel, redstone, chest or barrel / iron ingot, glass pane, iron ingot |
| Fluid pipe (16) | the same with buckets instead of the chests |
| Energy cable (16) | the same with blocks of redstone instead of the chests |
| Redstone cable (16) | redstone in the top and bottom row, glass panes in the middle row |
| Gas pipe (16) | the same with osmium ingots at the sides and an infused alloy in the centre (only with Mekanism) |
| Heat pipe (16) | the same with copper ingots instead of the chests (only with Mekanism) |
| Source pipe (16) | the same with source gems instead of the chests (only with Ars Nouveau) |
| Universal pipe | item pipe + fluid pipe + energy cable + gold ingot (shapeless) |
| Network cable (16) | quartz in the top and bottom row, glass pane, redstone, glass pane in the middle row |
| Coder | universal pipe in the centre, gold ingots in the corners, diamonds above and below it, ender pearls left and right of it |
| Wireless transporter (2) | nether star in the centre, gold ingots in the corners, eyes of ender above and below it, diamonds left and right of it |
| Wrench | 3 iron ingots and 1 copper ingot in a wrench shape (iron in the top corners and at the bottom, copper in the centre) |
| Diagnostic tool | glass pane, copper ingot, iron ingot from top to bottom |
| Item endpoint | hopper + item pipe + iron ingot (shapeless) |

All recipes are also shown in JEI and EMI.

<!-- TODO(docs): An annotated screenshot of the screen (role, filter slots, priority, throughput line) and a short note on the ghost slots. -->

## The port screen

Right click a cable side, a coder or a wireless transporter with an empty hand. The screen shows the settings of the side you
clicked.

### Single-type pipes and cables (item, fluid, energy, gas, source, heat)

These cables have a **pipe screen**. It edits the side you clicked; a cable with several neighbours has one screen per
neighbour. Every side has up to nine **channels**, each with its own settings. The tabs above the panel select a
channel; a channel upgrade unlocks each further one. A new channel starts switched off.

- **Power button** (top left): switches the selected channel on (green) or off (white).
- **Mode**: pull (the cable takes out of the block) or push (the cable puts into the block). On the energy cable push
  is "both": the side gives and takes, depending on what the block allows.
- **Quantity**: how many items (mB, FE) one transfer moves, up to what the throughput upgrades allow.
- **Delay**: time between two transfers. The small button next to it switches the unit (`t` ticks, `s` seconds,
  `m` minutes; right click goes backwards); a click changes the delay by that many units. The speed upgrades set the
  shortest delay.

Quantity, delay and priority are clicked, not typed: a left click adds 1, a right click subtracts 1; with Shift the step
is 10, with Ctrl 100, with Shift and Ctrl 1000. Values stay within what the upgrades allow.
- **Upgrade slots** (right): one slot per upgrade; they belong to the side and apply to all its channels.

With the **smart upgrade** the screen also shows:

- **Priority**: click it as above, from -99999 to 99999; targets with a higher number are supplied first.

- **Side**: the face of the neighbouring block the channel works on; auto means the face towards the cable. Some machines
  only take things on certain faces. A left click picks the next face, a right click the previous one.
- **Redstone**: the torch picture switches between ignoring the signal (two torches), working with a signal (lit) and
  working without one (unlit).
- **Gear**: the advanced settings page; it holds the distribution mode (sequential, round robin, balanced) for now.
- **Filter** (panel on the left): the entries stay in the order they were added in, and every entry is either a
  whitelist or a blacklist entry, so both can be mixed. A blacklisted item never passes; when the list has any whitelist
  entry, everything not listed is held back, otherwise everything not listed passes. The panel shows five slots per row and grows with every entry:
  after the last entry there is always one empty slot and one slot with a plus (up to 40 entries). Drag an item or fluid
  from JEI or EMI onto a slot, or click the empty or the plus slot with the item in your hand. A bucket adds the fluid.
  Click an entry with an empty hand: left click swaps it between whitelist and blacklist (blacklist entries are tinted
  red), right click removes it. Click the plus slot with an empty hand to type a resource id instead
  (for example `mekanism:hydrogen`); Enter adds it, Esc cancels.
- **Copy and paste** (small buttons next to the gear): copies the settings of the selected channel (not the name) and
  applies them to the selected channel of another cable of the same kind. Both buttons need the smart upgrade.

### Universal pipe

The universal pipe uses the same screen as the single-type cables: nine channels per side, the same upgrades and the
same smart gating. In the row of the mode, on the right, sits the **type button**: every channel carries one resource
type (item, fluid, energy, and gas, source or heat when their modules are on). A left click picks the next type, a right
click the previous one. **Auto** (the default) takes the first type the neighbouring block offers, so a chest gives an
item channel and a battery an energy channel; to move a second type through the same side, unlock another channel and
set its type. Energy channels default to push and pull.

### Wireless transporter and coder

The wireless transporter has the same screen as the pipe, with one difference: the role button reads **Send** (pull)
and **Receive** (push). The coder has a screen with the network page only.

The **Netze** button next to the title of the transporter (the coder shows the page at once) opens the network page:

- A search field filters the list by name or number; **+ New** creates a network (name field, public or private,
  Create). The block that opened the page joins the new network at once.
- Each row shows the name, public or private, and how many blocks are in the network; the networks the block belongs
  to are highlighted and listed first. A left click joins or leaves a network. A right click on a network of yours
  (or its **...** button) lets you rename it, switch it between public and private, or delete it (the button asks
  twice). Operators can edit every network.
- The arrows in the title row turn the pages. Public networks are listed for every player, private ones only for their
  owner. Names may repeat; without a name a network shows its number.

Transporters and coders have separate networks: a transporter lists and joins only transporter networks, a coder only
coder networks. A network you create is of the kind of the block you create it in. Without a network nothing moves. The
network cable has no screen.

Options whose upgrade is missing are not shown.

## Upgrades

Upgrades belong to a cable side, so different machines on one cable can be tuned separately. Put them into the slots
of the port screen, or right click a cable side with an upgrade to install it. Sneak and right click with the wrench
takes all upgrades of that side out again; they also drop when the block is broken. A wireless transporter takes the smart and channel upgrades per side and the dimension upgrade for the whole block.

| Upgrade | Effect | Maximum |
| --- | --- | --- |
| Throughput | One step up per upgrade; items per transfer: 4, 8, 16, 32, 64, 192 (3 stacks), 576 (9), 1728 (27), 10000 | 8 |
| Speed | The time between transfers shrinks by the same ratio per upgrade, from 2 s (40 ticks) to 1 tick: 40, 25, 16, 10, 6, 4, 3, 2, 1 | 8 |
| Types | One more item type per transfer (1 to 9) | 8 |
| Smart | Unlocks filter, priority, side, redstone, copy and paste and the advanced settings (single-type cables) | 1 |
| Channel | Unlocks one more channel (single-type cables) | 8 |
| Dimension | Lets a wireless transporter link across dimensions | 1 |

Without upgrades a port moves 4 items, 1000 mB of fluid or 2000 FE every two seconds (40 ticks). The numbers in this table
and in the sentence are the defaults of the [configuration](#configuration). An item that a cable delivers into a storage
can be taken on by the next cable only after the delivering cable's interval has passed, so an item needs at least one
interval per cable it passes. Fluids, gas, source, heat and energy use the same factors on their own base amounts; their
balance is still open.

Every upgrade is crafted from the **upgrade base**. The base is crafted first (iron ingots around the edge except for
redstone above and below the centre, a nether quartz in the centre; makes one). An upgrade has glass panes in the
corners, four of its marker items at the sides and the upgrade base in the centre.

| Upgrade | Marker item |
| --- | --- |
| Throughput | chest or barrel |
| Speed | sugar |
| Types | amethyst shard |
| Smart | paper |
| Channel | eye of ender |
| Dimension | upgrade base + eye of ender + diamond (shapeless) |

<!-- TODO(docs): A small example (lever to lamp over a long distance) with a screenshot. -->

## Redstone cables

A redstone cable carries a signal strength from its pulls to its pushes. The value is the strongest signal at any
pull; every push emits it. Next to a lever, redstone block or similar the side becomes a pull (the cable reads the
signal) by itself, and next to a lamp, door, piston or other block that reads a signal it becomes a push. Change a side with the wrench.

<!-- TODO(docs): A worked example for coders (two bases, one network) and one for wireless transporters, including the chunk-loading and dimension-upgrade caveats in plain words. -->

## Digital network and wireless

- **Coders** couple cable networks, but only coders that are joined by network cables (one digital network) and
  that share at least one wireless network. Goods from a source then also reach targets in the other cable networks.
  Choose the networks in the coder screen. A coder without a network cable does nothing.
- **Wireless transporters** reach every transporter that is in at least one common network. Networks are public
  (everybody can join) or private (only the owner). Per channel a side sends (pull) or receives (push) one resource type;
  new channels receive. They have no throughput limit inside a dimension. Both blocks must be in loaded chunks. Across
  dimensions, both transporters need the dimension upgrade.
- A cable network can feed a wireless transporter and drain it, so no extra chest is needed in between.

<!-- TODO(docs): A short FAQ: nothing moves (roles, filter), only one item type moves (types upgrade), cables placed before Mekanism was installed, wireless transporter in an unloaded chunk. Screenshots of the diagnostic tool and of a Jade tooltip. -->

## When something does not flow

- **Diagnostic tool**: right click a cable or port. It shows the network, the roles and the reason why nothing moves
  (no source, no target, source empty, target full, filter blocks everything, limit reached, and more).
- **Jade, WTHIT, The One Probe**: look at a cable side to see the same information.
- The port screen shows the live throughput and the limit.

<!-- TODO(docs): Only if you want commands documented for players; otherwise keep it for server admins and add the missing arguments of each command. -->

## Commands

For operators (permission level 2):

| Command | Purpose |
| --- | --- |
| `/vectrum diagnose <pos> [side]` | Explains why goods do or do not flow |
| `/vectrum throughput <pos> [<value>\|reset]` | Shows or sets the throughput limit |
| `/vectrum port <pos> <side> ...` | Role, priority, mode and filter of a side (channel 1 of single-type cables) |
| `/vectrum upgrade <pos> [<side>] ...` | Adds or removes upgrades of a side (cables need the side) |
| `/vectrum network list\|create <public\|private> [<name>]\|rename <id> <name>\|visibility <id> <public\|private>\|delete <id>\|show <pos>\|join <pos> <id>\|leave <pos> <id>` | Wireless networks (show, join and leave also for coders) |

## Configuration

`config/vectrum.toml` is written with these values on the first start and read once when the game or server starts.
Server and clients should use the same file; the port screen shows the maximums of the local file.

```toml
[amount]
item = 4
fluid = 1000
energy = 2000
gas = 1000
source = 1000
heat = 10000

[upgrades]
throughput = [1, 2, 4, 8, 16, 48, 144, 432, 2500]
speed = [40, 25, 16, 10, 6, 4, 3, 2, 1]
item_types = [1, 2, 3, 4, 5, 6, 7, 8, 9]

[wireless]
interval = 10

[redstone]
interval = 20

[performance]
idle_interval_max = 40
target_pause = [20, 40, 80, 100]
time_budget_micros = 10000
run_budget_micros = 2000
refresh_interval = 100
```

| Entry | Meaning |
| --- | --- |
| `amount` | Units per transfer and source side without upgrades: items, millibuckets, FE, millibuckets of gas, source, heat units |
| `throughput` | Factor on the amount; entry *n* applies with *n* throughput upgrades |
| `speed` | Ticks between two transfers; entry *n* applies with *n* speed upgrades |
| `item_types` | Item types per transfer and target; entry *n* applies with *n* type upgrades |
| `wireless.interval`, `redstone.interval` | Ticks between two runs of a wireless transporter or a redstone cable |
| `idle_interval_max` | Longest time in ticks that a source which has moved nothing for more than 30 ticks skips its runs; goods that a cable delivers next to it end the skipping at once; 0 turns the skipping off |
| `target_pause` | Ticks a target is skipped after it refused goods, by number of refusals in a row; the last entry repeats |
| `time_budget_micros` | Microseconds per server tick all transfers may use together; work over the limit waits for the next tick; 0 means no limit |
| `run_budget_micros` | Microseconds one run of one cable may use; a cable that would take longer moves the rest in its next run; 0 means no limit |
| `refresh_interval` | Ticks between two checks of a cable's connections; changes next to the cable are noticed at once |

A file that still holds the tables of the first release is rewritten with the current ones when the mod starts; tables you changed are kept.

The number of entries of a list minus one is the maximum number of that upgrade (at most 63). Entries must be whole
numbers; wrong entries are reported in the log and replaced by the defaults.

## Building from source

`./gradlew build` builds all loaders (jars in `versions/<version>-<loader>/build/libs`). More in
[`docs/development.md`](docs/development.md).

<!-- TODO(docs): Credits section: textures and models, the libraries and mods that are named, the licence, and where to report bugs. Your note that the mod was made with AI support belongs here or on the mod page, whichever you prefer. -->

## Bundled software

- Fabric jar: [Team Reborn Energy](https://github.com/TechReborn/Energy) 3.0.0 (MIT licence), bundled as jar-in-jar for energy transfer.

## Known gaps

- No mixins are included yet. To add them: create `vectrum.mixins.json`, list it under `mixins` in `fabric.mod.json`,
  and for Forge/NeoForge set `loom { forge { mixinConfig("vectrum.mixins.json") } }` in `build.gradle.kts`.
- Licence: `All Rights Reserved` (see `LICENSE`, same entry in the mod metadata).

# RNG Meter value

Under Appearance → RNG Meter, the tooltip and green highlight are independent and off by default. Neither requires Skyblocker or an API key. The highlight compares unrounded ratios on the current page, including ties. Other pages are not available to the client.

The numerator uses the higher available Bazaar instant-sell or lowest BIN estimate and NPC sell price, before tax. The denominator is the full XP or score requirement, regardless of stored progress. Use one reward unless Slayer lore lists amounts, in which case use the highest listed tier. The menu does not specify which tier the player plans to run.

For Crystal Nucleus and Frozen Corpses crystals, use the matching Perfect gemstone sell offer minus five Flawless gemstone sell offers before dividing by XP. Use the first order in each Hypixel `buy_summary` (the instant-buy side). Both prices must be available. Zero and negative differences count. Match only known crystals in their respective menus, using the exact custom name only when the raw ID is blank.

## Integration and data

Opening a supported reward page with either option enabled starts background reads from the [Hypixel public API](https://api.hypixel.net/) under its [caching policy](https://developer.hypixel.net/policies/). No player data or credentials are sent. The in-memory cache refreshes Bazaar orders after one minute and item resources after twelve hours. Ordinary rewards without a cached Bazaar entry can also trigger a full active auction scan, cached for ten minutes. This can use substantial bandwidth. A scan in progress can finish after closing the menu. Failed refreshes back off for two minutes. Previous prices expire after twice their refresh interval.

Use only active BIN listings, dividing starting bids by stack size. All pages must agree on the snapshot timestamp and page count. Tooltips appear as prices load. The highlight waits for the price tables needed by the page, including a complete auction snapshot when a reward needs BIN pricing. Unsupported items, missing prices and unknown dungeon costs are skipped. Auctions match base IDs, with separate keys for pet tiers, enchantment levels, and rune kinds and levels. Upgrades and pet levels are not appraised. Experimentation rewards without IDs use exact bottle names or a name and Roman level matching an existing Bazaar enchantment.

For Slayer icons without an item ID, the fallback requires an exact boss menu and reward label in the bundled table. The table uses the [NEU reward IDs](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/rngscore.json), item names and [Bazaar keys](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/bazaarstocks.json). Generic books and runes can use it only when their variant tag is absent. Labels shared by multiple rewards, such as Enchanted Book Bundle, require structured IDs.

Slayer attribute shards share a generic item ID. Resolve their single ability to a Bazaar product using the [NEU shard metadata](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/attribute_shards.json) and [Slayer reward list](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/rngscore.json). When ability data is absent, match the exact known shard name. Unknown or ambiguous attributes never use a pooled shard price.

The [RNG Meter menus](https://hypixelskyblock.wiki/w/RNG_Meter) show the floor in the title and chest tier in “Appears In”. The bundled table matches these to the base plus added cost in the normal and master loot tables on the [Catacombs floor pages](https://hypixelskyblock.wiki/w/The_Catacombs_-_Floor_VII) for I through VII. Keys use [NEU item identifiers](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/rngscore.json). Recheck the tables after loot changes. The estimate excludes unrelated drops, discounts and rerolls. Conflicting entries such as F1 Diamond Recombobulator and F4/M4 Gold Rend II are omitted.

Local tests use fictional responses, compressed auction NBT and menu fixtures. Live server behavior and other Skyblocker versions remain unverified.

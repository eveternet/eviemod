# RNG Meter value

Under Appearance → RNG Meter, the tooltip and green highlight are independent and off by default. Both require Skyblocker. The highlight compares unrounded ratios on the current page, including ties. Other pages are not available to the client.

The numerator uses the higher available Skyblocker Bazaar sell or lowest BIN estimate and NPC sell price, before tax. The denominator is the full XP or score requirement, regardless of stored progress. Use one reward unless Slayer lore lists amounts, in which case use the highest listed tier. The menu does not specify which tier the player plans to run.

For Crystal Nucleus and Frozen Corpses crystals, use the matching Perfect gemstone sell offer minus five Flawless gemstone sell offers before dividing by XP. Skyblocker exposes sell offers as the instant-buy price. Both prices must be available in its Bazaar cache. Zero and negative differences count. Match only known crystals in their respective menus, using the exact custom name only when the raw ID is blank.

## Integration and data

Checked the installed Skyblocker 6.12.0-beta.2+26.2 ItemUtils, SkyblockerStack, TooltipInfoType and NpcPriceTooltip bytecode. The optional bridge reads cached data only. Missing prices, incompatible APIs and unknown dungeon costs omit the reward. Skyblocker must have the corresponding price data enabled and loaded.

The [RNG Meter menus](https://hypixelskyblock.wiki/w/RNG_Meter) show the floor in the title and chest tier in “Appears In”. The bundled table matches these to the base plus added cost in the normal and master loot tables on the [Catacombs floor pages](https://hypixelskyblock.wiki/w/The_Catacombs_-_Floor_VII) for I through VII. Keys use [NEU item identifiers](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/blob/master/constants/rngscore.json). Recheck the tables after loot changes. The estimate excludes unrelated drops, discounts and rerolls. Conflicting entries such as F1 Diamond Recombobulator and F4/M4 Gold Rend II are omitted.

Local tests use menu fixtures. Live server behavior and other Skyblocker versions remain unverified.

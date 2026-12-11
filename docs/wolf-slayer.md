# Wolf Slayer V

The Slayer category in `/eviemod` controls the target outline and crosshair line. Both share a color and a single switch, initially off.

## Encounter identification

The client checks the visible Hypixel SkyBlock sidebar every five ticks for a tier V wolf quest and the active boss objective. It searches within 48 blocks of the player for named armor stands. An exact local owner label, a recognized mob label and a single live adult wolf must agree before tracking begins. Overlapping labels or bodies can delay acquisition until the wolves separate. Once a body is identified, its identity stays fixed as the Packmaster Soul's name tag moves to its host. Leaving the quest, disabling the setting or changing worlds clears the encounter.

The label parser accepts level and health decorations and both possessive spellings seen in player owner tags. The SkyHanni fixtures include a Packmaster Soul and a Warrior Wolf with these decorations. [Mob label and owner examples](https://github.com/hannibal002/SkyHanni/blob/004df29a92af2ef352f62f074593623dbef1ce07/src/main/java/at/hannibal2/skyhanni/data/mob/MobFilter.kt)

## Possession

While the boss is invisible, the unique closest eligible chief within 1.5 horizontal blocks of its tag gains evidence each tick. A two-SOUL particle packet within two blocks of a chief adds a stronger observation. Chiefs at one client health point or less are stunned. Evidence decays each tick, and a challenger needs a lead to displace a supported target. A tie without a previous target, expired evidence, or loss of the boss hides the indicator.

These observations and tuning come from Siroz555's CaribouStonks. eviemod implements its own tracking, settings and rendering. Automated fixtures exercise the label formats and possession rules. Live server labels and particle behavior can change. [Reference solver](https://github.com/Siroz555/CaribouStonks/tree/4dcad264da8f8ae50bc8719f4abf214a70bf6276/src/main/java/fr/siroz/cariboustonks/features/slayers/sven)

# Wolf Slayer V

The Slayer category in `/eviemod` controls the target outline and crosshair line. Both share a color and a single switch, initially off.

## Encounter identification

The client checks the visible Hypixel SkyBlock sidebar every five ticks for a tier V wolf quest and the active boss objective. It searches within 48 blocks of the player for named armor stands. An exact local owner label, a recognized mob label and a single unclaimed live wolf (adult for the boss) must agree before tracking begins. Two nearby local owner labels can overlap during possession. A competing owner or multiple unclaimed bodies delay acquisition. Once a body is identified, it stays tracked through missing or replaced holograms while its body remains in the encounter. Leaving the quest, disabling the setting or changing worlds clears the encounter.

The label parser accepts level and health decorations and both possessive spellings seen in player owner tags. The SkyHanni fixtures include a Packmaster Soul and a Warrior Wolf with these decorations. [Mob label and owner examples](https://github.com/hannibal002/SkyHanni/blob/004df29a92af2ef352f62f074593623dbef1ce07/src/main/java/at/hannibal2/skyhanni/data/mob/MobFilter.kt)

## Possession

While the boss is invisible, the unique closest eligible chief within 1.5 horizontal blocks of its tag gains evidence each tick. A two-SOUL particle packet within two blocks of a chief adds a stronger observation. Chiefs at one client health point or less are stunned. Evidence decays each tick, and a challenger needs a lead to displace a supported target. During a handoff, the line can follow the verified boss name tag above the host until evidence identifies a chief to outline. When the hologram disappears, the solver can still use the hidden boss position and soul particles to identify an owned chief.

These observations and tuning come from Siroz555's CaribouStonks. eviemod implements its own tracking, settings and rendering. Automated fixtures exercise the label formats and possession rules. Live server labels and particle behavior can change. [Reference solver](https://github.com/Siroz555/CaribouStonks/tree/4dcad264da8f8ae50bc8719f4abf214a70bf6276/src/main/java/fr/siroz/cariboustonks/features/slayers/sven)

The offline possession fixture exercises the visible → possessed → visible transition with Minecraft wolves and armor stands, overlapping ownership tags, tag replacement and another player's wolf. Run either target's `runClient` with `-PuiSmokeTest -PsvenSmokeTest`. It creates a dedicated local fixture world.

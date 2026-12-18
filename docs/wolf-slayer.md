# Wolf Slayer V

Enable the solver under Slayer in `/eviemod`. The solver draws the target’s hitbox and crosshair line in the selected color. The separate Slayer Boss Hitboxes setting is optional.

The solver ports Siroz555’s CaribouStonks Alpha Chief tracking and possession scoring. The original LGPL license and the GPL it incorporates are bundled under `licenses/`. The game adapters provide boss discovery, packet observations and rendering on both supported Minecraft versions. [Upstream implementation](https://github.com/Siroz555/CaribouStonks/tree/4dcad264da8f8ae50bc8719f4abf214a70bf6276/src/main/java/fr/siroz/cariboustonks/features/slayers/sven)

## Encounter identification

On Hypixel, the SkyBlock sidebar must show a tier V wolf quest and the active boss objective. The solver looks for the mob name inside its label. The December 11 screenshot shows three icons between the level and “Packmaster Soul”. The earlier full-label expression rejected this layout before the renderer received a target. The examples in tests use representative icon code points.

A nearby local owner stand is required when binding a boss or chief. A conflicting owner prevents that binding. The boss lookup matches an adult wolf by spawn age and distance. For a chief, the upstream solver takes the nearest live mob under the label, excluding the boss and bodies it already tracks. Metadata updates trigger discovery, and a five-tick scan retries delayed labels.

## Possession and rendering

The visible boss is the target. During possession the solver scores chiefs using horizontal proximity to the boss name tag and nearby two-SOUL packets. Stunned and removed chiefs are ineligible. Evidence decays each tick. Upstream keeps the current host until it becomes ineligible or a stronger candidate clears the switch margin. The line follows the verified boss tag while waiting for an initial host.

Run either target’s `runClient` with `-PuiSmokeTest -PsvenSmokeTest` for the offline encounter and hitbox check. The fixture checks a decorated label, possession and recovery in a Minecraft world, verifies the wolf has no glow and checks the color and extent of the orange hitbox in a captured frame. Live modpack rendering is a separate check.

## Slayer Boss Hitboxes

The separate Slayer toggle draws an outline and translucent fill around the interpolated entity bounds. With the solver off, this still shows the Wolf V hitbox without the line. Enabling both draws one box. While the host is unknown there is no box.

The behavior reference is [NoFrills BossHighlight](https://github.com/WhatYouThing/NoFrills/blob/c1923c82244b09557aed3e3764297d9a8190a627/src/main/java/nofrills/features/slayer/BossHighlight.java) and its [Slayer labels](https://github.com/WhatYouThing/NoFrills/blob/c1923c82244b09557aed3e3764297d9a8190a627/src/main/java/nofrills/misc/SlayerUtil.java). This implementation uses eviemod’s own discovery and Minecraft gizmos. For other quests, every five ticks it checks for a local owner, one timer and one matching body under each boss name. Bloodfiend assumes a version 2 NPC UUID. Inferno adds need their own ownership plate and timer. Missing or overlapping labels can suppress a highlight. The timer prefix determines the color each frame (Ashen black, Spirit white, Auric yellow, Crystal cyan). Other bosses use cyan.

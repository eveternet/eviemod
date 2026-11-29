# Hypixel Pack (3.0.1, Minecraft 26.1.2)

The new shared-settings category defaults off, including old configurations and resets.
Enabling bypasses official SkyBlock server-pack requests on Hypixel immediately and installs
the official SkyBlock pack in the active instance's resource-pack directory.
The player selects and orders it through Minecraft's normal Resource Packs screen. eviemod
never changes pack selection, options, priority or server pack preferences. Disabling stops
checks/interception and leaves the local pack and the player's selection intact.

## Discovery and files

`https://api.hypixel.net/v2/resources/packs` was checked on 2026-09-18. It supplies a
SkyBlock deployment ID and versions keyed by integer `packFormat`, SHA-1 `hash` and `url`.
The running game's client-resource format major is matched exactly; there is no nearest-format
fallback or hardcoded pack version/URL. Download URLs must be HTTPS on
`resourcepacks.hypixel.net` under `/SkyBlock/`; redirects fail closed.

New installations use the fixed filename `eviemod-hypixel.zip`. Existing installations retain
their recorded `eviemod-hypixel-<UUID>.zip` path (a one-time UUID, not a hash or version),
so their Minecraft selection ID and ordering remain intact. Updates replace the same path
after temporary-file validation; hash and deployment version live only in configuration. `config/eviemod/hypixel-pack.json` stores that filename, deployment ID, format,
URL, hash, last attempted check and pending reload. The worker verifies SHA-1 on startup/checks;
the reload path checks file identity, size and modification time without blocking on hashing.
SHA-1 verifies the API's content identity, not independent authenticity (HTTPS supplies that).

API bodies are limited to 1 MiB and archives to 256 MiB, with connect/request deadlines.
Downloads go to a temporary file in the pack directory. SHA-1, ZIP structure and bounded JSON
`pack.mcmeta` are validated before atomic replacement. Only the recorded file may be replaced;
symlinks, initial collisions and externally modified files are preserved. A deleted managed
pack can be reinstalled. There is no non-atomic replacement fallback. Unsupported filesystems
retain the old file and report failure. Temporary files are removed on ordinary failures;
a killed process can leave an inert `.tmp` file.

Pack replacement and state replacement are individually atomic, not a cross-file transaction.
A crash or disk failure between them can leave a new archive with old state. Hash verification
then prevents local reloads and refuses to overwrite the mismatch; the enabled server-pack
bypass remains active. Remove the managed ZIP (not unrelated packs) and use Check for updates to recover.
Malformed state is preserved and logged, never silently reset.

## Checks and reloads

One serial worker prevents overlapping requests. Automatic attempts are persisted before HTTP,
at most once per rolling 24 hours, including failed attempts across restart. Manual checks
bypass this deadline. Disabled installations do not start network work; an already started
check may finish. Failures leave existing packs and vanilla login available.

An unchanged hash causes no download/reload. Changed packs retain their filename and selection.
Background updates set a persistent pending flag without reloading. Each HM API location event
whose structured server type is `SKYBLOCK` is an entry opportunity (including island switches).
If the managed pack is selected, the client refreshes discovery and reloads once; unselected
packs need only discovery refresh. Manual checks apply a pending update immediately, including
one previously downloaded automatically. Successful application clears only the matching hash;
failed reloads retain the pending flag for a later entry. Resource-manager pack instances detect
when startup or a player-initiated reload already loaded the replacement, avoiding a second
reload on entry. No local pack is forcibly activated.

## Packet boundary and limitations

`HypixelServerPackMixin` targets `ClientCommonPacketListenerImpl.handleResourcePackPush`,
after `PacketUtils.ensureRunningOnSameThread`, shared by configuration and play listeners.
The setting must be enabled, the server address must be `hypixel.net` or a subdomain, and the
packet URL must be HTTPS on `resourcepacks.hypixel.net` under `/SkyBlock/`, with no explicit
port, user info or fragment. This URL boundary is shared with the local download validator.
Matching requests receive ACCEPTED, DOWNLOADED and SUCCESSFULLY_LOADED for that request ID,
without pushing anything into Minecraft's server-pack manager. Packet hashes are deliberately
ignored: changed deployment URLs/hashes, delayed API updates, startup checks, unsupported local
formats and missing/corrupt local packs do not turn off an explicitly enabled bypass. Local
download integrity checks still require the API's exact SHA-1.

Acknowledging a request does not mean its assets are loaded. The player can leave the local
pack unselected; missing or outdated local assets can produce missing or outdated visuals until
the pack is updated and selected. The existing daily/manual update and pending-reload behavior
is independent of interception. No extra toggle or settings migration is needed; the existing
opt-in is preserved and missing/reset settings remain off.

Disabled settings, malformed settings, unknown pack URLs and proxies/custom hostnames retain
vanilla handling. The adapter does not cancel unrelated pop-all operations or remove already-active
server packs. Enable before connecting (or reconnect after enabling) to avoid an already-loaded
server pack. The URL ownership convention comes from the existing Hypixel API integration;
an unrecognized future host/path will require an adapter update.

The reported client log showed both a selected local eviemod Hypixel pack and a server pack,
then a later disconnect saying the server requires a custom resource pack. It did not include
the offered URL/hash, so it confirms vanilla handling occurred, not the precise failed gate.

Regression fixtures cover discovery, persistence, attempts, integrity failures, interruptions,
file ownership and safe replacement. Local compilation/fixtures do not prove live Hypixel
acceptance, server-transfer behavior or visual reload behavior. Recheck the packet hook and
resource-pack format API on Minecraft upgrades; recheck API schema and request identity if
Hypixel changes its deployment behavior.

## Local validation

`./gradlew build :uiTestClasses :eviemod-26.2:uiTestClasses -PuiSmokeTest --offline` passed
both builds, fixture compilation and all 456 tests (228 per target). Artifact verification
also passed. Policy regressions cover changed deployment URLs, opt-out, unrelated servers and
unknown/malformed URLs; existing storage tests retain SHA-1, file ownership and failure coverage.

Both `:runClient` and `:eviemod-26.2:runClient` with `-PuiSmokeTest -PpackCapture --offline`
passed the offline Minecraft fixture: the category has exactly the enable toggle and update
action, renders with the feature off, and the common packet listener loads with the mixin
applied. The fixture checks the actual setting with an uninstalled deployment, verifies disabled
and unrelated-server requests are not bypassed, then restores the setting without saving it.
It captures `run/screenshots/texture-pack-bypasser.png` and exits without joining a server.
These checks do not exercise a live Hypixel login or assert live server acceptance.

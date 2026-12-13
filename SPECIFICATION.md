# Technical Specification: HunterAndHider Minecraft Plugin for Paper 1.21.11

## 1. General Overview

Develop a complete server-side HunterAndHider plugin for Minecraft Java Edition 1.21.11.

The plugin implements the Hide and Seek game mode with two teams:

- **Hunters** — pursue and detect players on the opposing team.
- **Hiders** — hide and use decoy traps and special abilities to evade Hunters.

### Mandatory Technical Requirements

- Server platform: Paper 1.21.11.
- Programming language: Java 21.
- Use the Paper API and Bukkit API.
- Do not use NMS or directly interfere with Minecraft internals.
- Do not use ProtocolLib, PacketEvents, or other packet libraries.
- Do not use Citizens or third-party NPC systems.
- Do not use Fabric, Forge, NeoForge, or other client-side modifications.
- Do not use resource packs, shaders, or custom textures.
- Do not require players to install additional files or software.
- All mechanics must work using a regular server plugin only.
- Game balance must be configurable through YAML.

**Core principle:** the plugin must be as self-contained as possible. The only mandatory dependencies are Paper 1.21.11 and Java 21.

If a mechanic cannot be implemented in its original form through the standard API, implement the closest possible alternative without third-party dependencies. Do not attempt to bypass this restriction using NMS, packets, or client modifications.

---

# 2. Project Architecture

Split the project into independent modules.

Suggested structure:

```text
HunterAndHider/
├── src/main/java/
│   └── ru/server/hunterandhider/
│       ├── HunterAndHider.java
│       ├── game/
│       │   ├── GameManager.java
│       │   ├── GameState.java
│       │   ├── RoundManager.java
│       │   └── PlayerStateManager.java
│       ├── team/
│       │   ├── TeamManager.java
│       │   ├── TeamType.java
│       │   └── TeamMenu.java
│       ├── ability/
│       │   ├── AbilityManager.java
│       │   ├── DecoyService.java
│       │   ├── TrapService.java
│       │   ├── BlindnessService.java
│       │   └── DamageBoostService.java
│       ├── hunter/
│       │   ├── HunterSpeedService.java
│       │   └── HunterSpeedState.java
│       ├── effects/
│       │   ├── HeartbeatService.java
│       │   ├── FreezeStressService.java
│       │   └── EffectManager.java
│       ├── item/
│       │   ├── CustomItemFactory.java
│       │   ├── ItemType.java
│       │   └── ItemListener.java
│       ├── listener/
│       │   ├── PlayerListener.java
│       │   ├── DamageListener.java
│       │   ├── InventoryListener.java
│       │   └── EntityListener.java
│       ├── command/
│       │   └── MainCommand.java
│       ├── config/
│       │   ├── ConfigManager.java
│       │   └── MessageManager.java
│       └── util/
│           ├── LocationUtil.java
│           ├── CooldownManager.java
│           └── CleanupManager.java
├── src/main/resources/
│   ├── plugin.yml
│   ├── config.yml
│   └── messages.yml
├── build.gradle
└── README.md
```

The structure may be changed if doing so improves the architecture.

## 2.1. Main Class

`HunterAndHider.java`

Responsible for:
- Initializing managers.
- Registering events.
- Registering commands.
- Loading the configuration.
- Starting centralized schedulers.
- Checking the plugin state.
- Correctly shutting down all tasks when the plugin is disabled.

Main methods:

```java
onEnable()
onDisable()
initializeManagers()
registerListeners()
registerCommands()
```

## 2.2. GameManager.java

The central game-mode manager.

Stores:
- The current game status.
- The list of Hunters.
- The list of Hiders.
- The list of players waiting to be assigned.
- Participant states.
- The round start time.

Game states:

```java
WAITING
RUNNING
STOPPED
```

Main methods:

```java
startGame()
stopGame()
isGameRunning()
getGameState()
getActiveHunters()
getActiveHiders()
getPlayersByTeam()
```

---

# 3. Team System

Create two teams:

- Hunters — seekers.
- Hiders — players who hide.

Players choose their own team through a GUI, while the administrator controls team assignment and the start of the round.

## 3.1. Team Selection GUI

Implement the menu using the Bukkit Inventory API.

The menu must display:
- Team name.
- Number of members.
- Maximum capacity.
- The player's current team.

Methods:

```java
openMenu(Player player)
createMenu()
handleMenuClick(InventoryClickEvent event)
selectTeam(Player player, TeamType team)
updateTeamCounters()
```

Restrictions:
1. A player may choose a team independently before the round starts.
2. Changing teams during a game is prohibited.
3. An administrator may forcibly assign a player to a team.
4. An administrator may disable self-selection.
5. Maximum team capacity must be configurable.

## 3.2. TeamManager.java

Methods:

```java
assignPlayer(UUID playerId, TeamType team)
removePlayer(UUID playerId)
getPlayerTeam(UUID playerId)
getTeamPlayers(TeamType team)
isPlayerInTeam(UUID playerId, TeamType team)
canPlayerJoinTeam(UUID playerId, TeamType team)
```

Use UUIDs to identify players.

---

# 4. Round System

Rounds are started and ended manually by an administrator.

## 4.1. Starting a Round

When a round starts:
1. Check that no game is currently running.
2. Check that both teams have participants.
3. Check that spawn points are configured.
4. Set the game state to `RUNNING`.
5. Save the original inventories, equipment, game modes, and player states.
6. Teleport the teams to their respective spawn points.
7. Give players their ability items.
8. Initialize game timers.
9. Send a game-start message.

Spawn points:
- `lobby-spawn`
- `hunter-spawn`
- `hider-spawn`

## 4.2. Ending a Round

When a round ends:
1. Set the game state to `STOPPED`.
2. Stop game timers.
3. Remove all decoys.
4. Remove all traps.
5. Remove all temporary entities.
6. Remove effects granted by the plugin.
7. Stop heartbeat sounds.
8. Reset the freezing effect.
9. Remove temporary ability items.
10. Restore saved inventories and equipment.
11. Return participants to the lobby.
12. Clear temporary data.

Do not implement automatic game termination. A round ends only when an administrator issues the relevant command.

## 4.3. RoundManager.java

Methods:

```java
initializeRound()
startRound()
endRound()
savePlayerSnapshots()
restorePlayerSnapshots()
teleportPlayers()
giveTeamItems()
cleanupRound()
```

Handle players leaving and reconnecting.

---

# 5. Hider Ability No. 1 — Decoy

Create an item that allows a Hider to place a stationary visual decoy on the map that imitates a player.

**Important technical limitation:** without an NPC system, network packets, or NMS, it is impossible to create a full copy of a player entity with that player's skin using the standard Bukkit API.

Therefore, implement the visual imitation using standard Minecraft entities.

## 5.1. Appearance

Use an ArmorStand with the following settings enabled:
- Visible arms.
- A suitable pose.
- Armor.
- An item in the main hand.
- An item in the off hand, if possible.

To improve similarity:
- Use an invisible or partially visible base model, depending on the selected equipment-rendering method.
- Adjust the head, arms, and body positions.
- Copy the player's available equipment.

The result must have the most convincing player-like silhouette possible.

Do not claim that an ArmorStand copies a player's skin: it does not reproduce the individual skin texture or skin model.

## 5.2. Placement

The player activates the item by right-clicking.

Place the decoy on the surface of the block the player is looking at.

Before placement, check:
- Whether a suitable surface exists.
- Whether there is enough free space.
- Whether the coordinates belong to the game area.
- Whether the placement intersects with other game objects.

## 5.3. Behavior

The decoy:
- Is visible to Hunters.
- Does not move.
- Has no AI.
- Deals no damage.
- Is not considered a player.
- Is not included in any team.
- Does not interact with game mechanics as a real player would.

When a Hunter hits the decoy, it disappears.

When it disappears, playing a block-breaking sound and spawning visual particles is allowed.

Use `PersistentDataContainer` to mark created ArmorStands.

## 5.4. Restrictions

```yaml
decoy:
  enabled: true
  max-active-per-player: 1
  lifetime-seconds: 30
  cooldown-seconds: 60
  disappear-on-hit: true
```

Remove all created objects when the round ends.

---

# 6. Hunter Ability No. 1 — Detection Traps

Create a trap item that is given to Hunters.

The trap type is a detection area.

## 6.1. Placement

The Hunter activates the item by right-clicking a block.

A trap with a specified detection radius is created at the selected position.

The trap must not modify the actual world block.

Create `TrapData` containing:
- Creator UUID.
- Location.
- Radius.
- Placement time.
- Removal time.
- Active status.

## 6.2. Detection

Use a centralized scheduler.

Every 5 ticks:
1. Get the list of active traps.
2. Find Hiders in the same world.
3. Calculate distances.
4. Trigger the trap when a Hider enters its radius.
5. Apply the glowing effect to the detected player.
6. Set the trap state to `TRIGGERED`.
7. Remove the one-use trap.

Use `distanceSquared()`.

## 6.3. Glowing Effect

Use the vanilla `Glowing` effect for 5 seconds.

Since per-player visibility of this effect cannot be guaranteed without network packets, use standard Bukkit/Paper behavior: the glowing effect will be visible to all players.

This simplification is acceptable.

## 6.4. Configuration

```yaml
trap:
  enabled: true
  starting-amount: 2
  detection-radius: 4.0
  glow-duration-seconds: 5
  lifetime-seconds: 120
  check-interval-ticks: 5
  one-time-use: true
```

---

# 7. Hunter Mechanic — Speed Accumulation

If an active Hunter goes a long time without successfully hitting a Hider, that Hunter gradually receives increased movement speed.

## 7.1. Core Logic

This mechanic works only when exactly one active player is on the Hunters team.

If there is more than one Hunter, the mechanic is completely disabled.

When there is exactly one Hunter:
- After 60 seconds without a successful hit — Speed I.
- After the next 60 seconds — Speed II.
- After the next 60 seconds — Speed III.
- The level continues increasing every 60 seconds thereafter.

The initial maximum is Speed V.

## 7.2. Reset After a Hit

When a Hunter successfully hits a Hider:
1. Immediately reset the speed granted by this system.
2. Reset the accumulation timer.
3. Start a 300-second delay.
4. After 300 seconds, grant Speed I.
5. Continue increasing the level every 60 seconds thereafter.

Use `EntityDamageByEntityEvent`.

A hit counts only if:
- The attacker is an active Hunter.
- The target is an active Hider.
- The event is not cancelled.
- The final damage is greater than zero.

Hits against decoys must not affect the timer.

## 7.3. Multiple Hunters

If there is more than one active Hunter:
- Remove the speed boost granted by this system.
- Stop accumulation.
- Do not grant new levels.

If the number of Hunters returns to exactly one, start a new 60-second waiting interval.

## 7.4. Implementation

Create `HunterSpeedService` and `HunterSpeedState`.

Methods:

```java
startSpeedTracking(Player hunter)
stopSpeedTracking(Player hunter)
onSuccessfulHit(Player hunter, Player hider)
resetSpeed(Player hunter)
updateSpeedLevel(Player hunter)
removePluginSpeedEffect(Player hunter)
checkHunterCount()
```

Do not remove Speed effects from other sources that are not owned by the plugin.

---

# 8. Heartbeat and Visual Stress Using the Freezing Effect

As a Hunter approaches a Hider, two effects must become stronger:

1. Heartbeat sound.
2. Minecraft's freezing visual effect.

Do not use custom shaders, resource packs, or client-side mods.

## 8.1. Distance Calculation

Create `HeartbeatService`.

For each Hider, find the nearest active Hunter in the same world.

The initial detection radius is 20 blocks.

Both effects are disabled when no Hunter is within 20 blocks.

Approximate intensity:

| Distance | Intensity |
|---|---|
| More than 20 blocks | No effect |
| 15–20 blocks | Low |
| 10–15 blocks | Moderate |
| 5–10 blocks | High |
| 3–5 blocks | Very high |
| Less than 3 blocks | Maximum |

Ensure that intensity changes smoothly.

## 8.2. Heartbeat

Use the vanilla sound:

`ENTITY_WARDEN_HEARTBEAT`

The sound must:
- Start when a Hunter enters the 20-block radius.
- Become faster as the Hunter approaches.
- Become louder as the Hunter approaches.
- Stop when the Hunter moves away.

Settings:

```yaml
heartbeat:
  enabled: true
  detection-radius: 20.0
  max-intensity-distance: 3.0
  max-interval-ms: 1200
  min-interval-ms: 350
  min-volume: 0.15
  max-volume: 1.0
  sound: ENTITY_WARDEN_HEARTBEAT
```

Play the sound individually for each Hider.

Do not start separate infinite tasks for each player.

## 8.3. Visual Stress Using Freezing

Use only Minecraft's vanilla freezing mechanic.

As a Hunter approaches a Hider, gradually increase the freezing effect.

For implementation, use the player freezing-state mechanisms available in the Paper API, specifically `Player#setFreezeTicks(int)` and `Player#getFreezeTicks()`.

Before implementation, check the current Paper 1.21.11 documentation and the behavior of these methods.

### Intended Logic

- At a distance greater than 20 blocks, there is no freezing effect.
- As a Hunter approaches within 20 blocks, Freeze Ticks gradually increase.
- At a distance of 10 blocks, the visual effect becomes noticeable.
- At a distance of 5 blocks, the effect becomes intense.
- At a distance of less than 3 blocks, maximum intensity is reached.

Gradually change the number of Freeze Ticks instead of setting the maximum value instantly.

**Important:** vanilla Minecraft freezing produces the characteristic icy screen vignette. This effect must be used instead of custom post-processing.

### Damage Restriction

Normal Minecraft freezing can deal damage when the corresponding in-game conditions are reached.

Damage from freezing caused by this mechanic must be completely prevented.

Implement a safe approach:
- Track this game effect separately.
- Prevent freezing damage caused by the stress system.
- Do not allow this mechanic to kill a player.
- Do not cancel ordinary damage from other sources.

### State Management

Create `FreezeStressService`.

Methods:

```java
updateStress(Player hider, double nearestHunterDistance)
calculateFreezeIntensity(double distance)
applyFreezeStress(Player hider, int freezeTicks)
clearFreezeStress(Player hider)
restorePreviousFreezeState(Player hider)
```

Take the player's original Freeze Ticks value into account if it has already been changed by another game mechanic.

Do not reset freezing state owned by another mechanic unless necessary.

### Restrictions

```yaml
stress:
  enabled: true
  detection-radius: 20.0
  max-intensity-distance: 3.0
  max-freeze-ticks: 120
  transition-speed: 4
  prevent-freezing-damage: true
```

These values are initial values and must be adjusted after testing.

If the standard API does not allow stress-induced freezing to be safely separated from natural freezing, implement a separate state-tracking system and cancel only the damage associated with this mechanic.

Do not globally cancel all freezing events.

## 8.4. Cleanup

When the Hunter leaves the detection radius:
- Gradually decrease Freeze Ticks.
- Stop the heartbeat sound.
- Restore the player's original freezing state.
- Do not leave the visual effect active after the round ends.

---

# 9. Hider Ability — Speed I After Taking Damage

When a Hider takes actual damage, that player automatically receives Speed I for 3 seconds.

Use:

`EntityDamageEvent`

Check that:
- The player belongs to Hiders.
- The game state is `RUNNING`.
- The event is not cancelled.
- The final damage is greater than zero.

Parameters:
- Speed I.
- Duration: 60 ticks.
- Particles disabled.

Method:

```java
applyDamageSpeed(Player player)
```

If the player already has a stronger Speed effect from another source, do not replace it with a weaker effect.

Configuration:

```yaml
hider-damage-boost:
  enabled: true
  amplifier: 0
  duration-seconds: 3
  show-particles: false
  show-icon: true
```

---

# 10. Hider Ability — Blindness for Hunters

Each Hider may blind all Hunters within a 5-block radius once per round.

## 10.1. Activation

The player uses a special item.

The plugin:
1. Gets the Hider's coordinates.
2. Finds all active Hunters in the same world.
3. Checks the distance to each Hunter.
4. Selects all players within a 5-block radius.
5. Applies Blindness.

If there are multiple Hunters, all of them within the radius are blinded.

## 10.2. Effect

Use:

`PotionEffectType.BLINDNESS`

Parameters:
- Blindness I.
- Duration: 10 seconds.
- Particles disabled.

## 10.3. Restrictions

- One use per player per round.
- The item disappears after successful activation.
- If there are no Hunters nearby, the ability is not consumed.
- The ability is restored at the beginning of the next round.

Create `BlindnessService`.

Methods:

```java
activateBlindness(Player hider)
findHuntersInRadius(Player hider)
applyBlindness(Player hunter)
hasUsedAbility(UUID playerId)
markAbilityUsed(UUID playerId)
resetAbility(UUID playerId)
```

Configuration:

```yaml
blindness:
  enabled: true
  radius: 5.0
  duration-seconds: 10
  uses-per-round: 1
```

---

# 11. Special Item System

All abilities must be granted as separate Minecraft items.

### Decoy
- Available to Hiders.
- Creates a stationary ArmorStand equipped with the player's equipment.
- Has a lifetime and cooldown.

### Trap
- Available to Hunters.
- Creates a detection area.
- Has a limited number of uses.

### Blindness
- Available to Hiders.
- Usable once per round.
- Blinds all Hunters within the radius.

Use `PersistentDataContainer` and `NamespacedKey`.

Create `CustomItemFactory`.

Methods:

```java
createDecoyItem()
createTrapItem()
createBlindnessItem()
identifyCustomItem(ItemStack item)
isCustomItem(ItemStack item, ItemType type)
```

Do not identify items solely by their display name or Lore.

---

# 12. Administrator Commands

Main command:

`/hs`

Alias:

`/hideandseek`

Supported commands:

| Command | Purpose |
|---|---|
| `/hs` | Open the team selection menu |
| `/hs join` | Open the team selection menu |
| `/hs team set <player> <team>` | Assign a team |
| `/hs team remove <player>` | Remove a player from a team |
| `/hs teams` | View team rosters |
| `/hs start` | Start a round |
| `/hs end` | End a round |
| `/hs setspawn lobby` | Set the lobby spawn point |
| `/hs setspawn hunter` | Set the Hunters' spawn point |
| `/hs setspawn hider` | Set the Hiders' spawn point |
| `/hs status` | Show the game status |
| `/hs reload` | Reload the configuration |
| `/hs give <player> <item>` | Give an ability item |
| `/hs cleanup` | Remove temporary objects |

Add Tab Completion and permission checks.

---

# 13. Configuration

All game balance settings must be controlled through `config.yml`.

```yaml
settings:
  language: ru
  debug: false

teams:
  max-hunters: 10
  max-hiders: 30
  allow-player-selection: true
  allow-team-switch-during-round: false
  friendly-fire: false

round:
  manual-start: true
  manual-end: true
  lobby-spawn: null
  hunter-spawn: null
  hider-spawn: null

decoy:
  enabled: true
  max-active-per-player: 1
  lifetime-seconds: 30
  cooldown-seconds: 60
  disappear-on-hit: true

trap:
  enabled: true
  starting-amount: 2
  detection-radius: 4.0
  glow-duration-seconds: 5
  lifetime-seconds: 120
  check-interval-ticks: 5

hunter-speed:
  enabled: true
  requires-exactly-one-hunter: true
  initial-delay-seconds: 60
  after-hit-delay-seconds: 300
  increase-interval-seconds: 60
  max-level: 5

heartbeat:
  enabled: true
  detection-radius: 20.0
  max-intensity-distance: 3.0
  max-interval-ms: 1200
  min-interval-ms: 350
  min-volume: 0.15
  max-volume: 1.0

stress:
  enabled: true
  detection-radius: 20.0
  max-intensity-distance: 3.0
  max-freeze-ticks: 120
  transition-speed: 4
  prevent-freezing-damage: true

hider-damage-boost:
  enabled: true
  amplifier: 0
  duration-seconds: 3

blindness:
  enabled: true
  radius: 5.0
  duration-seconds: 10
  uses-per-round: 1
```

On load, validate:
- Allowed value ranges.
- Value types.
- Coordinate validity.
- Presence of required parameters.

If an error occurs, use a safe default value and log a warning.

---

# 14. Optimization

The following requirements are mandatory:

1. Use centralized schedulers.
2. Do not create infinite tasks per player unless necessary.
3. Do not perform expensive calculations inside `PlayerMoveEvent`.
4. Use `distanceSquared()`.
5. Do not load chunks to search for traps and decoys.
6. Remove all temporary entities when a round ends.
7. Do not retain references to disconnected players.
8. Do not access the Bukkit API from unsuitable asynchronous threads.
9. Minimize the frequency of Freeze Ticks updates.
10. Avoid excessive load when processing a large number of players simultaneously.

---

# 15. Error Handling

Handle the following cases:

- A player disconnects during a round.
- A player reconnects.
- A player dies.
- The number of Hunters changes.
- A temporary ArmorStand is removed.
- A chunk is unloaded.
- A round ends while an ability is active.
- A player attempts to use an item belonging to the wrong team.
- An ability is used outside an active round.
- Invalid coordinates.
- The configuration is reloaded.
- The server shuts down.

Mark all temporary objects using `PersistentDataContainer`.

When the plugin is disabled, clean up temporary entities and tasks.

---

# 16. Testing

Test all mechanics on a real Paper 1.21.11 server.

### Teams
- Team selection.
- Team capacity limits.
- Team-switching restriction during a round.
- Administrator team assignment.

### Decoys
- Correct placement.
- Equipment display.
- Stationary behavior.
- Removal when hit.
- Maximum active count.
- Removal when the round ends.

### Traps
- Placement.
- Detection radius check.
- Triggering.
- Glowing effect.
- Removal after activation.

### Hunter Speed
- Speed I after 60 seconds.
- Level increase every 60 seconds.
- Reset after a successful hit.
- 300-second delay.
- Mechanic disabled when there are multiple Hunters.
- Mechanic re-enabled when only one Hunter remains.

### Heartbeat
- No sound outside the detection radius.
- Gradual increase in frequency.
- Increase in volume.
- Stops when the Hunter moves away.
- Individual playback.

### Freezing
- Effect starts when a Hunter approaches.
- Freeze Ticks increase gradually.
- Icy screen vignette appears.
- Maximum intensity at minimum distance.
- Effect gradually stops.
- No damage caused by the stress mechanic.
- Original player state is restored correctly.

### Taking Damage
- Speed I for 3 seconds.
- No effect when the damage event is cancelled.
- No effect for Hunters.

### Blindness
- 5-block radius.
- All Hunters in range are blinded.
- 10-second duration.
- One use per round.
- Restored in the next round.

### Ending a Round
- All temporary objects are removed.
- Effects are cleared.
- Timers are stopped.
- Inventories are restored.
- Players are returned to the lobby.
- Another round can be started.

---

# 17. Final Deliverables

Provide:

1. Complete source code.
2. Compiled JAR file.
3. `build.gradle` or `pom.xml`.
4. `plugin.yml`.
5. `config.yml`.
6. `messages.yml`.
7. `README.md` with installation and configuration instructions.
8. Description of all commands and permissions.
9. Test results.

**Critical requirement:** the project must build and run without third-party dependencies other than the Paper platform and Java 21.

Do not leave TODOs, empty methods, demo stubs, or non-working mechanics.

If the original mechanic cannot be implemented using the standard Paper API, use the closest possible vanilla alternative and explicitly document the difference.

The highest priorities are stability, performance, compatibility with Paper 1.21.11, and correct interaction between all game mechanics.

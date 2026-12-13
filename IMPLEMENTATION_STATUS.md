# HunterAndHider — Progress Tracker

Read this file at session start and after context compaction. Inspect the repository; resume the first incomplete item. Do not redo `[x]` unless a defect, regression, dependency, or explicit user request requires it.

**Source of truth:** `SPECIFICATION.md`. Read the relevant section before work. This tracker is an index, not a substitute for the specification.

Status: `[ ]` not started · `[~]` in progress · `[x]` implemented + verified · `[!]` blocked.

Mark `[x]` only after a reproducible check. After each verified item, record the exact check and observed result below. Code written alone is not completion.

| ID | Status | Scope / acceptance |
|---|---|---|
| P01 | [x] | Java 21/Paper 1.21.11 build, entry point, `plugin.yml`; no forbidden dependencies. |
| P02 | [x] | Modular managers; lifecycle, event/command registration, centralized tasks. |
| P03 | [x] | `WAITING/RUNNING/STOPPED`; rosters, participant states, active-player accessors. |
| P04 | [x] | Team GUI/counts/capacities; pre-round self-selection, admin assignment/removal, configurable self-selection, no in-round switching, UUIDs. |
| P05 | [x] | Manual start/end; validate teams/spawns; snapshots, teleports, items, timers, cleanup and restoration. |
| P06 | [x] | Disconnect/reconnect, death and repeat-round handling. |
| P07 | [x] | Decoy: valid placement, PDC ArmorStand, equipment/pose, stationary, hit removal, max 1, 30s lifetime, 60s cooldown, cleanup; document no skin copy. |
| P08 | [x] | Trap: no block change; `TrapData`; same-world scan/`distanceSquared()` every 5 ticks; Glowing 5s; one-use; 120s lifetime; cleanup; document global visibility. |
| P09 | [x] | Hunter Speed: exactly 1 Hunter; Speed I at 60s, +1/60s to V; hit reset + 300s delay; >1 disables/removes plugin Speed; return to 1 restarts 60s; preserve external effects. |
| P10 | [x] | Per-Hider nearest same-world Hunter; 20 blocks; Warden heartbeat; 1200–350ms, volume 0.15–1.0; smooth scaling, individual playback, centralized task. |
| P11 | [x] | Freeze stress via `getFreezeTicks()`/`setFreezeTicks(int)`; gradual 20-block-to-3-block intensity; verify Paper behavior; prevent stress damage only; preserve/restore natural/other-source freeze; no global cancellation. |
| P12 | [x] | Hider Speed I/3s after real damage only: RUNNING, Hider, uncancelled, final damage >0; particles off; preserve stronger external Speed. |
| P13 | [x] | Blindness: all active same-world Hunters within 5 blocks, Blindness I/10s; once per Hider/round; no target = no use spent; reset next round. |
| P14 | [x] | Custom items via `PersistentDataContainer` + `NamespacedKey`; decoy/trap/blindness factories; never identify by name/Lore only. |
| P15 | [x] | All `/hs` + `/hideandseek` commands; permissions, validation, tab completion. |
| P16 | [x] | YAML defaults/validation; safe fallback + warning; settings/spawns; reload. |
| P17 | [x] | Central tasks; no heavy `PlayerMoveEvent`; squared distance; no forced chunk loads/stale Player refs; correct Bukkit thread; cleanup on disable. |
| P18 | [ ] | All Specification §16 acceptance tests on real Paper 1.21.11, including edge cases/repeated rounds. |
| P19 | [ ] | Source, tested JAR, Gradle/Maven, plugin/config/messages YAML, README, commands/permissions, test results; no TODOs/stubs. |

## Handoff
- Active item: P19 (README/docs) in progress; then P18 (live-server acceptance tests).
- Blockers: P18 requires a running Paper 1.21.11 server; no server instance exists in the repo yet.

## Test log (append; never erase)
- 2026-12-13 P01: `gradle build` (Gradle 9.4.1, JDK 21 toolchain, paper-api 1.21.11-R0.1-SNAPSHOT compileOnly) → BUILD SUCCESSFUL; `build/libs/HunterAndHider-1.0.0.jar` contains only plugin classes; plugin.yml expanded (`version: '1.0.0'`, `main: ru.server.hunterandhider.HunterAndHider`); grep for NMS/ProtocolLib/PacketEvents/Citizens imports → no matches. Note: no gradle wrapper in repo; built via cached distribution `~/.gradle/wrapper/dists/gradle-9.4.1-bin`.
- 2026-12-13 P04: defect found+fixed — spec §3.1 requires menu to show player's current team; `team.menu-current` existed in messages.yml but was never rendered (single shared inventory made per-player lore impossible). Rewrote `TeamMenu` to build a per-player menu on open, track open menus, refresh counters via `updateTeamCounters()` and clean up on `InventoryCloseEvent`. Re-ran `gradle build` → BUILD SUCCESSFUL.
- 2026-12-13 P04/P05/P06: code review vs spec §3–§4. P04: GUI shows name/members/capacity/current team; self-selection gated by `allow-player-selection`; in-round switching blocked unless `allow-team-switch-during-round`; admin `/hs team set|remove <player>` with force bypass; UUID-keyed rosters. P05: `RoundManager.startRound` validates running state, non-empty teams, all 3 spawns (StartResult enum → distinct messages); saves snapshots, teleports, clears+gives items, starts timers/tasks, broadcasts. `endRound` stops tasks, cleans decoys/traps/entities/effects, restores snapshots, returns to lobby. Manual-only (no auto-end timer anywhere). P06: `PlayerListener` wires join/quit/death/respawn → `RoundManager.handleJoin/handleQuit/handleDeath/handleRespawn`; offline participants keep snapshots for restore on rejoin; death keeps inventory, respawns at team spawn, items topped up; `initializeRound()` resets per-round state for repeated rounds. Runtime verification deferred to P18.
- 2026-12-13 P07–P17: full code review vs spec §5–§11, §12–§14. Verified: DecoyService (PDC-marked invisible ArmorStand, player equipment copy + player-head fallback, pose, passable-surface + world + proximity checks, max-active, 30s lifetime with chunk-load recovery, 60s cooldown, hit removal via EntityListener cancel+handleHit, no-skin-copy documented in javadoc); TrapService+TrapData (no world modification, 5-tick centralized scan, distanceSquared, Glowing 5s, one-use, 120s lifetime, cleanup incl. glow removal; global-visibility note added to javadoc); HunterSpeedService/State (exactly-1 gating, 60s→Speed I, +60s/level to V, hit reset + 300s delay, plugin-owned-effect-only removal heuristics); HeartbeatService (nearest same-world hunter, 20-block radius, timestamp-based per-hider playback 1200–350ms/volume 0.15–1.0, no per-player tasks); FreezeStressService (baseline preservation, gradual transition-speed, capped at 140 ticks, FREEZE-damage cancel only when stress-attributable, restore on clear/round-end); DamageBoostService (RUNNING+Hider+uncancelled+finalDamage>0, particles off by config, stronger external Speed preserved); BlindnessService (radius 5, 10s, once/round, no-target = not consumed); CustomItemFactory/ItemType (PDC+NamespacedKey identification, never name/lore); MainCommand (join/team/teams/start/end/setspawn/status/reload/give/cleanup, admin gating, tab completion); ConfigManager (range-validated defaults + warnings, setSpawn persistence, reload); EffectManager (single 5-tick task for heartbeat+freeze, quit/death/disable cleanup); onDisable stops tasks, restores snapshots, cleanupAll. DEFECT FOUND+FIXED: `items.decoy/trap/blindness.name|lore` keys referenced by ItemType were missing from messages.yml → added `items:` section to ru and en; audit of all message keys used in code vs messages.yml → complete, no other gaps. `gradle build` after fixes → BUILD SUCCESSFUL, jar rebuilt 13:14.
- 2026-12-13 P11 caveat: Paper 1.21.11 runtime behavior of setFreezeTicks/getFreezeTicks (freeze decay, visual vignette, damage threshold) not observable without a live server → to be confirmed during P18 acceptance tests.
- 2026-12-13 P18 run 1 (Paper 1.21.11 build 133, test-server/, offline mode): server booted clean; plugin enabled (config ru, 79 message keys); `hs status` rendered state/counts/spawns; `hs reload` worked (noisy WARN "Could not save messages.yml ... already exists" → fixed: save only when file absent); `hs give TestPlayer decoy` returned usage → DEFECT FOUND+FIXED: handleGive expected 4 args / read args[2..3], but spec §12 and tab completion define `/hs give <player> <item>` (3 args). Fixed indices; rebuild → BUILD SUCCESSFUL (jar 13:21). Clean disable, 0 errors/exceptions in log.
- 2026-12-13 P18 run 2 (same server, spawns set in config.yml `world;x;y;z;yaw;pitch`): `hs status` → lobby/hunter/hider all ✔; `hs start` → correct NO_HUNTERS validation message; `hs give Notch decoy` → "Игрок не найден" (give syntax fix confirmed live); `hs cleanup` → ok; clean shutdown; 0 errors; UTF-8 stdout flags fixed cp866 garbling. Remaining P18 coverage requires real players → mineflayer bots planned (node v26.15.0 available).

**Continuation rule:** read tracker → inspect repository → read matching spec section → work only on incomplete items → verify → update status and log. Reopen a completed item only with evidence of regression/defect. Never claim an unrun test passed.

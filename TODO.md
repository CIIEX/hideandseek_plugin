# TODO — HunterAndHider (промежуточное состояние на 2026-12-15)

Плагин «Прятки» для Paper 1.21.11 (Java 21). Авторитетные требования — `SPECIFICATION.md` (§16 = acceptance-тесты P18). Трекер — `IMPLEMENTATION_STATUS.md`. Правила — `AGENTS.md`.

> **Handoff-заметка:** фиксы сессии ревью 2026-12-14 перенесены в этот проект 2026-12-15 (исходное ревью §5–§16 проведено в удалённой workspace-сессии). Найденные баги исправлены, jar пересобран. Осталось ТОЛЬКО живое прогонное тестирование на Paper-сервере (P18) и финальная упаковка (P19). Живой сервер в этой сессии НЕ поднимался. Ниже — что проверено, что исправлено и что осталось, с указанием файлов.

## Что уже сделано (P01–P17 — реализовано и проверено)

- **P01–P03**: сборка Gradle 9.4.1 + JDK 21 (paper-api 1.21.11-R0.1-SNAPSHOT, compileOnly, без запрещённых зависимостей); точка входа, `plugin.yml`; модульные менеджеры; состояния WAITING/RUNNING/STOPPED.
- **P04–P06**: GUI команд/счётов (per-player меню); admin-назначение; валидация старта/финиша раунда, снапшоты, телепорты, выдача предметов, таймеры, очистка; обработка disconnect/reconnect/death/повторных раундов.
- **P07–P13**: приманка, ловушка, Speed охотника, heartbeat Warden, freeze-stress, Hider Speed после урона, Blindness.
- **P14–P17**: кастомные предметы через PDC+NamespacedKey; все команды `/hs` + `/hideandseek` с правами и табами; YAML defaults/валидация/reload; центральные задачи; очистка при disable.
- **P18 run 1–2 (console)** и **runs 3–19 (боты)** — см. test log в `IMPLEMENTATION_STATUS.md`.
- **Артефакт**: `HunterAndHider-1.0.0.jar` (96 944 байта) — чистая сборка **без TEMP DEBUG**, заменён в корне; идентичен `build/libs/HunterAndHider-1.0.0.jar`.

## Исправленные баги (сессия ревью 2026-12-13/14, перенесено 2026-12-15)

1. **`item/ItemListener.java` — блокер P18 (ПКМ по предметам не работал).**
   Было `@EventHandler(priority = HIGH, ignoreCancelled = true)`. В Bukkit `PlayerInteractEvent.isCancelled()` == `useInteractedBlock() == Result.DENY`: true для любого RIGHT_CLICK_AIR и когда сервер заранее запрещает использование блока (Run-15: `useItemInHand=DEFAULT`, `useInteractedBlock=DENY` на LOWEST). Использование предмета при этом разрешено, но `ignoreCancelled=true` пропускал обработчик → способности молчали. **Фикс:** убран `ignoreCancelled`; выход только при явном `event.useItemInHand() == Event.Result.DENY`. Удалены 2 блока TEMP DEBUG.
2. **`command/MainCommand.java` — краш `/hs give <player> <baditem>`.**
   В `handleGive` при неизвестном предмете и ровно 3 аргументах код обращался к `args[3]` → `ArrayIndexOutOfBoundsException` (остаток старого 4-аргументного синтаксиса). **Фикс:** `args[3]` → `args[2]`.
3. **`config/ConfigManager.java` — формат звука heartbeat.**
   Спека (§8.2/§13) документирует `sound: ENTITY_WARDEN_HEARTBEAT`, но `playSound` принимает ванильный ключ `entity.warden.heartbeat`; при копировании значения из спеки звук бы молчал (в shipped `config.yml` ключ уже правильный). **Фикс:** добавлен `normalizeSound()` — принимает и namespaced-ключ, и enum-имя (резолв через `Registry.SOUNDS`), неразрешимое → fallback `entity.warden.heartbeat` + warning.
4. **`HunterAndHider.java`** — удалён catch-all debug-листенер `[DEBUG-PIE]`.
5. **`.gitignore`** — добавлен (build/, .gradle/).

## Результаты статического ревью §5–§16 (2026-12-14, без живого сервера)

Прочитаны ВСЕ классы `src/` и ресурсы. Вердикты (✅ = соответствует спеке, багов не найдено):

- **§3 Команды/GUI** (`team/TeamManager`, `team/TeamMenu`, `team/TeamType`): ✅ per-player меню, счётчики/вместимость/текущая команда, self-selection gated, запрет смены в раунде, admin force, UUID.
- **§4 Раунды** (`game/RoundManager`, `GameManager`, `PlayerStateManager`, `PlayerSnapshot`): ✅ валидация старта (NO_HUNTERS/NO_HIDERS/MISSING_SPAWNS), снапшоты полные (инвентарь/броня/offhand/exp/level/gamemode/flight/health/food/saturation/эффекты/freeze/location), телепорты, выдача предметов, таймеры, очистка, возврат в лобби, restore при rejoin (offline снапшоты хранятся), death keepInventory + respawn на team spawn + top-up предметов. Возврат именно в лобби (не на исходную точку) — соответствует §4.2.11.
- **§5 Приманка** (`ability/DecoyService`): ✅ PDC ArmorStand, экипировка + player-head fallback, поза, stationary (gravity off), passable-проверка, world/proximity/max-active/cooldown/lifetime, hit-removal, chunk-load recovery, cleanup. Скин не копируется (документировано).
- **§6 Ловушка** (`ability/TrapService`, `TrapData`): ✅ мир не изменяется, 5-tick централизованный скан, distanceSquared, same-world, Glowing 5s, one-use, 120s lifetime, cleanup + glow removal. Global visibility документирована (§6.3).
- **§7 Speed охотника** (`hunter/HunterSpeedService`, `HunterSpeedState`): ✅ гейтинг «ровно 1», 60s→I, +60s/level до V, hit-reset + 300s delay, >1 disables/removes, return-to-1 restart 60s, сохранение внешних эффектов (amplifier/duration heuristics), обновление 1s, эффект 40 ticks.
- **§8.2 Heartbeat** (`effects/HeartbeatService`): ✅ nearest same-world hunter, 20 блоков, плавная intensity, 1200→350ms / 0.15→1.0, индивидуальное playback через timestamps, центральная задача, стоп при удалении. Звук — см. фикс №3.
- **§8.3 Freeze-stress** (`effects/FreezeStressService`): ✅ gradual transition-speed, baseline preservation + shift при чужом freeze, cap 140, FREEZE-damage cancel только stress-attributable (`DamageListener`), restore baseline при clear/round-end.
- **§9 Hider boost** (`ability/DamageBoostService`): ✅ RUNNING + Hider + uncancelled + finalDamage>0, Speed I/3s, particles off (config), stronger external Speed preserved.
- **§10 Blindness** (`ability/BlindnessService`): ✅ radius 5, all same-world hunters, Blindness I/10s, once/round, no-target = not consumed, reset next round.
- **§11 Предметы** (`item/CustomItemFactory`, `ItemType`, `ItemListener`): ✅ PDC+NamespacedKey, никогда по имени/лору; materials ARMOR_STAND/TRIPWIRE_HOOK/INK_SAC; vanilla-use подавляется setCancelled. (См. фикс №1 — блокер был в ignoreCancelled.)
- **§12 Команды** (`command/MainCommand`): ✅ все подкоманды, права, tab-completion, setspawn player-only. Баг give исправлен (№2).
- **§13 Конфиг** (`config/ConfigManager`, `config.yml`): ✅ range-валидация + safe defaults + warnings, spawn persistence, reload. Все ключи на месте.
- **§14 Оптимизация**: ✅ центральные задачи (EffectManager 5-tick, HunterSpeed 1s, Decoy 1s, Trap 5-tick), нет тяжёлого PlayerMoveEvent, distanceSquared, нет forced chunk loads (CleanupManager сканирует только loaded entities), UUID вместо stale Player refs, sync-поток, cleanup на disable.
- **§15 Error handling**: ✅ disconnect/reconnect/death/hunter-count/armorstand-removal/chunk-unload/round-end/wrong-team/outside-round/invalid-coords/reload/shutdown.
- **Сообщения** (`config/MessageManager`, `messages.yml`): ✅ ru/en fallback, &-цвета, плейсхолдеры; **покрытие ключей проверено скриптом: 69 используемых ключей, все есть в ru и en, ru==en, пропусков нет.**
- **Инвентарь/защита предметов** (`listener/InventoryListener`, `EntityListener`, `DamageListener`, `PlayerListener`): ✅ drop/shift/transfer запрет в раунде, decoy hit/manipulate protection, friendly-fire, freeze-damage, hunter-hit reset.

**Итог ревью:** логика механик соответствует спеке; найдено и исправлено 2 реальных бага (№1 блокер, №2 краш give) + 1 улучшение совместимости (№3). Больше дефектов не обнаружено.

## Что осталось

### 1. P18 — приёмочные тесты на реальном сервере (блокер снят, нужно живое покрытие)

Прогнать на Paper 1.21.11 (боты mineflayer, см. готчи; тест-сервер развёрнут в `test-server/`):

- end-to-end decoy/trap/blindness (ПКМ теперь доходит до обработчика; для decoy/trap нужен реальный clickedBlock — rotation-sync готча; blindness работает и в воздухе);
- `/hs give <player> <baditem>` → сообщение «Неизвестный предмет» БЕЗ краша (проверка фикса №2);
- heartbeat со `sound: ENTITY_WARDEN_HEARTBEAT` в конфиге → звук должен играть (проверка фикса №3);
- ramp Speed охотника (60s→I…+60s→V, hit-reset+300s, >1 disable), heartbeat (частота/громкость/стоп), freeze-stress (gradual/vignette/no-damage/restore), hider-boost;
- повторные раунды, edge cases §16;
- записать результаты в test log `IMPLEMENTATION_STATUS.md`; P18 → `[x]` только после фактического прогона.

### 2. P19 — финальная упаковка (в прогрессе)

- README сверен: команды/права/конфиг полные.
- Чистая сборка выполнена, артефакт в корне заменён; TODO/стабов в коде нет; `.gitignore` добавлен.
- Осталось: финальные живые результаты в `IMPLEMENTATION_STATUS.md`; **на машине пользователя** восстановить override в `test-server/plugins/HunterAndHider/config.yml` (hunter-speed `initial-delay-seconds: 2` / `increase-interval-seconds: 2` → 60/60) перед финальными проверками.

## Готчи тест-стенда (подтверждено runs 3–19)

- Java/Gradle **не в PATH**: абсолютные пути; для логов java `-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8` (иначе cp866).
- Консоль Paper: pipe через stdin; console имеет все права, но `/hs setspawn` — только игрок → спавны писать в `plugins/HunterAndHider/config.yml` строками `world;x;y;z;yaw;pitch`.
- Боты mineflayer: `version: '1.21.11'`, `auth: 'offline'`; retry-connect (~20s); GUI: `/hs join` → `windowOpen` → `clickWindow(slot,0,0)` (hunters=11, hiders=15); экипировка `setQuickBarSlot(item.slot-36)`.
- **Rotation sync**: `bot.lookAt(point, true)` (force) + ~400ms перед `activateItem()`, иначе RIGHT_CLICK_AIR с clickedBlock=null. (После фикса №1 AIR для decoy/trap даёт «no-block» — корректно; blindness в воздухе работает.)
- **Мобы**: peaceful на существующем мире НЕ гарантирует (сохранённые мобы выживают) → свежий `level-name` + peaceful.
- **Консольные пайпы**: поллить лог на `Done (`; `mkfifo cmd.in; java ... < cmd.in` (echo в обёртке не доходит до stdin).
- Убийство обёртки не убивает java → проверять `tasklist | grep java`, освобождать порт 25565.
- Боты поллят инвентарь на выданные предметы (до ~90×500ms).
- Блок под ногами всегда air → сканировать радиус.

## Сборка

**Windows (машина пользователя, рабочая):**

```bash
cd "E:/LLM/projects/minecraft_plugins/HunterAndHider" && \
GDIST="C:/Users/PC/.gradle/wrapper/dists/gradle-9.4.1-bin/arn2x92ynaizyzdaamcbpbhtj/gradle-9.4.1" && \
"C:/Program Files/Eclipse Adoptium/jdk-21.0.7.6-hotspot/bin/java.exe" \
  -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
  -Dorg.gradle.appname=gradle -classpath "$GDIST/lib/gradle-launcher-9.4.1.jar" \
  org.gradle.launcher.GradleMain build --no-daemon --console=plain
# → BUILD SUCCESSFUL; build/libs/HunterAndHider-1.0.0.jar
```

Gradle wrapper в репозитории отсутствует; используется кэшированная дистрибуция 9.4.1.

**Linux (исходная сессия ревью):** Temurin JDK 21.0.13.1 + Gradle 9.4.1 в `.toolchain/` (вне репозитория), `gradle build --no-daemon --console=plain`.

## Состав репозитория (handoff)

- `AGENTS.md`, `SPECIFICATION.md`, `IMPLEMENTATION_STATUS.md`, `TODO.md`, `README.md` — правила, требования, трекер, статус, документация.
- `build.gradle`, `settings.gradle`, `src/` — весь исходный код (без TEMP DEBUG, с фиксами №1–№3).
- `HunterAndHider-1.0.0.jar` — текущий артефакт (96 944 байта), **чистый**.
- `project_continue/` — handoff-пакет (`AGENTS.md`, `SPECIFICATION.md`, `IMPLEMENTATION_STATUS.md`, `TODO.md`, `README.md`, `build.gradle`, `settings.gradle`, `src/`, `HunterAndHider-1.0.0.jar`, `harness/`); `project_continue/harness/run-p18.js`, `project_continue/harness/probe-item.js`, `project_continue/harness/package.json` — скрипты живого тестирования (Paper-сервер и world НЕ включены; разворачиваются по готчам, Paper 1.21.11 b133 через PaperMC Fill API v3).
- `test-server/` — развёрнутый Paper 1.21.11 b133 + mineflayer-боты (`test-server/bot/`).
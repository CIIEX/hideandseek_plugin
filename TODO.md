# TODO — HunterAndHider (промежуточное состояние на 2026-12-13)

Плагин «Прятки» для Paper 1.21.11 (Java 21). Авторитетные требования — `SPECIFICATION.md` (§16 = acceptance-тесты P18). Трекер — `IMPLEMENTATION_STATUS.md`. Правила — `AGENTS.md`.

## Что уже сделано (P01–P17 — реализовано и проверено)

- **P01–P03**: сборка Gradle 9.4.1 + JDK 21 (paper-api 1.21.11-R0.1-SNAPSHOT, compileOnly, без запрещённых зависимостей); точка входа, `plugin.yml`; модульные менеджеры; состояния WAITING/RUNNING/STOPPED.
- **P04–P06**: GUI команд/счётов (per-player меню, исправлен баг с `team.menu-current`); admin-назначение; валидация старта/финиша раунда, снапшоты, телепорты, выдача предметов, таймеры, очистка; обработка disconnect/reconnect/death/повторных раундов.
- **P07–P13**: приманка (PDC ArmorStand, экипировка, 30s/60s cd), ловушка (Glowing, 5-tick скан, one-use), Speed охотника (гейтинг «ровно 1 охотник», 60s→I … +60s→V, hit-reset+300s), heartbeat Warden (20 блоков, 1200–350ms, volume 0.15–1.0), freeze-stress (сохранение естественного freeze), Hider Speed после реального урона, Blindness (радиус 5, 10s, 1 раз/раунд).
- **P14–P17**: кастомные предметы через PDC+NamespacedKey (никогда не по имени/лору); все команды `/hs` + `/hideandseek` с правами и табами; YAML defaults/валидация/reload; центральные задачи без тяжёлого PlayerMoveEvent; очистка при disable.
- **P18 run 1–2 (console-уровень)**: сервер Paper 1.21.11 b133 поднят в `test-server/`; плагин включается (config ru, 79 ключей сообщений); `hs status/reload/give/cleanup/start` работают; найден и исправлен баг синтаксиса `hs give` (3 аргумента); исправлено сохранение messages.yml; UTF-8 флаги убрали кракозябры cp866.
- **P18 runs 3–19 (mineflayer-боты)**: работает вход в команды через GUI (`/hs join` → клики 11/15), старт/завершение раундов, выдача предметов, эффекты через `data get entity`. Накоплены готчи (см. ниже).
- **Артефакт**: `build/libs/HunterAndHider-1.0.0.jar` (98 336 байт, 18:14) — содержит TEMP DEBUG (см. ниже), развёрнут в `test-server/plugins/`.

## Что осталось

### 1. P18 — приёмочные тесты на реальном сервере (в прогрессе, есть блокер)

**Блокер: ПКМ по предметам способностей (decoy/trap/blindness) не даёт реакции плагина от бота.**
Установленные факты (не перепроверять, подтверждено логами):
- Все `PlayerInteractEvent` приходят уже **отменёнными** (`cancelled=true` уже на LOWEST) — и у участников в раунде, и у бота в лобби с ванильным камнем; и RIGHT_CLICK_BLOCK, и RIGHT_CLICK_AIR.
- Разбор Run-15 на LOWEST: `useItemInHand=DEFAULT`, `useInteractedBlock=DENY` — блок-использование пред-установлено в DENY до любого обработчика.
- Исключено: spawn-protection, сторонние плагины (на сервере единственный Bukkit-плагин), код плагина до LOWEST, рассинхрон поворота.
- GitHub: PaperMC/Paper #13707 + PR #13782 (изменения deny-семантики в 1.21.11) — родственно, но не точное совпадение.
- Ванильный snowball на уровне пакетов работает (`use_item` пишется); у stone-плейсмента есть готча геометрии (ПКМ по блоку под ногами не срабатывает — цель занята игроком) — это НЕ баг плагина.

**Следующий шаг (запланирован, не запущен):** прогнать probe в peaceful-режиме на свежем мире (`level-name`) и прочитать из серверного лога строки `[DEBUG-PIE]`/`[DEBUG-ITEM]` во время использования decoy → определить, срабатывает ли событие вообще и возвращает ли `identifyCustomItem` DECOY. После нахождения root cause:
- **УДАЛИТЬ TEMP DEBUG** из `ItemListener.java` (2 блока логов) и `HunterAndHider.java` (catch-all listener `[DEBUG-PIE]` в `registerListeners`);
- пересобрать чистый jar, redeploy в `test-server/plugins/`.

**Покрыть остаток §16 после починки способностей:** поведение decoy/trap/blindness end-to-end с ботами, ramp Speed охотника, heartbeat, freeze-stress, hider-boost, повторные раунды, edge cases.

### 2. P19 — финальная упаковка (не начата)

- `README.md` есть (105 строк) — сверить полноту против P19 (команды/права/результаты тестов).
- Финальная чистая сборка + проверенный jar; проверить отсутствие TODO/стабов в коде.
- Восстановить override в `test-server/plugins/HunterAndHider/config.yml`: hunter-speed `initial-delay-seconds: 2`/`increase-interval-seconds: 2` → дефолты 60/60 перед финальными проверками.
- Записать финальные результаты тестов в `IMPLEMENTATION_STATUS.md`.

### 3. Расхождения учётных данных (исправить при handoff)

- Задача «Remove TEMP DEBUG from ItemListener + rebuild jar» помечена completed, но debug-код снова в исходниках (добавлен после для диагностики) — статус не соответствует реальности.
- В `IMPLEMENTATION_STATUS.md` Handoff-секция устарела («server instance does not exist» — сервер уже есть в `test-server/`).

## Готчи тест-стенда (экономия времени, подтверждено runs 3–19)

- Java/Gradle **не в PATH**: запуск через абсолютные пути (см. «Сборка» ниже); для логов java добавлять `-Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8` (иначе cp866-кракозябры).
- Консоль Paper: pipe-команды через stdin; **console имеет все права**, но `/hs setspawn` — только игрок → спавны писать в `plugins/HunterAndHider/config.yml` строками `world;x;y;z;yaw;pitch`.
- Боты mineflayer: `version: '1.21.11'`, `auth: 'offline'`; retry-connect (сервер принимает ~20s); GUI: `bot.chat('/hs join')` → `windowOpen` → `clickWindow(slot,0,0)` (hunters=11, hiders=15); экипировка: `setQuickBarSlot(item.slot-36)`.
- **Rotation sync**: инкрементальные look-пакеты могут оставить поворот у сервера устаревшим → ray trace мимо земли, Right-click становится RIGHT_CLICK_AIR с clickedBlock=null. Fix: `bot.lookAt(point, true)` (force) + ~400ms перед `activateItem()`.
- **Мобы**: при difficulty=easy зомби/криперы убивают ботов у world spawn; peaceful в server.properties НЕ гарантирует на существующем мире (сохранённые мобы выживают) → для чистых прогонов свежий `level-name` + peaceful.
- **Консольные пайпы**: фиксированные sleep ломаются на свежем мире (world-gen ~16s) → поллить лог на `Done (` перед командами; `echo` в обёртке бэкграунда НЕ доходит до stdin java → использовать `mkfifo cmd.in; java ... < cmd.in` и писать в fd.
- Убийство обёртки не убивает java-процесс → проверять `tasklist | grep java`, освобождать порт 25565.
- Боты должны поллить инвентарь на выданные предметы (до ~90×500ms), а не полагаться на фиксированное время give.
- Блок под ногами игрока всегда air — проверка плейсмента через `blockAt(feet)` неинформативна; сканировать радиус.

## Сборка на этой машине (рабочая команда)

```bash
cd "E:/LLM/projects/minecraft_plugins/HunterAndHider" && \
GDIST="C:/Users/PC/.gradle/wrapper/dists/gradle-9.4.1-bin/arn2x92ynaizyzdaamcbpbhtj/gradle-9.4.1" && \
"C:/Program Files/Eclipse Adoptium/jdk-21.0.7.6-hotspot/bin/java.exe" \
  -Dorg.gradle.appname=gradle \
  -classpath "$GDIST/lib/gradle-launcher-9.4.1.jar" \
  org.gradle.launcher.GradleMain jar --no-daemon -q
```

Gradle wrapper в репозитории отсутствует; используется кэшированная дистрибуция 9.4.1.

## Состав папки project_continue/ (handoff)

- `AGENTS.md`, `SPECIFICATION.md`, `IMPLEMENTATION_STATUS.md`, `TODO.md`, `README.md` — правила, требования, трекер, статус, документация.
- `build.gradle`, `settings.gradle`, `src/` — весь исходный код плагина.
- `HunterAndHider-1.0.0.jar` — текущий артефакт (98 336 байт). **ВНИМАНИЕ: содержит TEMP DEBUG-логи; после root cause удалить debug-код и пересобрать.**
- `harness/run-p18.js`, `harness/probe-item.js`, `harness/package.json` — скрипты живого тестирования (Paper-сервер и world НЕ включены: тяжёлые; разворачиваются заново по готчам выше, Paper 1.21.11 b133 скачивается через PaperMC Fill API v3).
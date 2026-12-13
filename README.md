# HunterAndHider

Плагин «Прятки» (Hide and Seek) для серверов **Paper 1.21.11** (Java 21).
Команды и интерфейс — на русском и английском (`settings.language` в `config.yml`).

## Возможности

- **Команды**: выбор команды через GUI (`/hs join`), admin-назначение (`/hs team set|remove`),
  ручной старт/финиш раунда (`/hs start` / `/hs end`), точки спавна, статус, выдача предметов, очистка.
- **Охотники (Hunters)**: при долгом отсутствии попаданий постепенно получают
  Speed I → V (механика отключается, если активных охотников больше одного).
- **Прячущиеся (Hiders)**:
  - приманка (ArmorStand с экипировкой игрока),
  - ловушка обнаружения (эффект Glowing на охотниках рядом),
  - слепота (ослепляет охотников в радиусе 5 блоков, 1 раз за раунд),
  - Speed I после получения реального урона,
  - «сердцебиение» (звук Warden) и нарастающий эффект замерзания при приближении охотника.
- Стабильность: все временные сущности и эффекты удаляются в конце раунда,
  при `/hs cleanup` и при выключении сервера.

## Требования

- Paper **1.21.11** (или новее из ветки 1.21.x с поддержкой paper-api 1.21.11)
- Java **21+**
- Никаких сторонних зависимостей (только Paper API)

## Установка

1. Скачайте `HunterAndHider-1.0.0.jar`.
2. Положите файл в папку `plugins/` сервера.
3. Запустите сервер — появятся `plugins/HunterAndHider/config.yml` и `messages.yml`.
4. Установите точки спавна, стоя на нужных местах: `/hs setspawn lobby|hunter|hider`.
5. `/hs start` — начать раунд.

## Сборка из исходников

Требуется JDK 21 и Gradle 8/9 (wrapper в репозиторий не включён):

```bash
gradle build
```

Результат: `build/libs/HunterAndHider-1.0.0.jar`.

## Команды

Основная команда: `/hs` (алиас `/hideandseek`).

| Команда | Описание | Право |
|---|---|---|
| `/hs` или `/hs join` | Открыть GUI выбора команды | `hunterandhider.use` (по умолчанию всем) |
| `/hs teams` | Список игроков в командах | `hunterandhider.use` |
| `/hs status` | Текущее состояние игры | `hunterandhider.use` |
| `/hs team set <player> <hunters\|hiders>` | Назначить игрока (adm) | `hunterandhider.admin` (op) |
| `/hs team remove <player>` | Убрать игрока из команды (adm) | `hunterandhider.admin` |
| `/hs start` | Начать раунд (adm) | `hunterandhider.admin` |
| `/hs end` | Завершить раунд (adm) | `hunterandhider.admin` |
| `/hs setspawn <lobby\|hunter\|hider>` | Установить точку спавна (adm, только игрок) | `hunterandhider.admin` |
| `/hs give <player> <decoy\|trap\|blindness>` | Выдать предмет (adm) | `hunterandhider.admin` |
| `/hs reload` | Перезагрузить конфиг и сообщения (adm) | `hunterandhider.admin` |
| `/hs cleanup` | Удалить все временные объекты (adm) | `hunterandhider.admin` |

Права: `hunterandhider.use` (default: true), `hunterandhider.admin` (default: op, включает `use`).
У команды есть tab-completion.

## Конфигурация (`config.yml`)

| Секция | Параметры |
|---|---|
| `settings` | `language` (ru/en), `debug` |
| `teams` | `max-hunters` (10), `max-hiders` (30), `allow-player-selection`, `allow-team-switch-during-round`, `friendly-fire` |
| `round` | `manual-start`, `manual-end`, `lobby-spawn`, `hunter-spawn`, `hider-spawn` (формат `world;x;y;z;yaw;pitch`) |
| `decoy` | `enabled`, `max-active-per-player` (1), `lifetime-seconds` (30), `cooldown-seconds` (60), `disappear-on-hit` |
| `trap` | `enabled`, `starting-amount` (2), `detection-radius` (4), `glow-duration-seconds` (5), `lifetime-seconds` (120), `check-interval-ticks` (5), `one-time-use` |
| `hunter-speed` | `enabled`, `requires-exactly-one-hunter`, `initial-delay-seconds` (60), `after-hit-delay-seconds` (300), `increase-interval-seconds` (60), `max-level` (5) |
| `heartbeat` | `enabled`, `detection-radius` (20), `max-intensity-distance` (3), `max-interval-ms` (1200), `min-interval-ms` (350), `min-volume` (0.15), `max-volume` (1.0), `sound` |
| `stress` | `enabled`, `detection-radius` (20), `max-intensity-distance` (3), `max-freeze-ticks` (120), `transition-speed` (4), `prevent-freezing-damage` |
| `hider-damage-boost` | `enabled`, `amplifier` (0 = Speed I), `duration-seconds` (3), `show-particles`, `show-icon` |
| `blindness` | `enabled`, `radius` (5), `duration-seconds` (10), `uses-per-round` (1) |

Все значения валидируются: при некорректном значении используется безопасный default
и в консоль пишется предупреждение. Команда `/hs reload` перечитывает конфиг и сообщения.

## Сообщения (`messages.yml`)

Секции `ru` и `en`. Активный язык — `settings.language`; отсутствующие ключи
берутся из секции `en` (fallback). Поддерживаются цветовые коды `&` и плейсхолдеры `%name%`.

## Известные упрощения (согласно спецификации)

- **Свечение ловушки видно всем игрокам.** Ванильный эффект Glowing нельзя
  включить только для охотников без пакетов/NMS. Спецификация §6.3 допускает это
  как приемлемое упрощение; при этом мир никогда не изменяется.
- **Приманка не копирует скин игрока.** Приманка — ArmorStand с экипировкой
  игрока; блок головы с текстурой скина не создаётся (см. javadoc `DecoyService`).
- **Защита от урона замерзания.** Stress-система ограничивает freeze ticks
  значением ниже порога ванильного урона и отменяет только урон типа FREEZE,
  вызванный этой механикой; урон от других источников не затрагивается.

## Тестирование

Полный отчёт — в `IMPLEMENTATION_STATUS.md` (test log).

- Сборка: `gradle build` → BUILD SUCCESSFUL (Gradle 9.4.1, JDK 21, paper-api 1.21.11-R0.1-SNAPSHOT).
- Ревью кода по спецификации §3–§14: все пункты трекера P01–P17 подтверждены.
- Живой сервер Paper 1.21.11 (build 133): см. test log (P18).
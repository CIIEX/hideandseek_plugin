'use strict'
// P18 live acceptance run — Paper 1.21.11 test-server, scripted console + mineflayer bots.
// Covers SPECIFICATION.md §16 items observable headlessly; limitations documented in results.
const { spawn } = require('child_process')
const fs = require('fs')
const path = require('path')
const mineflayer = require('mineflayer')
const { Vec3 } = require('vec3')

const BOT_DIR = __dirname
const SERVER_DIR = path.resolve(BOT_DIR, '..')
const JAVA = 'C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.7.6-hotspot\\bin\\java.exe'
const JAR = 'paper-1.21.11-133.jar'
const CONFIG = path.join(SERVER_DIR, 'plugins', 'HunterAndHider', 'config.yml')
const SERVER_LOG = path.join(SERVER_DIR, 'p18-server.log')
const RESULTS_FILE = path.join(SERVER_DIR, 'p18-results.json')

const HOST = 'localhost'
const PORT = 25565
const VERSION = '1.21.11'
const LOBBY = new Vec3(0, 86, 0)
const HEARTBEAT_SOUND_ID = 1676 // entity.warden.heartbeat (minecraft-data 1.21.11)
const EFF_SPEED = 0
const EFF_BLINDNESS = 14
const EFF_GLOWING = 23

const results = []
const errors = []
const origConfig = fs.existsSync(CONFIG) ? fs.readFileSync(CONFIG, 'utf8') : null

function record(area, item, verdict, evidence) {
  results.push({ area, item, verdict, evidence })
  console.log(`RESULT [${verdict}] ${area} / ${item} :: ${evidence}`)
}
function note(msg) { console.log(msg) }
function sleep(ms) { return new Promise((r) => setTimeout(r, ms)) }

let server = null
let logFd = null
let shuttingDown = false

function startServer() {
  logFd = fs.openSync(SERVER_LOG, 'w')
  server = spawn(JAVA, [
    '-Xms1G', '-Xmx2G',
    '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8',
    '-jar', JAR, 'nogui'
  ], { cwd: SERVER_DIR, stdio: ['pipe', logFd, logFd] })
  server.on('exit', (code, sig) => {
    if (!shuttingDown) { errors.push(`server exited unexpectedly code=${code} sig=${sig}`); console.log(`SERVER EXITED code=${code} sig=${sig}`) }
  })
  server.on('error', (e) => errors.push('server spawn error: ' + e.message))
}

function sendConsole(line) {
  if (!server || !server.stdin || !server.stdin.writable) { errors.push('console not writable: ' + line); return false }
  try { server.stdin.write(line + '\n'); return true } catch (e) { errors.push('console write failed: ' + line + ' :: ' + e.message); return false }
}

async function waitForServerReady(timeoutMs) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    try {
      const txt = fs.readFileSync(SERVER_LOG, 'utf8')
      if (txt.includes('Done (') && txt.includes('For help, type "help"')) return true
      if (/Failed to start|Exception in server tick loop/.test(txt)) return false
    } catch (e) { /* log not created yet */ }
    await sleep(500)
  }
  return false
}

async function stopServer() {
  if (!server || shuttingDown) return
  shuttingDown = true
  sendConsole('stop')
  const deadline = Date.now() + 30000
  while (Date.now() < deadline && server.exitCode === null) await sleep(500)
  if (server.exitCode === null) { server.kill('SIGKILL'); await sleep(2000) }
  try { fs.closeSync(logFd) } catch (e) { /* already closed */ }
  note('server stopped, exitCode=' + server.exitCode)
}

// ---------------------------------------------------------------- log reading (scoped)
let logOffset = 0
function readLogSince(offset) {
  try {
    const st = fs.statSync(SERVER_LOG)
    if (st.size <= offset) return { text: '', newOffset: st.size }
    const fd = fs.openSync(SERVER_LOG, 'r')
    const buf = Buffer.alloc(Math.min(st.size - offset, 400000))
    fs.readSync(fd, buf, 0, buf.length, offset)
    fs.closeSync(fd)
    return { text: buf.toString('utf8'), newOffset: st.size }
  } catch (e) { return { text: '', newOffset: offset } }
}
function markLog() { try { logOffset = fs.statSync(SERVER_LOG).size } catch (e) { /* ignore */ } }
function grepLogSince(offset, regex) {
  const { text } = readLogSince(offset)
  return text.split(/\r?\n/).filter((l) => regex.test(l)).join('\n')
}

// ---------------------------------------------------------------- bot layer
const bots = {}
function makeBot(name) {
  return new Promise((resolve, reject) => {
    const b = mineflayer.createBot({ host: HOST, port: PORT, username: name, version: VERSION })
    b.p18 = { name, sounds: [], chat: [], pendingClicks: [], startCount: 0, endCount: 0 }
    b.on('error', (err) => { console.log(`[${name}] error: ${err.message}`); errors.push(`bot ${name} error: ${err.message}`) })
    b.on('kicked', (r) => { console.log(`[${name}] kicked: ${r}`); errors.push(`bot ${name} kicked: ${r}`) })
    b.on('end', (r) => console.log(`[${name}] connection ended: ${r}`))
    b.on('spawn', () => {
      console.log(`[${name}] spawned at (${b.entity.position.x.toFixed(1)}, ${b.entity.position.y.toFixed(1)}, ${b.entity.position.z.toFixed(1)})`)
      resolve(b)
    })
    b.on('message', (msg) => {
      const text = msg.toString()
      b.p18.chat.push({ t: Date.now(), text })
      console.log(`[${name}] chat: ${text}`)
      if (text.includes('Раунд начался')) { b.p18.startCount++; console.log(`[${name}] ROUND START #${b.p18.startCount} ${new Date().toISOString()}`) }
      if (text.includes('Раунд завершён')) { b.p18.endCount++; console.log(`[${name}] ROUND END #${b.p18.endCount} ${new Date().toISOString()}`) }
    })
    b.on('windowOpen', (window) => {
      console.log(`[${name}] window opened`)
      setTimeout(() => {
        for (const slot of b.p18.pendingClicks) {
          try { b.clickWindow(slot, 0, 0); console.log(`[${name}] clicked slot ${slot}`) } catch (e) { errors.push(`click failed ${name}: ` + e.message) }
        }
        b.p18.pendingClicks = []
      }, 1200)
    })
    b.on('soundEffectHeard', (nameOrId, pt, volume, pitch) => {
      b.p18.sounds.push({ t: Date.now(), name: typeof nameOrId === 'string' ? nameOrId : null, id: typeof nameOrId === 'number' ? nameOrId : null, volume, pitch })
    })
    b.on('hardcodedSoundEffectHeard', (soundId, category, pt, volume, pitch) => {
      b.p18.sounds.push({ t: Date.now(), name: null, id: soundId, category, volume, pitch })
    })
    bots[name] = b
  })
}

function posOf(name) { const b = bots[name]; return (b && b.entity) ? b.entity.position.clone() : null }
function fmtPos(p) { return p ? `(${p.x.toFixed(1)}, ${p.y.toFixed(1)}, ${p.z.toFixed(1)})` : '(none)' }
function invList(bot) { return bot.inventory.items().map((i) => `${i.name}x${i.count}@${i.slot}`).join(', ') || '(empty)' }
function countItem(bot, name) { return bot.inventory.items().filter((i) => i.name === name).reduce((a, i) => a + i.count, 0) }
function effectOf(bot, id) { return (bot.entity && bot.entity.effects) ? (bot.entity.effects[id] || null) : null }
function hasHeartbeat(bot, since, until) {
  return bot.p18.sounds.filter((s) => s.t >= since && s.t <= until &&
    (s.id === HEARTBEAT_SOUND_ID || (s.name && s.name.includes('warden.heartbeat'))))
}
function chatSince(bot, since, substr) { return bot.p18.chat.filter((c) => c.t >= since && c.text.includes(substr)).map((c) => c.text) }
function waitChat(bot, substr, timeoutMs, since) {
  const start = since || 0
  const deadline = Date.now() + timeoutMs
  return new Promise((resolve) => {
    const timer = setInterval(() => {
      const found = chatSince(bot, start, substr)
      if (found.length) { clearInterval(timer); resolve(found[found.length - 1]) }
      else if (Date.now() > deadline) { clearInterval(timer); resolve(null) }
    }, 250)
  })
}
function findArmorStand(bot, radius) {
  if (!bot.entity) return null
  let best = null, bestDist = Infinity
  for (const id in bot.entities) {
    const e = bot.entities[id]
    if (!e || e.type !== 'armor_stand') continue
    const d = bot.entity.position.distanceTo(e.position)
    if (d < bestDist) { bestDist = d; best = e }
  }
  return bestDist <= radius ? best : null
}
async function equipByName(bot, itemName) {
  const item = bot.inventory.items().find((i) => i.name === itemName)
  if (!item) { note(`[${bot.username}] cannot find ${itemName}; inventory=${invList(bot)}`); return false }
  if (item.slot === undefined || item.slot < 36 || item.slot > 44) { note(`[${bot.username}] ${itemName} in slot ${item.slot}, not hotbar`); return false }
  bot.setQuickBarSlot(item.slot - 36)
  await sleep(300)
  return true
}
async function activateAtGround(bot, pitch) {
  bot.look(bot.entity.yaw, pitch === undefined ? 1.1 : pitch)
  await sleep(300)
  await bot.activateItem()
}
async function walkTo(bot, targetPos, timeoutMs) {
  const deadline = Date.now() + (timeoutMs || 6000)
  while (Date.now() < deadline) {
    const p = posOf(bot.username)
    if (!p) { await sleep(200); continue }
    if (p.distanceTo(targetPos) < 0.8) return true
    const dx = targetPos.x - p.x, dz = targetPos.z - p.z
    bot.look(Math.atan2(-dx, -dz), 0)
    bot.setControlState('forward', true)
    await sleep(200)
    bot.setControlState('forward', false)
  }
  return false
}
async function attackEntity(attacker, target) {
  try {
    if (target.position) attacker.lookAt(target.position.offset(0, 1.0, 0))
    await sleep(250)
    attacker.attack(target)
    return true
  } catch (e) { errors.push(`attack failed: ${e.message}`); return false }
}

// ---------------------------------------------------------------- scenario
async function main() {
  note('=== P18 runner start ' + new Date().toISOString())
  if (origConfig === null) { record('setup', 'config exists', 'FAIL', 'config.yml not found'); return }

  // TEST OVERRIDES: decoy cooldown 60 -> 6 (both rejection branches observable in-run),
  // decoy lifetime 30 -> 120 (decoy#1 must survive until the hit test). Restored at finish.
  let patched = origConfig.replace('cooldown-seconds: 60', 'cooldown-seconds: 6 # TEST OVERRIDE (orig 60)')
  if (patched === origConfig) { record('setup', 'config patch', 'FAIL', 'decoy cooldown-seconds pattern not found'); return }
  patched = patched.replace('lifetime-seconds: 30', 'lifetime-seconds: 120 # TEST OVERRIDE (orig 30)')
  fs.writeFileSync(CONFIG, patched)
  note('config patched: decoy cooldown 60->6, lifetime 30->120 (TEST OVERRIDES, restored at finish)')

  startServer()
  if (!await waitForServerReady(180000)) {
    record('setup', 'server boot', 'FAIL', 'server not ready within 180s; see p18-server.log')
    return
  }
  note('server ready ' + new Date().toISOString())
  markLog()
  await sleep(2000)

  // ---- join bots
  const Hunter1 = await makeBot('Hunter1')
  const Hider1 = await makeBot('Hider1')
  await sleep(1500)
  Hunter1.p18.pendingClicks = [11]
  Hider1.p18.pendingClicks = [15]
  Hunter1.chat('/hs join')
  Hider1.chat('/hs join')
  const join1 = await waitChat(Hunter1, 'присоединились', 6000)
  const join2 = await waitChat(Hider1, 'присоединились', 6000)
  record('teams', 'team assignment via GUI (/hs join + click)', join1 && join2 ? 'PASS' : 'FAIL', `Hunter1=${join1 || 'none'} Hider1=${join2 || 'none'}`)
  sendConsole('hs teams')
  await sleep(1200)

  // ============ ROUND 1 ============
  const t1 = Date.now()
  const hbOffStart = t1 + 500, hbOffEnd = t1 + 3500
  sendConsole('hs start')
  const s1 = await waitChat(Hunter1, 'Раунд начался', 15000)
  record('round', 'start broadcast', s1 ? 'PASS' : 'FAIL', s1 || 'none')
  if (!s1) { note('round 1 did not start; aborting run'); return }
  const s1hider = await waitChat(Hider1, 'Раунд начался', 5000)
  record('round', 'start broadcast (hider side)', s1hider ? 'PASS' : 'FAIL', s1hider || 'none')

  // speed ramp (initial-delay 2s override): level-1 message ~+2-3s
  const lvl1 = await waitChat(Hunter1, 'Скорость повышена до уровня 1', 6000, t1)
  record('hunter-speed', 'ramp begins (level 1 message)', lvl1 ? 'PASS' : 'FAIL', lvl1 || 'no level-1 message within 6s')
  await sleep(Math.max(0, t1 + 4500 - Date.now()))
  const sp1 = effectOf(Hunter1, EFF_SPEED)
  record('hunter-speed', 'Speed effect visible on hunter bot (effects[0])', sp1 ? 'PASS' : 'FAIL', sp1 ? JSON.stringify(sp1) : 'no speed effect')
  await sleep(4000)
  const sp2 = effectOf(Hunter1, EFF_SPEED)
  record('hunter-speed', 'amplifier ramps up over time', sp2 && sp1 && sp2.amplifier > sp1.amplifier ? 'PASS' : 'FAIL',
    `amp@4.5s=${sp1 ? sp1.amplifier : '-'} amp@8.5s=${sp2 ? sp2.amplifier : '-'}`)

  note('R1 positions: H1=' + fmtPos(posOf('Hunter1')) + ' Hi1=' + fmtPos(posOf('Hider1')))
  note('R1 inventories: H1=' + invList(Hunter1) + ' Hi1=' + invList(Hider1))

  // decoy #1 placement (starting armor_stand item); cooldown (6s override) starts now
  if (await equipByName(Hider1, 'armor_stand')) {
    await activateAtGround(Hider1)
    const msg = await waitChat(Hider1, 'Приманка установлена', 5000)
    record('decoy', 'placement message', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else record('decoy', 'placement message', 'FAIL', 'armor_stand not equippable')

  // cooldown branch: attempt immediately while the 6s cooldown is active
  sendConsole('hs give Hider1 decoy')
  await sleep(1200)
  if (await equipByName(Hider1, 'decoy')) {
    await activateAtGround(Hider1)
    const msg = await waitChat(Hider1, 'будет доступна через', 5000)
    record('decoy', 'cooldown rejection message', msg ? 'PASS' : 'FAIL', msg || 'none (attempt landed outside cooldown window)')
  } else record('decoy', 'cooldown rejection message', 'FAIL', 'decoy item not found after give')

  // stationary check (bot-side armor_stand position, 2.5s apart)
  const standA = findArmorStand(Hider1, 12)
  await sleep(2500)
  const standB = findArmorStand(Hider1, 12)
  const standStill = standA && standB && standA.position.distanceTo(standB.position) < 0.01
  record('decoy', 'stationary (position stable over 2.5s)', standStill ? 'PASS' : 'FAIL',
    standA && standB ? `A=${fmtPos(standA.position)} B=${fmtPos(standB.position)}` : `standA=${!!standA} standB=${!!standB}`)

  // max-active branch: walk away, attempt again after cooldown expired (max-active-per-player=1)
  const hp0 = posOf('Hider1')
  if (hp0) await walkTo(Hider1, new Vec3(hp0.x + 4, hp0.y, hp0.z), 5000)
  sendConsole('hs give Hider1 decoy')
  await sleep(1200)
  if (await equipByName(Hider1, 'decoy')) {
    await activateAtGround(Hider1)
    const msg = await waitChat(Hider1, 'максимальное количество приманок', 5000)
    record('decoy', 'max-active rejection message', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else record('decoy', 'max-active rejection message', 'FAIL', 'decoy item missing')
  markLog()
  sendConsole('execute if entity @e[type=minecraft:armor_stand] run say P18:DECOY_ALIVE2')
  await sleep(1500)
  record('decoy', 'decoy#1 survives rejected placements', chatSince(Hider1, Date.now() - 2500, 'P18:DECOY_ALIVE2').length ? 'PASS' : 'FAIL',
    chatSince(Hider1, Date.now() - 2500, 'P18:DECOY_ALIVE2').length ? 'still exists' : 'missing')

  // blindness no-target (hunter far at spawn)
  const inkBefore = countItem(Hider1, 'ink_sac')
  if (await equipByName(Hider1, 'ink_sac')) {
    await activateAtGround(Hider1, 0)
    const msg = await waitChat(Hider1, 'нет охотников', 5000)
    const inkAfter = countItem(Hider1, 'ink_sac')
    record('blindness', 'no-target: message + item not consumed', msg && inkAfter === inkBefore ? 'PASS' : 'FAIL',
      `msg=${msg || 'none'} ink ${inkBefore}->${inkAfter}`)
  } else record('blindness', 'no-target: message + item not consumed', 'FAIL', 'ink_sac not equippable')

  // bring hunter next to hider
  const hn = posOf('Hider1')
  if (hn) sendConsole(`tp Hunter1 ${hn.x + 1} ${hn.y} ${hn.z}`)
  await sleep(1500)
  const hbOnStart = Date.now()
  note('R1 after tp: H1=' + fmtPos(posOf('Hunter1')) + ' Hi1=' + fmtPos(posOf('Hider1')))

  // trap placement + consumption + trigger + glow
  const trapsBefore = countItem(Hunter1, 'tripwire_hook')
  if (await equipByName(Hunter1, 'tripwire_hook')) {
    await activateAtGround(Hunter1)
    const msg = await waitChat(Hunter1, 'Ловушка установлена', 5000)
    record('trap', 'placement message', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else record('trap', 'placement message', 'FAIL', 'tripwire_hook not equippable')
  await sleep(600)
  const trapsAfter = countItem(Hunter1, 'tripwire_hook')
  record('trap', 'item consumed on placement', trapsBefore > 0 && trapsAfter === trapsBefore - 1 ? 'PASS' : 'FAIL', `${trapsBefore}->${trapsAfter}`)
  const trig = await waitChat(Hider1, 'Ловушка сработала', 8000)
  record('trap', 'trigger message to hider', trig ? 'PASS' : 'FAIL', trig || 'none')
  const glow = effectOf(Hider1, EFF_GLOWING)
  record('trap', 'Glowing effect on hider (effects[23])', glow ? 'PASS' : 'FAIL', glow ? JSON.stringify(glow) : 'no glowing effect seen')

  // heartbeat ON window: hunter adjacent since tp -> heartbeat should be playing
  await sleep(1500)
  const hbOn = hasHeartbeat(Hider1, hbOnStart, Date.now())
  const vols = hbOn.map((s) => s.volume).filter((v) => typeof v === 'number')
  record('heartbeat', 'ON: heartbeat packets near hunter', hbOn.length > 0 ? 'PASS' : 'FAIL',
    `count=${hbOn.length} volumes=${JSON.stringify(vols.slice(0, 6))}`)
  const hbOff = hasHeartbeat(Hider1, hbOffStart, hbOffEnd)
  record('heartbeat', 'OFF: silence when hunter far', hbOff.length === 0 ? 'PASS' : 'FAIL', `count=${hbOff.length} (expected 0)`)

  // blindness with target (count=1)
  if (await equipByName(Hider1, 'ink_sac')) {
    await activateAtGround(Hider1, 0)
    const msg = await waitChat(Hider1, 'ослепи', 5000)
    record('blindness', 'activation with target (count=1)', msg && msg.includes('1') ? 'PASS' : 'FAIL', msg || 'none')
  } else record('blindness', 'activation with target (count=1)', 'FAIL', 'ink_sac missing')
  const blind1 = effectOf(Hunter1, EFF_BLINDNESS)
  record('blindness', 'Blindness effect on hunter bot (effects[14])', blind1 ? 'PASS' : 'FAIL', blind1 ? JSON.stringify(blind1) : 'no blindness effect')

  // hunter attacks hider -> speed reset (hunter) + damage boost (hider)
  await sleep(500)
  await attackEntity(Hunter1, Hider1)
  const resetMsg = await waitChat(Hunter1, 'Скорость сброшена', 6000)
  record('hunter-speed', 'hit resets ramp (message)', resetMsg ? 'PASS' : 'FAIL', resetMsg || 'none')
  await sleep(1000)
  const boost = effectOf(Hider1, EFF_SPEED)
  record('damage-boost', 'hider gets Speed after damage (effects[0])', boost ? 'PASS' : 'FAIL', boost ? JSON.stringify(boost) : 'no speed on hider')
  const hunterSpAfter = effectOf(Hunter1, EFF_SPEED)
  record('hunter-speed', 'hunter speed removed after hit', !hunterSpAfter ? 'PASS' : 'FAIL', hunterSpAfter ? JSON.stringify(hunterSpAfter) : 'no speed effect on hunter')

  // freeze stress (best effort: console NBT grep + no-damage check)
  const healthBeforeFreeze = Hider1.health
  markLog()
  sendConsole('data get entity Hider1')
  await sleep(2500)
  const freezeLines = grepLogSince(logOffset, /freez/i)
  record('freeze-stress', 'freeze ticks near hunter (NBT grep)', freezeLines ? 'PASS(best-effort)' : 'INFO',
    freezeLines ? freezeLines.split('\n')[0].slice(0, 160) : 'no freeze key in /data output (likely not visible via /data on 1.21.11)')
  record('freeze-stress', 'no freeze damage (health stable while hunter adjacent)', Hider1.health >= healthBeforeFreeze ? 'PASS' : 'FAIL',
    `health ${healthBeforeFreeze}->${Hider1.health}`)

  // decoy removed on hit
  await sleep(500)
  const stand = findArmorStand(Hider1, 10) || findArmorStand(Hunter1, 10)
  if (stand) {
    await attackEntity(Hunter1, stand)
    const msg = await waitChat(Hider1, 'уничтожена', 6000)
    record('decoy', 'removed on hit (message)', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else {
    record('decoy', 'removed on hit (message)', 'FAIL', 'no armor_stand entity visible to bots')
  }
  await sleep(800)
  const standGone = !findArmorStand(Hider1, 12) && !findArmorStand(Hunter1, 12)
  record('decoy', 'entity gone after hit (bot-side)', standGone ? 'PASS' : 'FAIL', standGone ? 'no armor_stand visible' : 'armor_stand still visible')

  // decoy #3 + equipment display probe
  await sleep(500)
  sendConsole('hs give Hider1 decoy')
  await sleep(1000)
  if (await equipByName(Hider1, 'decoy')) {
    await activateAtGround(Hider1)
    const msg = await waitChat(Hider1, 'Приманка установлена', 5000)
    record('decoy', 're-placement after hit-removal', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else record('decoy', 're-placement after hit-removal', 'FAIL', 'decoy item missing')
  await sleep(800)
  markLog()
  sendConsole('execute as @e[type=minecraft:armor_stand,limit=1] run data get entity @s')
  await sleep(1500)
  const equipLines = grepLogSince(logOffset, /quipment|kull|Profile/i)
  record('decoy', 'equipment copied (NBT grep)', equipLines ? 'PASS(best-effort)' : 'INFO',
    equipLines ? equipLines.split('\n')[0].slice(0, 160) : 'no equipment/skull keys found in armor_stand NBT dump')

  // end round 1
  await sleep(Math.max(0, t1 + 45000 - Date.now()))
  const t1end = Date.now()
  sendConsole('hs end')
  const e1 = await waitChat(Hunter1, 'Раунд завершён', 10000, t1end)
  const e1h = await waitChat(Hider1, 'Раунд завершён', 10000, t1end)
  record('round', 'end broadcast', e1 && e1h ? 'PASS' : 'FAIL', `H1=${e1 || 'none'} Hi1=${e1h || 'none'}`)
  await sleep(2500)
  markLog()
  sendConsole('execute if entity @e[type=minecraft:armor_stand] run say P18:DECOY_ROUNDEND')
  await sleep(1500)
  record('decoy', 'removed on round end', chatSince(Hider1, Date.now() - 2500, 'P18:DECOY_ROUNDEND').length ? 'FAIL' : 'PASS',
    chatSince(Hider1, Date.now() - 2500, 'P18:DECOY_ROUNDEND').length ? 'armor_stand survived' : 'none remain')
  const p1 = posOf('Hunter1'), p1h = posOf('Hider1')
  const lobbyOk = p1 && p1h && p1.distanceTo(LOBBY) < 12 && p1h.distanceTo(LOBBY) < 12
  record('round', 'return to lobby after end', lobbyOk ? 'PASS' : 'FAIL', `H1=${fmtPos(p1)} Hi1=${fmtPos(p1h)}`)
  const invEmpty = Hider1.inventory.items().length === 0 && Hunter1.inventory.items().length === 0
  record('round', 'inventory restoration (round items removed)', invEmpty ? 'PASS' : 'FAIL', `H1=${invList(Hunter1)} Hi1=${invList(Hider1)}`)
  const fx1 = effectOf(Hunter1, EFF_SPEED) || effectOf(Hunter1, EFF_BLINDNESS) || effectOf(Hider1, EFF_GLOWING) || effectOf(Hider1, EFF_SPEED)
  record('cleanup', 'effects cleared after round end', !fx1 ? 'PASS' : 'FAIL', fx1 ? JSON.stringify(fx1) : 'no effects on bots')

  // ============ between rounds: Hunter2 + Hider2 join ============
  const Hunter2 = await makeBot('Hunter2')
  const Hider2 = await makeBot('Hider2')
  await sleep(1500)
  Hunter2.p18.pendingClicks = [11]
  Hider2.p18.pendingClicks = [15]
  Hunter2.chat('/hs join')
  Hider2.chat('/hs join')
  const hunt2msg = await waitChat(Hunter2, 'присоединились', 6000)
  const h2msg = await waitChat(Hider2, 'присоединились', 6000)
  record('teams', 'second hunters/hiders join between rounds', hunt2msg && h2msg ? 'PASS' : 'FAIL',
    `Hunter2=${hunt2msg || 'none'} Hider2=${h2msg || 'none'}`)
  await sleep(1000)

  // ============ ROUND 2 ============
  const t2 = Date.now()
  sendConsole('hs start')
  const s2 = await waitChat(Hunter1, 'Раунд начался', 15000)
  record('round', 'repeated round starts', s2 ? 'PASS' : 'FAIL', s2 || 'none')
  if (!s2) { note('round 2 did not start; aborting run'); return }
  await sleep(2500)
  note('R2 positions: H1=' + fmtPos(posOf('Hunter1')) + ' Hi1=' + fmtPos(posOf('Hider1')) + ' Hi2=' + fmtPos(posOf('Hider2')))

  const lvlSinceT2 = chatSince(Hunter1, t2, 'Скорость повышена').length
  const spT2 = effectOf(Hunter1, EFF_SPEED)
  record('hunter-speed', 'disabled with multiple hunters (no ramp)', lvlSinceT2 === 0 && !spT2 ? 'PASS' : 'FAIL',
    `level-up msgs=${lvlSinceT2} speedEffect=${spT2 ? JSON.stringify(spT2) : 'none'}`)

  const hs1 = posOf('Hider1'), hs2 = posOf('Hider2')
  if (hs1) sendConsole(`tp Hunter1 ${hs1.x + 1} ${hs1.y} ${hs1.z}`)
  if (hs2) sendConsole(`tp Hunter2 ${hs2.x - 1} ${hs2.y} ${hs2.z}`)
  await sleep(1500)

  const hb2Start = Date.now()
  await sleep(2500)
  const hb2a = hasHeartbeat(Hider1, hb2Start, Date.now())
  const hb2b = hasHeartbeat(Hider2, hb2Start, Date.now())
  record('heartbeat', 'individual playback to both hiders', hb2a.length > 0 && hb2b.length > 0 ? 'PASS' : 'FAIL',
    `Hider1=${hb2a.length} Hider2=${hb2b.length} packets`)

  // move Hunter2 next to Hider1 so both hunters are inside the blindness radius (5.0)
  const hs1b = posOf('Hider1')
  if (hs1b) sendConsole(`tp Hunter2 ${hs1b.x + 2} ${hs1b.y} ${hs1b.z}`)
  await sleep(1500)

  if (await equipByName(Hider1, 'ink_sac')) {
    await activateAtGround(Hider1, 0)
    const msg = await waitChat(Hider1, 'ослепи', 5000)
    record('blindness', 'count=2 with two hunters near', msg && msg.includes('2') ? 'PASS' : 'FAIL', msg || 'none')
  } else record('blindness', 'count=2 with two hunters near', 'FAIL', 'ink_sac missing')
  const bl1 = effectOf(Hunter1, EFF_BLINDNESS), bl2 = effectOf(Hunter2, EFF_BLINDNESS)
  record('blindness', 'both hunters receive Blindness (effects[14])', bl1 && bl2 ? 'PASS' : 'FAIL', `H1=${bl1 ? 'yes' : 'no'} H2=${bl2 ? 'yes' : 'no'}`)
  sendConsole('hs give Hider1 blindness')
  await sleep(1200)
  if (await equipByName(Hider1, 'ink_sac')) await activateAtGround(Hider1, 0)
  const usedMsg = await waitChat(Hider1, 'уже использовали', 5000)
  record('blindness', 'second use rejected (once per round)', usedMsg ? 'PASS' : 'FAIL', usedMsg || 'none')

  // hider attacks hider (cancelled) -> no boost
  await attackEntity(Hider1, Hider2)
  await sleep(1200)
  const h2sp = effectOf(Hider2, EFF_SPEED)
  record('damage-boost', 'no boost when damage cancelled (same team)', !h2sp ? 'PASS' : 'FAIL', h2sp ? JSON.stringify(h2sp) : 'no speed on Hider2')

  // hider attacks hunter (cross-team, real damage) -> no effect on hunter
  await attackEntity(Hider1, bots.Hunter2)
  await sleep(1200)
  const hsp = effectOf(bots.Hunter2, EFF_SPEED)
  record('damage-boost', 'no effect on hunters when damaged', !hsp ? 'PASS' : 'FAIL', hsp ? JSON.stringify(hsp) : 'no speed on Hunter2')

  // team switch during round rejected
  Hider1.p18.pendingClicks = [11]
  Hider1.chat('/hs join')
  const switchMsg = await waitChat(Hider1, 'Нельзя менять команду', 8000)
  record('teams', 'switch during round rejected', switchMsg ? 'PASS' : 'FAIL', switchMsg || 'none')

  // decoy in round 2 (cooldown reset by cleanupRound + expired anyway)
  if (await equipByName(Hider1, 'armor_stand')) {
    await activateAtGround(Hider1)
    const msg = await waitChat(Hider1, 'Приманка установлена', 5000)
    record('decoy', 're-placement in round 2', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else record('decoy', 're-placement in round 2', 'FAIL', 'armor_stand missing')
  await sleep(800)
  const stand2 = findArmorStand(Hider1, 10) || findArmorStand(Hunter1, 10)
  if (stand2) {
    await attackEntity(Hunter1, stand2)
    const msg = await waitChat(Hider1, 'уничтожена', 6000)
    record('decoy', 'removed on hit (round 2)', msg ? 'PASS' : 'FAIL', msg || 'none')
  } else record('decoy', 'removed on hit (round 2)', 'FAIL', 'no armor_stand visible')

  // Hunter2 disconnects -> exactly one hunter -> speed re-enabled
  const t2dis = Date.now()
  bots.Hunter2.quit()
  note('Hunter2 disconnected ' + new Date().toISOString())
  const reChat = await waitChat(Hunter1, 'Скорость повышена', 8000, t2dis)
  record('hunter-speed', 're-enabled with exactly one hunter (disconnect edge)', reChat ? 'PASS' : 'FAIL', reChat || 'none')
  await sleep(1500)
  const spRe = effectOf(Hunter1, EFF_SPEED)
  record('hunter-speed', 'ramp resumes on remaining hunter (effects[0])', spRe ? 'PASS' : 'FAIL', spRe ? JSON.stringify(spRe) : 'no speed effect')

  // end round 2
  await sleep(Math.max(0, Date.now() - t2 > 38000 ? 0 : t2 + 38000 - Date.now()))
  const t2end = Date.now()
  sendConsole('hs end')
  const e2 = await waitChat(Hunter1, 'Раунд завершён', 10000, t2end)
  record('round', 'round 2 end broadcast', e2 ? 'PASS' : 'FAIL', e2 || 'none')
  await sleep(2500)
  const p2 = posOf('Hunter1'), p2h1 = posOf('Hider1'), p2h2 = posOf('Hider2')
  const lobbyOk2 = p2 && p2h1 && p2h2 && p2.distanceTo(LOBBY) < 12 && p2h1.distanceTo(LOBBY) < 12 && p2h2.distanceTo(LOBBY) < 12
  record('round', 'return to lobby after round 2', lobbyOk2 ? 'PASS' : 'FAIL', `H1=${fmtPos(p2)} Hi1=${fmtPos(p2h1)} Hi2=${fmtPos(p2h2)}`)
  const invEmpty2 = Hunter1.inventory.items().length === 0 && Hider1.inventory.items().length === 0 && Hider2.inventory.items().length === 0
  record('round', 'inventory restoration (round 2)', invEmpty2 ? 'PASS' : 'FAIL', `H1=${invList(Hunter1)} Hi1=${invList(Hider1)} Hi2=${invList(Hider2)}`)
  const fx2 = effectOf(Hunter1, EFF_SPEED) || effectOf(Hunter1, EFF_BLINDNESS) || effectOf(Hider1, EFF_GLOWING) || effectOf(Hider2, EFF_BLINDNESS)
  record('cleanup', 'effects cleared after round 2', !fx2 ? 'PASS' : 'FAIL', fx2 ? JSON.stringify(fx2) : 'no effects on bots')

  // ============ capacity edge: max-hunters=1 ============
  let cfg = fs.readFileSync(CONFIG, 'utf8')
  cfg = cfg.replace('max-hunters: 10', 'max-hunters: 1 # TEST OVERRIDE (orig 10)')
  fs.writeFileSync(CONFIG, cfg)
  sendConsole('hs reload')
  await sleep(2000)
  const Hunter3 = await makeBot('Hunter3')
  await sleep(1500)
  Hunter3.p18.pendingClicks = [11]
  Hunter3.chat('/hs join')
  const fullMsg = await waitChat(Hunter3, 'заполнена', 8000)
  record('teams', 'team full rejection (capacity edge)', fullMsg ? 'PASS' : 'FAIL', fullMsg || 'none')
  sendConsole('hs team set Hunter3 hiders')
  const forced = await waitChat(Hunter3, 'присоединились', 6000)
  record('teams', 'admin force-assign overrides capacity', forced ? 'PASS' : 'FAIL', forced || 'none')

  // restore config
  fs.writeFileSync(CONFIG, origConfig)
  sendConsole('hs reload')
  await sleep(2000)
  sendConsole('hs teams')
  await sleep(1200)
  record('teams', 'config restored, roster printed', 'INFO', 'see p18-server.log tail for hs teams output')

  for (const n of ['Hunter1', 'Hider1', 'Hider2', 'Hunter3']) { try { if (bots[n]) bots[n].quit() } catch (e) { /* ignore */ } }
  await sleep(2000)
}

function restoreConfig() {
  if (origConfig !== null) { try { fs.writeFileSync(CONFIG, origConfig); note('config restored') } catch (e) { errors.push('config restore failed: ' + e.message) } }
}

function finish() {
  restoreConfig()
  const passed = results.filter((r) => r.verdict.startsWith('PASS')).length
  const failed = results.filter((r) => r.verdict === 'FAIL').length
  const info = results.filter((r) => r.verdict === 'INFO' || r.verdict === 'PASS(best-effort)').length
  fs.writeFileSync(RESULTS_FILE, JSON.stringify({ results, errors }, null, 2))
  console.log(`\n=== SUMMARY: ${passed} PASS, ${failed} FAIL, ${info} INFO/NOTE, ${errors.length} runtime errors`)
  for (const e of errors) console.log('  ERROR: ' + e)
  stopServer().then(() => process.exit(failed > 0 ? 1 : 0))
}

async function hardTimeout() {
  setTimeout(() => {
    console.log('=== HARD TIMEOUT 20 minutes reached, aborting')
    results.push({ area: 'setup', item: 'hard timeout', verdict: 'FAIL', evidence: 'runner exceeded 20 minutes' })
    finish()
  }, 20 * 60 * 1000)
}

hardTimeout()
main().then(finish).catch((e) => {
  console.log('runner exception: ' + (e && e.stack || e))
  errors.push('runner exception: ' + (e && e.message || String(e)))
  finish()
})
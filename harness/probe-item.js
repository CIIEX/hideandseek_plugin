// P18 item-use probe v3: decisive discrimination.
// Q1: does the use_item packet get written by mineflayer (client-side hook)?
// Q2: does a vanilla use_item interaction (snowball throw) have any server effect?
// Q3: does the plugin decoy item activate in a running round (exact runner scenario)?
'use strict'
const { spawn } = require('child_process')
const path = require('path')
const fs = require('fs')
const mineflayer = require('mineflayer')

const TEST_SERVER = path.join(__dirname, '..')
const JAVA = process.env.HH_JAVA || 'C:\\Program Files\\Eclipse Adoptium\\jdk-21.0.7.6-hotspot\\bin\\java.exe'
const PAPER_JAR = path.join(TEST_SERVER, 'paper-1.21.11-133.jar')
const CONFIG = path.join(TEST_SERVER, 'plugins', 'HunterAndHider', 'config.yml')
const CONFIG_BACKUP = path.join(TEST_SERVER, 'plugins', 'HunterAndHider', 'config.yml.p18-backup')
const SERVER_LOG = path.join(__dirname, 'probe-server.log')

const sleep = (ms) => new Promise(r => setTimeout(r, ms))
function log(...a) { console.log(...a) }

let serverProc = null
let serverOut = null
let logOffset = 0
let configPatched = false

function patchConfig() {
  if (!fs.existsSync(CONFIG_BACKUP)) fs.copyFileSync(CONFIG, CONFIG_BACKUP)
  configPatched = true
  let c = fs.readFileSync(CONFIG_BACKUP, 'utf8')
  c = c.replace(/lobby-spawn:\s*\{[^}]*\}/, 'lobby-spawn: { world: world, x: 0, y: 86, z: 0 }')
  c = c.replace(/hunter-spawn:\s*\{[^}]*\}/, 'hunter-spawn: { world: world, x: 200, y: 80, z: 0 }')
  c = c.replace(/hider-spawn:\s*\{[^}]*\}/, 'hider-spawn: { world: world, x: -9, y: 85, z: 3 }')
  fs.writeFileSync(CONFIG, c)
}
function restoreConfig() {
  if (configPatched && fs.existsSync(CONFIG_BACKUP)) { fs.copyFileSync(CONFIG_BACKUP, CONFIG); configPatched = false }
}
function startServer() {
  return new Promise((resolve, reject) => {
    serverOut = fs.createWriteStream(SERVER_LOG)
    serverProc = spawn(JAVA, ['-Xms1G', '-Xmx2G', '-jar', PAPER_JAR, 'nogui'], { cwd: TEST_SERVER, stdio: ['pipe', 'pipe', 'pipe'] })
    serverProc.stdout.pipe(serverOut)
    serverProc.stderr.pipe(serverOut, { end: false })
    let ready = false
    let buf = ''
    const timer = setTimeout(() => { if (!ready) reject(new Error('server start timeout')) }, 180000)
    const onData = (chunk) => {
      buf += chunk.toString()
      if (buf.length > 200000) buf = buf.slice(-100000)
      if (!ready && /Done \([\d.]+s\)!|For help, type "help"/.test(buf)) {
        ready = true
        clearTimeout(timer)
        serverProc.stdout.removeListener('data', onData)
        resolve()
      }
    }
    serverProc.stdout.on('data', onData)
    serverProc.on('exit', (code) => { if (!ready) { clearTimeout(timer); reject(new Error('server exited early: ' + code)) } })
  })
}
function sendConsole(cmd) { if (serverProc && serverProc.stdin.writable) serverProc.stdin.write(cmd + '\n') }
function markLog() { try { logOffset = fs.statSync(SERVER_LOG).size } catch { logOffset = 0 } }
function logSince(offset) {
  try {
    const content = fs.readFileSync(SERVER_LOG, 'utf8')
    return content.slice(Math.max(0, Math.min(offset, content.length)))
  } catch { return '' }
}

const t0 = Date.now()
function makeBot(name) {
  return new Promise((resolve) => {
    const bot = mineflayer.createBot({ host: '127.0.0.1', port: 25565, username: name, auth: 'offline', version: '1.21.11' })
    bot.p18 = { chatLines: [], pendingClicks: [], events: [], useItemWrites: [], writeErrors: [] }
    const ev = (s) => bot.p18.events.push(`${((Date.now() - t0) / 1000).toFixed(1)}s ${s}`)
    bot.on('chat', (username, message) => { bot.p18.chatLines.push({ username, message, time: Date.now() }) })
    bot.on('spawn', () => {
      ev(`spawn at ${bot.entity.position.x.toFixed(1)},${bot.entity.position.y.toFixed(1)},${bot.entity.position.z.toFixed(1)} hp=${bot.health} food=${bot.food}`)
      const origWrite = bot._client.write.bind(bot._client)
      bot._client.write = (pname, params) => {
        if (pname === 'use_item') {
          try { bot.p18.useItemWrites.push({ t: Date.now(), params: JSON.parse(JSON.stringify(params)) }) } catch { bot.p18.useItemWrites.push({ t: Date.now(), params: 'unserializable' }) }
        }
        return origWrite(pname, params)
      }
    })
    bot.on('move', (oldPos) => {
      if (!bot.entity) return
      const v = bot.entity.velocity
      if (Math.abs(v.x) > 0.01 || Math.abs(v.y) > 0.01 || Math.abs(v.z) > 0.01) {
        ev(`moved ${oldPos.x.toFixed(1)},${oldPos.y.toFixed(1)},${oldPos.z.toFixed(1)} -> ${bot.entity.position.x.toFixed(1)},${bot.entity.position.y.toFixed(1)},${bot.entity.position.z.toFixed(1)} vel=${v.x.toFixed(2)},${v.y.toFixed(2)},${v.z.toFixed(2)}`)
      }
    })
    bot.on('respawn', () => ev(`respawn at ${bot.entity.position.x.toFixed(1)},${bot.entity.position.y.toFixed(1)},${bot.entity.position.z.toFixed(1)}`))
    bot.on('death', () => ev(`death at ${bot.entity.position.x.toFixed(1)},${bot.entity.position.y.toFixed(1)},${bot.entity.position.z.toFixed(1)}`))
    bot.on('kicked', (r) => ev(`KICKED ${JSON.stringify(r).slice(0, 120)}`))
    bot.on('error', (e) => ev(`error ${e.message}`))
    bot.on('end', (r) => { ev(`ended ${JSON.stringify(r).slice(0, 120)}`); if (name === 'P18_probe2') resolve(bot) })
    bot.on('windowOpen', (window) => {
      ev(`windowOpen ${window.title}`)
      setTimeout(() => {
        for (const slot of bot.p18.pendingClicks) {
          try { bot.clickWindow(slot, 0, 0); ev(`clicked slot ${slot}`) } catch (e) { ev(`clickWindow error ${e.message}`) }
        }
        bot.p18.pendingClicks = []
      }, 1200)
    })
    bot.once('spawn', () => resolve(bot))
  })
}

async function waitChat(bot, substr, timeoutMs = 10000) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    const hit = bot.p18.chatLines.find((c) => c.message.includes(substr))
    if (hit) return hit.message
    await sleep(100)
  }
  return null
}

async function equipByName(bot, itemName) {
  const item = bot.inventory.items().find((i) => i.name === itemName)
  if (!item) { log(`[${bot.username}] cannot find ${itemName}; inventory=${bot.inventory.items().map((i) => i.name + 'x' + i.count).join(',')}`); return false }
  if (item.slot === undefined || item.slot < 36 || item.slot > 44) { log(`[${bot.username}] ${itemName} in slot ${item.slot}, not hotbar`); return false }
  bot.setQuickBarSlot(item.slot - 36)
  await sleep(300)
  return true
}

async function activateAtGround(bot, lookPitch = 1.1) {
  if (!bot.entity) return 'no entity'
  // find a solid block below within 6 blocks
  let ground = null
  for (let dy = -1; dy >= -6; dy--) {
    const b = bot.blockAt(bot.entity.position.offset(0, dy, 0))
    if (b && b.name !== 'air' && b.boundingBox !== 'empty') { ground = b; break }
  }
  const info = {
    t: Date.now(),
    pos: bot.entity.position.clone(),
    vel: bot.entity.velocity.clone(),
    yaw: bot.entity.yaw,
    pitch: bot.entity.pitch,
    held: bot.heldItem ? bot.heldItem.name : null,
    ground: ground ? { name: ground.name, pos: ground.position.clone() } : null
  }
  bot.look(bot.entity.yaw, lookPitch, true)
  bot.activateItem()
  return info
}

function countItem(bot, name) {
  return bot.inventory.items().filter((i) => i.name === name).reduce((s, i) => s + i.count, 0)
}

function findEntity(bot, name, maxDist = 12) {
  const p = bot.entity ? bot.entity.position : { x: 0, y: 0, z: 0 }
  return Object.values(bot.entities).find((e) => e.name === name && e.position.distanceTo(p) < maxDist)
}

// direction vector from yaw/pitch (minecraft convention)
function dirVec(yaw, pitch) {
  return {
    x: -Math.sin(yaw) * Math.cos(pitch),
    y: Math.sin(pitch),
    z: Math.cos(yaw) * Math.cos(pitch)
  }
}

async function main() {
  log('=== P18 item-use probe v3 ===')
  patchConfig()
  log('config patched')
  await startServer()
  log('server ready')
  await sleep(3000)

  const bots = []
  const H = await makeBot('P18_probe2') // hider
  bots.push(H)
  const Hu = await makeBot('P18_probe_h') // hunter (needed to start a round)
  bots.push(Hu)
  await sleep(2000)

  // join hiders: /hs join -> menu -> click 15
  log('[join] HiderP joins hiders')
  H.p18.pendingClicks = [15]
  H.chat('/hs join')
  const joinMsg = await waitChat(H, 'присоединились')
  log(`[join] hider join message: ${joinMsg || 'NONE'}`)

  // join hunters: click 11
  log('[join] HunterP joins hunters')
  Hu.p18.pendingClicks = [11]
  Hu.chat('/hs join')
  const joinMsg2 = await waitChat(Hu, 'присоединились')
  log(`[join] hunter join message: ${joinMsg2 || 'NONE'}`)

  // start round
  sendConsole('hs start')
  const startMsg = await waitChat(H, 'Раунд начался')
  log(`[round] start message: ${startMsg || 'NONE'}`)
  await sleep(4000)
  log(`[round] HiderP pos after spawn-teleport: ${H.entity ? H.entity.position.toString() : 'none'}`)

  // ---------- vanilla control: snowball (aim-independent) ----------
  log('[snowball] giving 3 snowballs')
  sendConsole('give P18_probe2 snowball 3')
  await sleep(1500)
  const snowBefore = countItem(H, 'snowball')
  log(`[snowball] count before = ${snowBefore}`)
  if (snowBefore > 0) {
    await equipByName(H, 'snowball')
    await sleep(300)
    H.look(H.entity.yaw, 0.3)
    const snowInfo = await activateAtGround(H, 0.3)
    log(`[snowball] activate info: held=${snowInfo.held} ground=${snowInfo.ground ? snowInfo.ground.name : 'none'} writes=${H.p18.useItemWrites.length}`)
    await sleep(2000)
    const snowAfter = countItem(H, 'snowball')
    const snowEntity = findEntity(H, 'snowball')
    log(`[snowball] count after = ${snowAfter} (consumed=${snowBefore - snowAfter}) projectileEntity=${snowEntity ? snowEntity.name : 'none'}`)
    log(`[snowball] RESULT: ${snowAfter < snowBefore ? 'USE_ITEM WORKS' : 'use_item has NO effect'}`)
  } else {
    log('[snowball] RESULT: give failed')
  }

  // ---------- vanilla control: stone on ground (aim-dependent) ----------
  // NOTE: mineflayer pitch convention: negative = looking DOWN (opposite of vanilla).
  log('[stone] giving 5 stone')
  sendConsole('give P18_probe2 stone 5')
  await sleep(1500)
  const stoneBefore = countItem(H, 'stone')
  log(`[stone] count before = ${stoneBefore}`)
  if (stoneBefore > 0) {
    await equipByName(H, 'stone')
    await sleep(300)
    const stoneInfo = await activateAtGround(H, -1.2)
    log(`[stone] activate info: held=${stoneInfo.held} ground=${stoneInfo.ground ? stoneInfo.ground.name + '@' + stoneInfo.ground.pos : 'none'} vel=${stoneInfo.vel.toString()} pos=${stoneInfo.pos.toString()}`)
    await sleep(2000)
    const stoneAfter = countItem(H, 'stone')
    log(`[stone] count after = ${stoneAfter} (consumed=${stoneBefore - stoneAfter})`)
    // check for a newly placed stone block near the bot (ground level, ahead of aim)
    let placed = null
    for (let dx = -3; dx <= 3 && !placed; dx++) {
      for (let dz = -3; dz <= 3 && !placed; dz++) {
        const b = H.blockAt(H.entity.position.offset(dx, -2, dz))
        if (b && b.name === 'stone') { placed = b.position.clone(); break }
      }
    }
    log(`[stone] RESULT: ${stoneAfter < stoneBefore ? 'PLACED (consumed)' : 'NOT consumed'}; nearby stone block: ${placed ? placed.toString() : 'none'}`)
  } else {
    log('[stone] RESULT: give failed')
  }

  // ---------- plugin decoy in running round (proper downward aim) ----------
  log('[decoy] giving decoy via hs give')
  sendConsole('hs give P18_probe2 decoy')
  await sleep(1500)
  const decoyBefore = countItem(H, 'armor_stand')
  log(`[decoy] armor_stand count before = ${decoyBefore}`)
  if (decoyBefore > 0) {
    await equipByName(H, 'armor_stand')
    await sleep(300)
    const decoyInfo = await activateAtGround(H, -1.1)
    log(`[decoy] activate info: held=${decoyInfo.held} ground=${decoyInfo.ground ? decoyInfo.ground.name + '@' + decoyInfo.ground.pos : 'none'} pos=${decoyInfo.pos.toString()}`)
    await sleep(2500)
    const decoyAfter = countItem(H, 'armor_stand')
    const stand = findEntity(H, 'armor_stand')
    log(`[decoy] count after = ${decoyAfter}; armor_stand entity visible = ${stand ? stand.name + '@' + stand.position.toString() : 'none'}`)
    const decoyMsg = await waitChat(H, 'Приманка', 2000)
    log(`[decoy] message: ${decoyMsg || 'NONE'}`)
    log(`[decoy] RESULT: ${decoyMsg ? 'ACTIVATED' : 'NO ACTIVATION (down-aim)'}`)
  } else {
    log('[decoy] RESULT: give failed')
  }

  // ---------- decoy with UP aim: discriminates event-fires vs aim ----------
  log('[decoy-up] second decoy, looking UP (expect no-block message if event fires)')
  sendConsole('hs give P18_probe2 decoy')
  await sleep(1500)
  if (await equipByName(H, 'armor_stand')) {
    const upInfo = await activateAtGround(H, 1.1)
    log(`[decoy-up] activate info: held=${upInfo.held} pos=${upInfo.pos.toString()}`)
    await sleep(2000)
    const upMsg = await waitChat(H, 'Приманка', 2000)
    log(`[decoy-up] message: ${upMsg || 'NONE'}`)
    log(`[decoy-up] RESULT: ${upMsg ? 'EVENT FIRES (aim-independent)' : 'NO MESSAGE (event not firing?)'}`)
  }

  // ---------- summary of use_item writes ----------
  log(`\n[write-hook] total use_item writes: ${H.p18.useItemWrites.length}`)
  for (const w of H.p18.useItemWrites) {
    log(`  ${((w.t - t0) / 1000).toFixed(1)}s ${JSON.stringify(w.params)}`)
  }
  log(`[events] ${H.p18.events.join('\n         ')}`)

  // server log tail
  const tail = logSince(logOffset).split('\n').slice(-30).join('\n')
  log(`\n[server-log tail]\n${tail}`)

  for (const b of bots) { try { b.quit('probe done') } catch {} }
  await sleep(2000)
  restoreConfig()
  log('config restored')
  if (serverProc) { serverProc.stdin.write('stop\n'); serverProc.kill('SIGTERM') }
  await sleep(3000)
  log('=== probe v3 finished ===')
}

main().catch((e) => {
  console.error('probe error:', e)
  restoreConfig()
  if (serverProc) { serverProc.stdin.write('stop\n'); serverProc.kill('SIGTERM') }
  process.exit(1)
})
// Makes the landing page's pictures from the demo, in both themes and languages. Run it after changing how those pages
// look: `npm run dev`, then `node scripts/landing-pictures.mjs [address of the web app]`. Needs Chrome.
import { spawn } from 'node:child_process'
import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const site = process.argv[2] ?? 'http://localhost:5173'
const folder = new URL('../src/features/landing/pictures/', import.meta.url).pathname
const profile = mkdtempSync(join(tmpdir(), 'landing-pictures-'))
const chrome = spawn(process.env.CHROME ?? 'google-chrome', ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'])

// The part of the page to show, and how wide the window is. A part without a height is shown whole.
const pictures = [
  { name: 'dashboard', path: '', width: 1280, height: 760 },
  { name: 'phone', path: '', width: 390, height: 560 },
  { name: 'returns', path: '/investments', width: 560, part: '[data-tour=returns]' },
  { name: 'spending', path: '/banking', width: 560, part: '[data-tour=spending]' },
  { name: 'social', path: '/social', width: 560, part: '[data-tour=social]' },
]

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

const connect = async (address) => {
  const socket = new WebSocket(address)
  await new Promise((resolve, reject) => {
    socket.onopen = resolve
    socket.onerror = reject
  })
  const waiting = new Map()
  socket.onmessage = ({ data }) => {
    const { id, result, error } = JSON.parse(data)
    waiting.get(id)?.(error ? Promise.reject(new Error(error.message)) : result)
  }
  let count = 0
  return (method, params = {}) =>
    new Promise((resolve) => {
      waiting.set(++count, resolve)
      socket.send(JSON.stringify({ id: count, method, params }))
    })
}

const take = async (send, theme, language) => {
  const run = async (expression) => (await send('Runtime.evaluate', { expression, returnByValue: true })).result.value
  await send('Page.enable')
  await send('Emulation.setScrollbarsHidden', { hidden: true })
  await send('Page.addScriptToEvaluateOnNewDocument', {
    source: `localStorage.setItem('theme', '${theme}'); localStorage.setItem('language', '${language}'); sessionStorage.setItem('demo-tour-seen', 'true')`,
  })
  for (const { name, path, width, height, part = '[data-tour=netWorth]' } of pictures) {
    // Tall enough for every part, because Chrome resizes the page to take what's outside the window, and charts with it
    await send('Emulation.setDeviceMetricsOverride', { width, height: height ?? 3000, deviceScaleFactor: width > 1000 ? 1.5 : 2, mobile: width < 821 })
    await send('Page.navigate', { url: `${site}/demo${path}` })
    for (let tries = 0; !(await run(`Boolean(document.querySelector('${part}') && document.querySelector('main > section[aria-label=Demo]'))`)); tries++) {
      if (tries > 50) throw new Error(`${part} isn't on ${path || '/'}`)
      await wait(200)
    }
    // It says that it's a demo, which the pictures don't need
    await run(`document.querySelector('main > section[aria-label=Demo]').style.display = 'none'`)
    // Charts grow into their place
    await wait(2500)
    const box = await run(`(() => {
      const { left, top, width } = document.querySelector('${part}').getBoundingClientRect()
      return { x: left + scrollX, y: top + scrollY, width }
    })()`)
    const clip = height ? { x: 0, y: 0, width, height } : { ...box, height: box.width * 0.75 }
    const { data } = await send('Page.captureScreenshot', { format: 'webp', quality: 80, clip: { ...clip, scale: 1 } })
    writeFileSync(`${folder}${name}-${theme}-${language}.webp`, Buffer.from(data, 'base64'))
  }
}

const closed = new Promise((resolve) => chrome.on('exit', resolve))
try {
  const address = await new Promise((resolve, reject) => {
    chrome.on('error', reject)
    chrome.stderr.on('data', (text) => {
      const found = /ws:\/\/\S+/.exec(String(text))
      if (found) resolve(found[0])
    })
  })
  const browser = await connect(address)
  // At the same time, each with its own storage, because that's where the theme and the language are
  await Promise.all(
    ['light', 'dark'].flatMap((theme) =>
      ['en', 'pl'].map(async (language) => {
        const { browserContextId } = await browser('Target.createBrowserContext')
        const { targetId } = await browser('Target.createTarget', { url: 'about:blank', browserContextId })
        await take(await connect(`ws://${new URL(address).host}/devtools/page/${targetId}`), theme, language)
      }),
    ),
  )
  await browser('Browser.close')
} finally {
  chrome.kill()
  await closed
  // Chrome's helpers end a moment after it, and write there until then
  for (let tries = 0; existsSync(profile) && tries < 10; tries++) {
    await wait(500)
    try {
      rmSync(profile, { recursive: true, force: true })
    } catch {
      // Tried again
    }
  }
}
process.exit()

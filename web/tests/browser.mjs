// Run after the production build, from web/ via npm run test:browser.
import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { once } from 'node:events'
import { mkdtemp, rm, rmdir } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { chromium } from 'playwright-core'
import { preview } from 'vite'

const root = fileURLToPath(new URL('../../', import.meta.url))
const origin = 'http://127.0.0.1:5179'
const directory = await mkdtemp(join(tmpdir(), 'dropi-browser-'))
const secret = () => randomBytes(32).toString('base64url')
const credential = secret()
const device = secret()
let server, service, context

async function startBackend(owner) {
  const python = join(root, process.platform === 'win32' ? '.venv/Scripts/python.exe' : '.venv/bin/python')
  const proc = spawn(python, ['-m', 'uvicorn', 'backend.main:app', '--host', '127.0.0.1', '--port', '8019', '--no-access-log'], {
    cwd: root, windowsHide: true, stdio: ['ignore', 'ignore', 'pipe'],
    env: { ...process.env, DROPI_WEB_ORIGIN: origin, DROPI_SECURE_COOKIE: 'false', DROPI_OWNER_SECRET: owner,
      DROPI_DEVICE_TOKEN: device, DROPI_DB_PATH: join(directory, 'test.sqlite3') },
  })
  const stopped = once(proc, 'exit')
  service = async () => { proc.kill(); await stopped }
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('Timed out starting the test API')), 15000)
    proc.stderr.on('data', chunk => { if (chunk.includes('Uvicorn running on')) { clearTimeout(timer); resolve() } })
    proc.once('error', error => { clearTimeout(timer); reject(error) })
    proc.once('exit', () => { clearTimeout(timer); reject(new Error('Test API stopped. Check port 8019 and Python dependencies.')) })
  })
}

try {
  await startBackend(credential)
  const target = 'http://127.0.0.1:8019'
  server = await preview({ root: join(root, 'web'), logLevel: 'error', preview: {
    host: '127.0.0.1', port: 5179, strictPort: true, proxy: { '^/api/v1(?:/|\\?|$)': target, '^/health(?:\\?|$)': target },
  } })
  context = await chromium.launchPersistentContext('', process.env.DROPI_TEST_BROWSER
    ? { executablePath: process.env.DROPI_TEST_BROWSER } : { channel: 'chrome' })
  const page = await context.newPage()
  page.setDefaultTimeout(10000)
  const errors = []
  page.on('pageerror', error => errors.push(error.message))
  const button = name => page.getByRole('button', { name, exact: true })
  const editor = page.getByLabel('Your thought')
  const raw = '  A disposable browser thought\n'
  async function layout(width) {
    await page.setViewportSize({ width, height: 900 })
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'Horizontal overflow at ' + width)
  }
  async function signIn(owner = credential) {
    await page.getByLabel('Owner credential').fill(owner)
    await button('Sign in').click()
    await button('Sign out').waitFor()
  }
  async function signOut() {
    await button('Sign out').click()
    await button('Confirm sign out').click()
    await page.getByLabel('Owner credential').waitFor()
  }
  async function capture(text) {
    await button('Capture').click()
    await editor.fill(text)
    await editor.press('Control+Enter')
    await page.waitForFunction(() => document.activeElement?.id === 'thought' && document.activeElement.value === '')
  }
  const row = text => page.locator('.entry').filter({ hasText: text })
  const apiRoute = '**/api/v1/captures'
  async function interceptPosts(handler) {
    await page.route(apiRoute, route => route.request().method() === 'POST' ? handler(route) : route.continue())
  }
  async function records() {
    return page.evaluate(async () => {
      const response = await fetch('/api/v1/captures', { cache: 'no-store' })
      if (!response.ok) throw new Error('Unable to read test records')
      return response.json()
    })
  }

  await page.goto(origin)
  for (const width of [1440, 390]) await layout(width)
  await page.getByLabel('Owner credential').fill('incorrect')
  await button('Sign in').click()
  await page.getByRole('alert').filter({ hasText: 'not accepted' }).waitFor()
  await signIn()
  await page.waitForFunction(() => !!navigator.serviceWorker.controller)
  const cdp = await context.newCDPSession(page)
  const { errors: manifestErrors } = await cdp.send('Page.getAppManifest')
  assert.deepEqual(manifestErrors, [])
  const eligibility = await cdp.send('Page.getInstallabilityErrors')
  assert.deepEqual(eligibility.installabilityErrors, [])
  for (const width of [390, 1440]) {
    await button('Capture').click()
    await layout(width)
    await button('Inbox').click()
    await layout(width)
  }

  await button('Capture').click()
  await editor.fill(raw)
  const quotaFailure = await page.evaluateHandle(() => {
    const original = IDBObjectStore.prototype.add
    IDBObjectStore.prototype.add = () => { throw new DOMException('No space', 'QuotaExceededError') }
    return () => { IDBObjectStore.prototype.add = original }
  })
  await button('Save drop').click()
  await page.getByRole('alert').filter({ hasText: 'Your draft is still here' }).waitFor()
  assert.equal(await editor.inputValue(), raw)
  assert.equal((await records()).length, 0)
  await quotaFailure.evaluate(restore => restore())
  await quotaFailure.dispose()
  await capture(raw)
  await button('Inbox').click()
  const original = row(raw.trim())
  await original.getByText('Synced', { exact: true }).waitFor()
  await original.getByRole('button', { name: 'Edit', exact: true }).click()
  assert.equal(await original.getByLabel('Edit text').evaluate(input => input === document.activeElement), true)
  await original.getByLabel('Edit text').fill('Edited browser thought')
  await button('Save changes').click()
  await original.locator('.drop-text').filter({ hasText: 'Edited browser thought' }).waitFor()
  await original.locator('summary').click()
  assert.equal(await original.locator('.original').textContent(), raw)
  await context.grantPermissions(['clipboard-read', 'clipboard-write'], { origin })
  await button('Copy inbox').click()
  assert.equal(await page.evaluate(() => navigator.clipboard.readText()), 'Edited browser thought')
  await button('Copy').click()
  assert.equal(await page.evaluate(() => navigator.clipboard.readText()), 'Edited browser thought')
  await button('Delete').click()
  await button('Cancel').click()
  await context.setOffline(true)
  await page.getByText('Offline', { exact: true }).waitFor()
  assert.equal(await button('Edit').isDisabled(), true)
  assert.equal(await button('Delete').isDisabled(), true)
  await context.setOffline(false)
  await button('Delete').click()
  await button('Delete permanently').click()
  await page.getByRole('heading', { name: 'Your inbox is empty' }).waitFor()
  console.log('PASS login, 390/1440 px layout, keyboard save/focus, edit/raw, copy, offline controls, confirmed deletion.')

  await context.setOffline(true)
  const localText = 'An offline thought'
  await capture(localText)
  await page.reload()
  await button('Inbox').click()
  await row(localText).getByText('Pending', { exact: true }).waitFor()
  await layout(390)
  const shellPaths = await page.evaluate(async () => {
    const keys = await caches.keys()
    const cache = await caches.open(keys.find(key => key.startsWith('dropi-shell-')))
    return (await cache.keys()).map(r => new URL(r.url).pathname)
  })
  assert.ok(shellPaths.includes('/index.html') && shellPaths.some(path => path.endsWith('.js')))
  assert.ok(shellPaths.every(path => /^\/(assets\/[^/]+\.(js|css)|index\.html|manifest\.webmanifest|[\w-]+\.png)$/.test(path)))

  const attempts = []
  let lostAcknowledgement
  const lost = new Promise(resolve => { lostAcknowledgement = resolve })
  await interceptPosts(async route => {
    attempts.push(route.request().postDataJSON())
    if (attempts.length === 1) {
      // Commit to real SQLite, then lose the reply on its way to the browser.
      assert.equal((await route.fetch()).status(), 201)
      await route.abort()
      lostAcknowledgement()
    } else await route.continue()
  })
  await context.setOffline(false)
  await Promise.race([lost, new Promise((_, reject) => { setTimeout(() => reject(new Error('No committed create on reconnect')), 12000).unref() })])
  await page.getByRole('alert').filter({ hasText: 'try again' }).waitFor()
  await row(localText).getByText('Pending', { exact: true }).waitFor()
  await button('Retry sync').click()
  await row(localText).getByText('Synced', { exact: true }).waitFor()
  assert.equal(attempts.length, 2)
  assert.deepEqual(attempts[0], attempts[1])
  assert.equal((await records()).length, 1)
  assert.equal(await row(localText).count(), 1)
  await page.unroute(apiRoute)
  console.log('PASS offline reload, shell-only cache, lost acknowledgement, identical payload retry, single reconciled record.')

  const held = 'Retain this pending capture'
  const unavailable = route => route.fulfill({ status: 503, body: '' })
  await interceptPosts(unavailable)
  await capture(held)
  await button('Inbox').click()
  await row(held).getByText('Pending', { exact: true }).waitFor()
  await button('Capture').click()
  await editor.fill('Keep this unfinished draft')
  await page.unroute(apiRoute)
  await context.clearCookies()
  await button('Retry sync').click()
  await page.getByLabel('Owner credential').waitFor()
  assert.equal(await page.getByText(held, { exact: true }).count(), 0)
  await interceptPosts(unavailable)
  await signIn()
  assert.equal(await editor.inputValue(), 'Keep this unfinished draft')
  await button('Inbox').click()
  await row(held).getByText('Pending', { exact: true }).waitFor()
  await signOut()

  // An owner-credential rotation exercises isolation against a second valid login.
  await service()
  const other = secret()
  await startBackend(other)
  await signIn(other)
  await button('Inbox').click()
  await row(localText).waitFor()
  assert.equal(await row(held).count(), 0)
  await signOut()
  await service()
  await startBackend(credential)
  await page.unroute(apiRoute)
  await signIn()
  await button('Inbox').click()
  await row(held).getByText('Synced', { exact: true }).waitFor()
  assert.equal((await records()).filter(item => item.raw_text === held).length, 1)
  console.log('PASS 503 retention, expiry and draft recovery, logout retention, owner isolation, startup replay.')

  let conflictAttempts = 0
  await interceptPosts(route => {
    conflictAttempts++
    return route.fulfill({ status: 409, contentType: 'application/json', body: '{"detail":"capture_deleted"}' })
  })
  await capture('Terminal conflict')
  await button('Inbox').click()
  await row('Terminal conflict').getByText('Needs attention', { exact: true }).waitFor()
  await button('Retry sync').click()
  await button('Retry sync').waitFor()
  assert.equal(conflictAttempts, 1)
  await button('Discard local copy').click()
  await button('Confirm discard').click()
  await row('Terminal conflict').waitFor({ state: 'detached' })
  await signOut()
  assert.deepEqual(errors, [])
  console.log('PASS terminal conflict, explicit discard, clean logout, no uncaught page errors.')
} finally {
  await context?.close()
  await server?.close()
  await service?.()
  for (const suffix of ['', '-shm', '-wal', '-journal']) await rm(join(directory, 'test.sqlite3' + suffix), { force: true })
  await rmdir(directory)
}

import { useCallback, useEffect, useRef, useState } from 'react'
import { logout, requiresLogin } from './api'
import { Icon, Lockup } from './Icon'
import { SignIn } from './SignIn'
import { Workspace } from './Workspace'
import { forgetSession, openSession, readSession, watchSession } from './session'
import { today } from './captures'
import type { Draft } from './captures'

export type Scratch = { owner?: string, draft?: Draft, text: string, edits: Map<string, string> }
const clean = (): Scratch => ({ text: '', edits: new Map() })

export function App() {
  const [session, setSession] = useState(readSession)
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [confirm, setConfirm] = useState(false)
  const [shellMessage, setShellMessage] = useState('')
  const [online, setOnline] = useState(navigator.onLine)
  const scratch = useRef<Scratch>({ ...clean(), owner: session?.owner })
  const current = useRef(session)
  current.current = session
  const expire = useCallback(() => {
    if (current.current) forgetSession(current.current)
    current.current = null
    setSession(null)
    setConfirm(false)
    setNotice('Your session ended. Sign in again to resume.')
  }, [])
  useEffect(() => session ? watchSession(session, expire) : undefined, [session, expire])
  useEffect(() => {
    const update = () => setOnline(navigator.onLine)
    window.addEventListener('online', update)
    window.addEventListener('offline', update)
    return () => { window.removeEventListener('online', update); window.removeEventListener('offline', update) }
  }, [])
  useEffect(() => {
    if (!import.meta.env.PROD) return
    if (!('serviceWorker' in navigator)) { setShellMessage('Offline reopening is unavailable in this browser context.'); return }
    navigator.serviceWorker.register('/sw.js')
      .then(() => navigator.serviceWorker.ready)
      .then(() => setShellMessage('The offline app shell is ready on this device.'))
      .catch(() => setShellMessage('The offline app shell could not be installed. Open DropI online and reload to try again.'))
  }, [])
  async function connect(token: string, credential: string) {
    const next = await openSession(token, credential)
    if (scratch.current.owner !== next.owner) scratch.current = clean()
    scratch.current.owner = next.owner
    setSession(next)
    setNotice('')
  }
  async function signOut() {
    if (!session || busy) return
    setBusy(true)
    try {
      await logout(session.csrf)
      forgetSession(session)
      setSession(null)
      scratch.current = clean()
      setConfirm(false)
      setNotice('')
    } catch (cause) {
      if (requiresLogin(cause)) expire()
      else setNotice('Sign-out could not be confirmed. Reconnect and try again.')
    } finally { setBusy(false) }
  }
  if (!session) return <SignIn onLogin={connect} notice={notice}/>
  const date = today()
  return <div className="app">
    <div className="frame">
      <aside className="rail">
        <div className="rail-brand"><Lockup height={54}/></div>
        <div className="datebox" aria-label={`${date.weekday} ${date.day} ${date.month}`}>
          <span className="date-num">{date.day}</span>
          <span className="date-name">{date.weekday}</span>
          <span className="date-month">{date.month}</span>
        </div>
        <div className="rail-meta">
          <span className={'connection' + (online ? '' : ' offline')} role="status">{online ? 'Online' : 'Offline'}</span>
          <button className="quiet" onClick={() => setConfirm(true)}><Icon name="exit" size={16}/>Sign out</button>
        </div>
      </aside>
      <main>
        <h1 className="prompt">Drop a <em>thought</em>.</h1>
        <p className="prompt-sub">Before it slips away.</p>
        {notice && !confirm && <p className="banner" role="alert">{notice}</p>}
        <Workspace key={session.generation} session={session} scratch={scratch.current} online={online} expire={expire}/>
        <footer>
          <details className="help"><summary>Installation &amp; offline capture</summary><p>Open DropI online once on HTTPS or localhost. Use your browser’s install option when offered. On iPhone, open Safari’s Share menu, choose Add to Home Screen, enable Open as Web App if shown, then tap Add.</p>
            <p>In a signed-in tab, Drop it keeps a copy on this device until the server confirms it. Return to DropI or select Retry sync when connected. A new tab or expired session needs an online sign-in with the same owner credential. Clearing site data removes pending drops.</p>{shellMessage && <p role="status">{shellMessage}</p>}</details>
          <p className="colophon">DropI · Drop Idea — a LOPIX sub-product</p>
        </footer>
      </main>
    </div>
    {confirm && <dialog className="sheet-dialog" aria-labelledby="signout-title" ref={el => { if (el && !el.open) el.showModal() }} onClose={() => setConfirm(false)}>
      <h2 id="signout-title">Sign out?</h2>
      <p>Pending drops stay on this device for this owner credential. Unsubmitted typing will be cleared.</p>
      {notice && <p className="field-error" role="alert">{notice}</p>}
      <div className="dialog-actions">
        <button className="solid" onClick={signOut} disabled={busy}>{busy ? 'Signing out…' : 'Confirm sign out'}</button>
        <button className="quiet" autoFocus disabled={busy} onClick={() => setConfirm(false)}>Stay signed in</button>
      </div>
    </dialog>}
  </div>
}

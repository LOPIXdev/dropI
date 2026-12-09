import { useCallback, useEffect, useRef, useState } from 'react'
import type { Scratch } from './App'
import { errorMessage, requiresLogin } from './api'
import { sessions, type RecordDrop } from './captures'
import { deleteDrop, editDrop, listDrops } from './records'
import { Composer } from './Composer'
import { ArchiveHead, Inbox, Pool, mergeInbox } from './Inbox'
import { Icon } from './Icon'
import { readSession, type Session } from './session'
import { useQueue } from './useQueue'

type Props = { session: Session, scratch: Scratch, online: boolean, expire: () => void }
export function Workspace({ session, scratch, online, expire }: Props) {
  const [drops, setDrops] = useState<RecordDrop[]>([])
  const [listState, setListState] = useState<'loading' | 'ready' | 'error'>('loading')
  const [listError, setListError] = useState('')
  const [actionError, setActionError] = useState('')
  const [composerAway, setComposerAway] = useState(false)
  const [lingering, setLingering] = useState(false)
  const version = useRef(0)
  const stage = useRef<HTMLDivElement>(null)
  const current = useCallback(() => readSession()?.generation === session.generation, [session])
  const fail = useCallback((cause: unknown) => {
    if (!current()) return
    if (requiresLogin(cause)) expire()
    else setActionError(errorMessage(cause))
  }, [current, expire])
  const refresh = useCallback(async () => {
    const run = ++version.current
    if (!navigator.onLine || !current()) return
    // Keep what is on screen while a background refresh runs; only the first load shows a skeleton.
    try {
      const records = await listDrops()
      if (run === version.current && current()) { setDrops(records); setListState('ready'); setListError('') }
    } catch (cause) {
      if (run === version.current && current()) {
        setListState('error')
        if (requiresLogin(cause)) expire()
        else setListError('Could not load the server inbox.')
      }
    }
  }, [current, expire])
  useEffect(() => {
    void refresh()
    const resume = () => { if (!document.hidden) void refresh() }
    document.addEventListener('visibilitychange', resume)
    window.addEventListener('pageshow', resume)
    window.addEventListener('focus', resume)
    return () => {
      version.current++
      document.removeEventListener('visibilitychange', resume)
      window.removeEventListener('pageshow', resume)
      window.removeEventListener('focus', resume)
    }
  }, [refresh, online])
  // A reachable composer matters more than anything below it: offer a way back once it scrolls away.
  useEffect(() => {
    const target = stage.current
    if (!target || !('IntersectionObserver' in window)) return
    const watcher = new IntersectionObserver(([entry]) => setComposerAway(!entry.isIntersecting), { threshold: 0 })
    watcher.observe(target)
    return () => watcher.disconnect()
  }, [])
  const upsert = useCallback((item: RecordDrop) => {
    setDrops(current => [item, ...current.filter(other => other.id !== item.id)])
    setActionError('')
    void refresh()
  }, [refresh])
  const { pending, ready, syncing, retry, accept, discard } = useQueue(session, upsert, fail)
  const items = mergeInbox(drops, pending)
  // The row itself says Pending at once. The summary banner only joins in if delivery is not immediate, so a normal capture never shifts the page.
  const waiting = pending.length > 0
  useEffect(() => {
    if (!waiting) { setLingering(false); return }
    const timer = window.setTimeout(() => setLingering(true), 1600)
    return () => window.clearTimeout(timer)
  }, [waiting])
  const text = sessions(items).flat().map(item => item.text).join('\n\n')
  function retryAll() {
    setActionError('')
    void retry()
    void refresh()
  }
  function compose() {
    const field = document.getElementById('thought') as HTMLTextAreaElement | null
    field?.focus({ preventScroll: true })
    window.scrollTo({ top: 0, behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' })
  }
  const blocked = pending.some(row => row.blocked)
  const loading = online && listState === 'loading'
  return <>
    <div ref={stage}><Composer save={accept} scratch={scratch}/></div>
    {(!online || (waiting && (lingering || blocked)) || listError || actionError) && <div className={'notice' + (listError || actionError ? ' has-error' : !online || waiting ? ' attention' : '')}>
      <div>{!online && <p>Offline · You can still drop a thought. Server edits and deletes need a connection.</p>}
        {waiting && (lingering || blocked) && <p role="status">{pending.length} {pending.length === 1 ? 'drop' : 'drops'} saved on this device{blocked ? ' · Check your inbox for delivery issues.' : ' · Pending'}</p>}
        {(actionError || listError) && <p role="alert">{[actionError, listError].filter(Boolean).join(' ')}</p>}</div>
      {online && <button className="quiet" onClick={retryAll} disabled={syncing}><Icon name="retry" size={16}/>{syncing ? 'Syncing…' : 'Retry sync'}</button>}
    </div>}
    <section className="archive" aria-labelledby="archive-title">
      <ArchiveHead count={items.length} text={items.length > 0 ? text : undefined}/>
      <div className="timeline">
      <Pool/>
      {loading && !items.length && <div className="skeleton" role="status" aria-label="Loading your inbox"><i/><i/><i/><span className="sr-only">Loading your inbox…</span></div>}
      {online && listState === 'ready' && ready && !items.length && <div className="empty"><h3>Your inbox is empty</h3><p>Whatever you drop above lands here, newest first.</p></div>}
      {!online && ready && !items.length && <div className="empty"><h3>Nothing waiting on this device</h3><p>Reconnect to load your inbox. You can still drop a thought.</p></div>}
      {items.length > 0 && <Inbox drops={items} edits={scratch.edits} connected={online && listState !== 'error'} discard={discard} onError={fail} edit={async (item, value) => {
        upsert(await editDrop(session.csrf, item, value))
      }} remove={async item => {
        await deleteDrop(session.csrf, item.id)
        setDrops(current => current.filter(other => other.id !== item.id))
        void refresh()
      }}/>}
      </div>
    </section>
    {composerAway && <button className="compose-fab" onClick={compose}><span className="drip" aria-hidden="true"/>Drop a thought</button>}
  </>
}

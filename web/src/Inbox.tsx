import { useEffect, useRef, useState, type KeyboardEvent } from 'react'
import { flushSync } from 'react-dom'
import { clockTime, dayHeading, fullTime, sessionSpan, sessions, sources, validText, type Capture, type RecordDrop } from './captures'
import { Icon } from './Icon'
import { landingAge } from './motion'
import type { Queued } from './queue'

type InboxItem = RecordDrop | (Capture & { local: Queued })
export function mergeInbox(records: RecordDrop[], pending: Queued[]): InboxItem[] {
  const ids = new Set(pending.map(row => row.drop.id))
  return [...records.filter(record => !ids.has(record.id)), ...pending.map(local => ({ ...local.drop, local }))]
}

type Actions = {
  connected: boolean
  edits: Map<string, string>
  discard: (row: Queued) => Promise<void>
  edit: (item: RecordDrop, text: string) => Promise<void>
  remove: (item: RecordDrop) => Promise<void>
  onError: (cause: unknown) => void
}

export function CopyText({ text, inbox = false }: { text: string, inbox?: boolean }) {
  const [feedback, setFeedback] = useState('')
  const timer = useRef<number | undefined>(undefined)
  useEffect(() => () => window.clearTimeout(timer.current), [])
  async function copy() {
    try { await navigator.clipboard.writeText(text); setFeedback('Copied.') }
    catch { setFeedback('Select the text to copy it manually.') }
    window.clearTimeout(timer.current)
    timer.current = window.setTimeout(() => setFeedback(''), 2600)
  }
  return <span className={'copy-action' + (feedback ? ' has-feedback' : '')}>
    <button className="quiet" onClick={copy}><Icon name="copy" size={16}/>{inbox ? 'Copy inbox' : 'Copy'}</button>
    <span className="copy-feedback" role="status">{feedback}</span>
  </span>
}

function State({ kind }: { kind: 'synced' | 'pending' | 'attention' }) {
  const label = kind === 'synced' ? 'Synced' : kind === 'pending' ? 'Pending' : 'Needs attention'
  return <span className={'state ' + kind}><Icon name={kind === 'synced' ? 'check' : kind === 'pending' ? 'clock' : 'alert'} size={14}/>{label}</span>
}

/** Long thoughts stay complete in the DOM and in Copy; only their resting height is limited. */
function Body({ text }: { text: string }) {
  const long = text.length > 640 || text.split('\n').length > 9
  const [open, setOpen] = useState(false)
  const id = useRef('t' + Math.random().toString(36).slice(2, 8))
  return <>
    <p id={id.current} className={'drop-text' + (long && !open ? ' clamped' : '')}>{text}</p>
    {long && <button className="quiet more-text" aria-expanded={open} aria-controls={id.current} onClick={() => setOpen(!open)}>{open ? 'Show less' : 'Show full text'}</button>}
  </>
}

function Menu({ label, children }: { label: string, children: (close: () => void) => React.ReactNode }) {
  const [open, setOpen] = useState(false)
  const root = useRef<HTMLSpanElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  useEffect(() => {
    if (!open) return
    const outside = (event: PointerEvent) => { if (!root.current?.contains(event.target as Node)) setOpen(false) }
    document.addEventListener('pointerdown', outside)
    root.current?.querySelector<HTMLElement>('[role="menuitem"]:not(:disabled)')?.focus()
    return () => document.removeEventListener('pointerdown', outside)
  }, [open])
  function keys(event: KeyboardEvent) {
    if (event.key === 'Escape') { setOpen(false); trigger.current?.focus(); return }
    if (event.key === 'Tab') { setOpen(false); return }
    if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return
    event.preventDefault()
    const items = Array.from(root.current?.querySelectorAll<HTMLElement>('[role="menuitem"]:not(:disabled)') ?? [])
    const at = items.indexOf(document.activeElement as HTMLElement)
    items[(at + (event.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length]?.focus()
  }
  return <span className="menu" ref={root} onKeyDown={keys}>
    <button ref={trigger} className="quiet icon-only" aria-label={label} aria-haspopup="menu" aria-expanded={open} onClick={() => setOpen(!open)}><Icon name="more"/></button>
    {open && <div className="menu-list" role="menu" aria-label={label}>{children(() => { setOpen(false); trigger.current?.focus() })}</div>}
  </span>
}

function Entry({ item, edit, remove, onError, connected, edits }: Actions & { item: RecordDrop }) {
  const [mode, setMode] = useState<'read' | 'edit' | 'delete'>(edits.has(item.id) ? 'edit' : 'read')
  const [text, setText] = useState(edits.get(item.id) ?? item.text)
  const [busy, setBusy] = useState(false)
  const editor = useRef<HTMLTextAreaElement>(null)
  const [age] = useState(() => landingAge(item.id))
  const edited = item.text !== item.raw_text
  const voice = item.input_type === 'voice'
  function startEdit() {
    edits.set(item.id, item.text)
    // Mount and focus during the tap so iOS Safari can open the software keyboard.
    flushSync(() => {
      setText(item.text)
      setMode('edit')
    })
    editor.current?.focus()
  }
  async function apply() {
    if (busy || !connected) return
    setBusy(true)
    try {
      if (mode === 'edit') await edit(item, text)
      else await remove(item)
      edits.delete(item.id)
      setMode('read')
    } catch (cause) { onError(cause) }
    finally { setBusy(false) }
  }
  return <article className={'entry' + (age !== undefined ? ' fresh' : '')} style={age !== undefined ? { '--t': -age + 'ms' } as React.CSSProperties : undefined}><div className="entry-inner">
    <div className="meta"><time dateTime={item.captured_at} title={fullTime(item.captured_at)}>{clockTime(item.captured_at)}</time>
      <span className="source">{sources[item.source]} · {voice ? 'Voice' : 'Text'}</span>
      <State kind="synced"/></div>
    {mode === 'edit'
      ? <label className="edit-field"><span>Edit text</span><textarea ref={editor} value={text} onChange={e => { setText(e.target.value); edits.set(item.id, e.target.value) }} readOnly={!connected || busy}/></label>
      : <Body text={item.text}/>}
    {edited && <details className="original-box"><summary>Original {voice ? 'transcript' : 'text'}</summary><p className="original">{item.raw_text}</p></details>}
    {mode === 'read' ? <div className="entry-actions">
      <CopyText text={item.text}/>
      <button className="quiet" disabled={!connected} onClick={startEdit}><Icon name="edit" size={16}/>Edit</button>
      <Menu label="More actions">{close => <button role="menuitem" className="danger-item" disabled={!connected} onClick={() => { setMode('delete'); close() }}><Icon name="trash" size={16}/>Delete</button>}</Menu>
    </div> : <div className="entry-actions confirm-row">
      {mode === 'delete' && <strong>Delete this drop and its original?</strong>}
      <button className={mode === 'delete' ? 'danger' : 'solid'} disabled={!connected || busy || (mode === 'edit' && !validText(text))} onClick={apply}>{mode === 'edit' ? 'Save changes' : 'Delete permanently'}</button>
      <button className="quiet" disabled={busy} onClick={() => { edits.delete(item.id); setMode('read') }}>Cancel</button>
    </div>}
  </div></article>
}

function LocalEntry({ row, discard, onError }: Pick<Actions, 'discard' | 'onError'> & { row: Queued }) {
  const [confirm, setConfirm] = useState(false)
  // Only the capture that has just landed settles into place; remounting on sync never replays it.
  const [age] = useState(() => landingAge(row.drop.id))
  return <article className={'entry local' + (age !== undefined ? ' fresh' : '')} style={age !== undefined ? { '--t': -age + 'ms' } as React.CSSProperties : undefined}><div className="entry-inner">
    <div className="meta"><time dateTime={row.drop.captured_at} title={fullTime(row.drop.captured_at)}>{clockTime(row.drop.captured_at)}</time>
      <span className="source">Web · Text</span>
      <State kind={row.blocked ? 'attention' : 'pending'}/></div>
    <Body text={row.drop.text}/>
    <div className="entry-actions"><CopyText text={row.drop.text}/></div>
    {row.blocked && <div className="blocked"><p role="alert">{row.blocked} Automatic retry stopped. Copy the text before discarding this local copy.</p>
      <div className="entry-actions confirm-row">{confirm ? <><button className="danger" onClick={() => discard(row).catch(onError)}>Confirm discard</button><button className="quiet" onClick={() => setConfirm(false)}>Cancel</button></> :
        <button className="quiet" onClick={() => setConfirm(true)}>Discard local copy</button>}</div></div>}
  </div></article>
}

/** The origin node of the timeline. It answers when a drop lands on the surface above it. */
export function Pool() {
  return <div className="pool"><i data-pool aria-hidden="true"/></div>
}

export function ArchiveHead({ count, text }: { count: number, text?: string }) {
  return <>
    <div className="archive-head">
      <h2 id="archive-title">Your drops</h2>
      <div className="archive-meta"><span className="count">{count} {count === 1 ? 'drop' : 'drops'} · Istanbul time</span>
        {text !== undefined && <CopyText text={text} inbox/>}</div>
    </div>
    {/* The water line: dropped thoughts land here. */}
    <div className="surface" data-landing aria-hidden="true"/>
  </>
}

export function Inbox({ drops, ...actions }: Actions & { drops: InboxItem[] }) {
  const groups = sessions(drops)
  const days: { key: string, heading: ReturnType<typeof dayHeading>, groups: InboxItem[][] }[] = []
  for (const group of groups) {
    const heading = dayHeading(group[0].captured_at)
    const last = days[days.length - 1]
    if (last?.key === heading.key) last.groups.push(group)
    else days.push({ key: heading.key, heading, groups: [group] })
  }
  return <>{days.map(day => <div className="day" key={day.key}>
    <div className="day-head"><h3>{day.heading.title}</h3><span>{day.heading.detail}</span></div>
    {day.groups.map(group => <section className={'cluster' + (group.some(item => 'local' in item) ? ' has-pending' : '')} key={group[group.length - 1].id} aria-label={'Captures around ' + clockTime(group[0].captured_at)}>
      {group.length > 1 && <div className="cluster-head"><span>{sessionSpan(group)}</span><span>{group.length} drops</span></div>}
      {group.map(item => 'local' in item ? <LocalEntry key={item.id} row={item.local} discard={actions.discard} onError={actions.onError}/> : <Entry key={item.id} item={item} {...actions}/>)}
    </section>)}
  </div>)}</>
}

import { useEffect, useLayoutEffect, useRef, useState, type FormEvent } from 'react'
import { flushSync } from 'react-dom'
import { beginDraft, payload, validText, type Capture } from './captures'
import type { Scratch } from './App'
import { Drip } from './Icon'
import { cancelLanding, expectLanding, releaseDrop } from './motion'

export function Composer({ save, scratch }: { save: (drop: Capture) => Promise<void>, scratch: Scratch }) {
  const [text, setText] = useState(scratch.text)
  const [busy, setBusy] = useState(false)
  const [feedback, setFeedback] = useState('')
  const [error, setError] = useState('')
  const editor = useRef<HTMLTextAreaElement>(null)
  const button = useRef<HTMLButtonElement>(null)
  const submitting = useRef(false)
  const size = Array.from(text).length

  // Grow with the thought so nothing is hidden behind an inner scrollbar.
  useLayoutEffect(() => {
    const field = editor.current
    if (!field) return
    field.style.height = 'auto'
    field.style.height = Math.min(field.scrollHeight + 2, Math.max(window.innerHeight * 0.5, 220)) + 'px'
  }, [text])
  // Ready to type on devices with a physical keyboard. Touch devices wait for a tap so the software keyboard stays intentional.
  useEffect(() => {
    if (window.matchMedia?.('(pointer: fine)').matches) editor.current?.focus({ preventScroll: true })
  }, [])

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!validText(text) || submitting.current) return
    submitting.current = true
    setBusy(true)
    setError('')
    setFeedback('')
    const drop = payload(scratch.draft ?? beginDraft(), text)
    expectLanding(drop.id)
    try {
      await save(drop)
      // The motion follows the committed local write; it never gates it and never reports a server result.
      const origin = button.current?.getBoundingClientRect()
      scratch.draft = undefined
      scratch.text = ''
      flushSync(() => { setText(''); setFeedback('Dropped. Saved on this device.') })
      releaseDrop(button.current, origin)
    } catch (cause) {
      cancelLanding(drop.id)
      setError(cause instanceof Error ? cause.message : 'Could not save on this device. Your draft is still here.')
    } finally {
      submitting.current = false
      setBusy(false)
      editor.current?.focus()
    }
  }
  const mod = /Mac|iPhone|iPad/.test(navigator.platform) ? '⌘' : 'Ctrl'
  return <form className="sheet" onSubmit={submit} data-composer>
    <label htmlFor="thought" className="sr-only">Your thought</label>
    <textarea id="thought" ref={editor} value={text} readOnly={busy} rows={4} placeholder="What’s on your mind?" enterKeyHint="enter" onChange={e => {
      if (!scratch.draft && e.target.value) scratch.draft = beginDraft()
      if (!e.target.value) scratch.draft = undefined
      scratch.text = e.target.value
      setText(e.target.value)
      setFeedback('')
    }} onKeyDown={e => {
      if ((e.ctrlKey || e.metaKey) && e.key === 'Enter' && !e.nativeEvent.isComposing) {
        e.preventDefault()
        e.currentTarget.form?.requestSubmit()
      }
    }}/>
    {error && <p className="field-error" role="alert">{error}</p>}
    <div className="sheet-foot">
      <span className="hint" role="status">{size > 10000
        ? 'Use up to 10,000 characters.'
        : feedback || <><span className="kbd-hint"><kbd>{mod}</kbd><kbd>Enter</kbd> to drop it</span><span className="ready-hint">Ready to drop</span></>}</span>
      <button ref={button} className="drop-button" disabled={busy || !validText(text)}>{busy ? 'Dropping…' : 'Drop it'}<Drip/></button>
    </div>
  </form>
}

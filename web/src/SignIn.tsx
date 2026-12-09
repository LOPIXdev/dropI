import { useState, type FormEvent } from 'react'
import { ApiError, errorMessage, login } from './api'
import { Drip, Lockup } from './Icon'

export function SignIn({ onLogin, notice }: { onLogin: (csrf: string, credential: string) => void | Promise<void>, notice?: string }) {
  const [secret, setSecret] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (busy || !secret) return
    setBusy(true)
    setError('')
    try {
      await onLogin(await login(secret), secret)
    } catch (cause) {
      setError(cause instanceof ApiError && cause.status === 401 ? 'The owner credential was not accepted.' : errorMessage(cause))
    } finally {
      setBusy(false)
    }
  }
  return <div className="gate">
    <aside className="gate-brand">
      <Lockup height={60} tone="ivory"/>
      <p className="gate-line">Before it <em>slips</em> away.</p>
      <p className="gate-sub">Drop Idea · A LOPIX sub-product</p>
    </aside>
    <main className="gate-form">
      <form onSubmit={submit}>
        <h1>Sign in</h1>
        <p className="lede">Use your owner credential to drop thoughts and open your private inbox.</p>
        {notice && <p className="banner" role="alert">{notice}</p>}
        <label htmlFor="credential">Owner credential</label>
        <input id="credential" type="password" autoComplete="current-password" value={secret} required autoFocus onChange={e => setSecret(e.target.value)} />
        {error && <p className="field-error" role="alert">{error}</p>}
        <button className="drop-button wide" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}<Drip/></button>
      </form>
    </main>
  </div>
}

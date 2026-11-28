import { StrictMode, useEffect, useMemo, useState } from 'react'
import type { FormEvent } from 'react'
import { createRoot } from 'react-dom/client'
import { createApi, errorText } from './api'
import type { Schema } from './api'
import { AnalystConsole } from './AnalystConsole'
import { Dashboard } from './Dashboard'
import { Playground } from './Playground'
import './styles.css'

const routes = [
  ['playground', 'Playground'], ['analyst', 'Analyst Console'], ['dashboard', 'Dashboard'],
] as const

function currentPage() {
  return routes.find(([route]) => '#' + route === window.location.hash.slice(0))?.[0] ?? 'playground'
}

function Login({ onSession }: { onSession: (session: Schema['Session']) => void }) {
  const [error, setError] = useState('')
  const [pending, setPending] = useState(false)

  async function signIn(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending) return
    const fields = new FormData(event.currentTarget)
    setPending(true)
    setError('')
    try {
      onSession(await createApi().login({
        username: String(fields.get('username') ?? ''), password: String(fields.get('password') ?? ''),
      }))
    } catch (failure) {
      setError(errorText(failure))
    } finally {
      setPending(false)
    }
  }

  return <section className="card login">
    <h1>Sign in to BankGuard</h1>
    <p className="lede">Use your Example Bank demo account.</p>
    <form onSubmit={signIn}>
      <label>Username<input name="username" autoComplete="username" required maxLength={64} /></label>
      <label>Password<input name="password" type="password" autoComplete="current-password" required maxLength={256} /></label>
      {error && <p role="alert" className="notice">{error}</p>}
      <button className="primary" disabled={pending}>{pending ? 'Signing in…' : 'Sign in'}</button>
    </form>
  </section>
}

function App() {
  const [page, setPage] = useState(currentPage)
  const [session, setSession] = useState<Schema['Session']>()
  const [expired, setExpired] = useState(false)
  const api = useMemo(() => createApi(session?.accessToken), [session?.accessToken])

  useEffect(() => {
    const changePage = () => setPage(currentPage())
    window.addEventListener('hashchange', changePage)
    return () => window.removeEventListener('hashchange', changePage)
  }, [])
  useEffect(() => {
    if (!session) return
    const timer = window.setTimeout(() => { setSession(undefined); setExpired(true) }, session.expiresIn * 1000)
    return () => window.clearTimeout(timer)
  }, [session])

  return <>
    <a className="skip" href="#main" onClick={(event) => {
      event.preventDefault()
      document.getElementById('main')?.focus()
    }}>Skip to content</a>
    <header className="header">
      <div className="shell header-inner">
        <div className="brand"><span aria-hidden="true" className="brand-mark">B</span>
          <div>BankGuard<small>Example Bank demo</small></div></div>
        {session && <>
          <nav aria-label="Primary">{routes.map(([route, label]) =>
            <a key={route} href={'#' + route} aria-current={route === page ? 'page' : undefined}>{label}</a>)}</nav>
          <button className="signout" onClick={() => setSession(undefined)}>Sign out</button>
        </>}
      </div>
    </header>
    <main className="shell main" id="main" tabIndex={-1}>
      {!session && <>
        {expired && <p role="status" className="notice">Your session expired. Sign in to continue.</p>}
        <Login onSession={(next) => { setExpired(false); setSession(next) }} />
      </>}
      {session && page === 'playground' && <Playground api={api} />}
      {session && page === 'analyst' && <AnalystConsole api={api} role={session.role} />}
      {session && page === 'dashboard' && <Dashboard api={api} />}
    </main>
  </>
}

createRoot(document.getElementById('root')!).render(<StrictMode><App /></StrictMode>)

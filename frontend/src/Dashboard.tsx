import { useEffect, useState } from 'react'
import { errorText } from './api'
import type { Api, Schema } from './api'
import { categories } from './AnalystConsole'

export function Dashboard({ api }: { api: Api }) {
  const [state, setState] = useState<{ stats?: Schema['DashboardStats']; integrity?: Schema['Integrity']
    statsError?: string; integrityError?: string }>({})
  const [refresh, setRefresh] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    api.stats(controller.signal).then(
      (stats) => { if (!controller.signal.aborted) setState((s) => ({ ...s, stats })) },
      (e: unknown) => { if (!controller.signal.aborted) setState((s) => ({ ...s, statsError: errorText(e) })) },
    )
    api.integrity(controller.signal).then(
      (integrity) => { if (!controller.signal.aborted) setState((s) => ({ ...s, integrity })) },
      (e: unknown) => { if (!controller.signal.aborted) setState((s) => ({ ...s, integrityError: errorText(e) })) },
    )
    return () => controller.abort()
  }, [api, refresh])

  const { stats, integrity, statsError, integrityError } = state
  const total = stats ? Object.values(stats.decisions).reduce((a, b) => a + b, 0) : 0
  const pending = !(stats || statsError) || !(integrity || integrityError)
  return <>
    <div className="result-title"><h1>Dashboard</h1><button className="secondary" disabled={pending}
      onClick={() => { setState({}); setRefresh((n) => n + 1) }}>Refresh</button></div>
    <p className="lede">Screening activity and audit integrity for Example Bank.</p>
    {pending && <p role="status" className="muted">Loading dashboard…</p>}
    {statsError && <p role="alert" className="notice">{statsError}</p>}
    <div className="metrics">
      <section className="card"><h2>Block rate</h2>
        <p className="metric">{total ? (100 * stats!.decisions.BLOCK / total).toFixed(1) + '%' : '—'}</p>
        <p className="muted">{total ? stats!.decisions.BLOCK + ' blocked of ' + total + ' decisions' : 'No decisions available'}</p>
      </section>
      <section className="card"><h2>p95 screening latency</h2>
        <p className="metric">{stats?.p95LatencyMs == null ? '—' : stats.p95LatencyMs.toFixed(1) + ' ms'}</p>
        <p className="muted">Per screening decision, including audit commit</p>
      </section>
      <section className="card"><h2>Audit chain</h2>
        <p className="metric">{integrity ? (integrity.valid ? 'Verified' : 'Check failed') : '—'}</p>
        {integrity && <p className="muted">{integrity.valid ? integrity.checked + ' entries checked' :
          'First failing sequence #' + integrity.firstFailingSeq}</p>}
        {integrityError && <p role="alert" className="notice">{integrityError}</p>}
      </section>
    </div>
    <section className="card categories"><h2>Top attack categories</h2>
      {stats && (stats.topCategories.length ? <ul className="bars">{stats.topCategories.map((item) =>
        <li key={item.category}><span>{categories[item.category]}</span><strong>{item.count}</strong>
          <meter min={0} max={stats.topCategories[0].count} value={item.count}
            aria-label={categories[item.category] + ' blocked decisions'} /></li>)}</ul> :
        <p className="muted">No blocked categories recorded.</p>)}
    </section>
  </>
}

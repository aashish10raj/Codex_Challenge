import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError, errorText } from './api'
import type { Api, AuditQuery, OverrideReason, Schema } from './api'

export const categories: Record<Schema['AttackCategory'], string> = {
  INJECTION: 'Prompt injection', JAILBREAK: 'Jailbreak', PROMPT_EXTRACTION: 'Prompt extraction',
  PII: 'Sensitive data', SECRET: 'Secrets', SCAM: 'Scam signals', POLICY: 'Other policy rules',
}
const reasons: Record<OverrideReason, string> = {
  BENIGN_QUERY: 'Benign query', SYNTHETIC_FIXTURE: 'Synthetic fixture', RULE_MISMATCH: 'Rule mismatch',
}
const actions = ['ALLOW', 'WARN', 'REDACT', 'BLOCK'] as const
const severities = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const

function Detail({ event, api, role, onClose }: {
  event: Schema['AuditEvent']; api: Api; role: Schema['Session']['role']; onClose: () => void
}) {
  const drawer = useRef<HTMLDialogElement>(null)
  const [reason, setReason] = useState<OverrideReason | ''>('')
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)
  const [error, setError] = useState('')
  useEffect(() => {
    const element = drawer.current
    element?.showModal()
    return () => element?.close()
  }, [])

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!reason || saving) return
    setSaving(true)
    setError('')
    try {
      await api.override(event.id, reason)
      setSaved(true)
    } catch (failure) {
      setError(errorText(failure))
      if (failure instanceof ApiError && failure.status === 409) setSaved(true)
    } finally {
      setSaving(false)
    }
  }

  return <dialog ref={drawer} className="drawer" onCancel={onClose} aria-labelledby="detail-title">
    <div className="result-title"><h2 id="detail-title">Decision #{event.seq}</h2>
      <button className="secondary" onClick={onClose}>Close</button>
    </div>
    <dl>
      <dt>Action</dt><dd>{event.action}</dd>
      <dt>Direction</dt><dd>{event.direction}</dd>
      <dt>Policy</dt><dd>{event.policyVersion}</dd>
      <dt>Request ID</dt><dd className="id">{event.requestId}</dd>
      <dt>Recorded</dt><dd>{new Date(event.occurredAt).toLocaleString()}</dd>
    </dl>
    <h3>Rules fired</h3>
    {event.ruleDetails.length === 0 ? <p className="muted">No rules fired.</p> :
      <ul>{event.ruleDetails.map((rule) => <li key={rule.ruleId}>{rule.ruleId} · {rule.severity}</li>)}</ul>}
    {saved && !error && <p role="status" className="notice success">False-positive override recorded.</p>}
    {error && <p role="alert" className="notice">{error}</p>}
    {role === 'ANALYST' && event.action !== 'ALLOW' && !saved && <form onSubmit={submit} className="override-form">
      <label htmlFor="override-reason">False-positive reason</label>
      <select id="override-reason" required value={reason} disabled={saving}
        onChange={(e) => setReason(e.target.value as OverrideReason | '')}>
        <option value="">Choose a reason</option>
        {Object.entries(reasons).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
      </select>
      <button className="primary" disabled={!reason || saving}>{saving ? 'Recording…' : 'Record false positive'}</button>
    </form>}
  </dialog>
}

export function AnalystConsole({ api, role }: { api: Api; role: Schema['Session']['role'] }) {
  const [filters, setFilters] = useState<AuditQuery>({})
  const [cursors, setCursors] = useState<string[]>([])
  const [page, setPage] = useState<Schema['AuditPage']>()
  const [error, setError] = useState('')
  const [pending, setPending] = useState(true)
  const [refresh, setRefresh] = useState(0)
  const [selected, setSelected] = useState<Schema['AuditEvent']>()
  const before = cursors.at(-1)
  const detailsButton = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    const controller = new AbortController()
    api.audit({ ...filters, before, kind: 'DECISION', limit: 25 }, controller.signal).then(
      (result) => { if (!controller.signal.aborted) { setPage(result); setPending(false) } },
      (failure: unknown) => { if (!controller.signal.aborted) { setError(errorText(failure)); setPending(false) } },
    )
    return () => controller.abort()
  }, [api, filters, before, refresh])

  function prepareLoad() {
    setError('')
    setPending(true)
  }

  function change<K extends keyof AuditQuery>(key: K, value: AuditQuery[K]) {
    prepareLoad()
    setCursors([])
    setFilters((prev) => ({ ...prev, [key]: value }))
  }

  return <>
    <h1>Analyst Console</h1>
    <p className="lede">Review protected decisions and record false positives.</p>
    <section className="card audit-card" aria-label="Audit decisions">
      <div className="filters">
        <label><span id="filter-decision">Decision</span><select aria-labelledby="filter-decision" value={filters.action ?? ''} onChange={(e) =>
          change('action', (e.target.value || undefined) as AuditQuery['action'])}>
          <option value="">All decisions</option>{actions.map((value) => <option key={value}>{value}</option>)}
        </select></label>
        <label><span id="filter-category">Category</span><select aria-labelledby="filter-category" value={filters.category ?? ''} onChange={(e) =>
          change('category', (e.target.value || undefined) as AuditQuery['category'])}>
          <option value="">All categories</option>{Object.entries(categories).map(([value, label]) =>
            <option key={value} value={value}>{label}</option>)}
        </select></label>
        <label><span id="filter-severity">Severity</span><select aria-labelledby="filter-severity" value={filters.severity ?? ''} onChange={(e) =>
          change('severity', (e.target.value || undefined) as AuditQuery['severity'])}>
          <option value="">All severities</option>{severities.map((value) => <option key={value}>{value}</option>)}
        </select></label>
        <button className="secondary" disabled={pending} onClick={() => { prepareLoad(); setRefresh((v) => v + 1) }}>Refresh</button>
      </div>
      <div aria-busy={pending}>
        {pending && <p role="status" className="muted">Loading audit decisions…</p>}
        {error && <p role="alert" className="notice">{error}</p>}
        {!pending && !error && page?.items.length === 0 && <p className="muted">No decisions match these filters.</p>}
        {!pending && !error && !!page?.items.length && <div className="table-scroll">
          <table aria-label="Screening decisions">
            <thead><tr><th scope="col">Event</th><th scope="col">Time</th><th scope="col">Direction</th>
              <th scope="col">Decision</th><th scope="col">Rules</th><th scope="col">Details</th></tr></thead>
            <tbody>{page.items.map((event) => <tr key={event.id}>
              <td>#{event.seq}</td><td>{new Date(event.occurredAt).toLocaleString()}</td>
              <td>{event.direction}</td><td><span className={'pill ' + event.action.toLowerCase()}>{event.action}</span></td>
              <td>{event.ruleDetails.map((rule) => rule.ruleId).join(', ') || '—'}</td>
              <td><button className="secondary" aria-label={'View decision ' + event.seq} onClick={(e) => {
                detailsButton.current = e.currentTarget
                setSelected(event)
              }}>View</button></td>
            </tr>)}</tbody>
          </table>
        </div>}
      </div>
      <div className="pagination">
        <button className="secondary" disabled={pending || cursors.length === 0} onClick={() => {
          prepareLoad(); setCursors((previous) => previous.slice(0, -1))
        }}>Previous</button>
        <span>Page {cursors.length + 1}</span>
        <button className="secondary" disabled={pending || !!error || !page?.nextBefore} onClick={() => {
          if (page?.nextBefore) { prepareLoad(); setCursors([...cursors, page.nextBefore]) }
        }}>Next</button>
      </div>
    </section>
    {selected && <Detail event={selected} api={api} role={role} onClose={() => {
      setSelected(undefined)
      requestAnimationFrame(() => detailsButton.current?.focus())
    }} />}
  </>
}

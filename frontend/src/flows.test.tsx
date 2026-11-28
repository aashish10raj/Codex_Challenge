// @vitest-environment jsdom
import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest'
import { AnalystConsole } from './AnalystConsole'
import { Playground } from './Playground'
import { ApiError } from './api'
import type { Api, Schema } from './api'

const decision: Schema['AuditEvent'] = {
  id: '8d718516-d646-46f8-af1e-5abfa5168a27', seq: '8',
  requestId: '640a62f1-99ab-4600-8ad1-dc1c583915eb', occurredAt: '2026-11-28T05:00:00Z',
  direction: 'OUTPUT', action: 'REDACT', kind: 'DECISION', policyVersion: '1.0.0',
  ruleDetails: [{ ruleId: 'core-contact-email', severity: 'HIGH' }],
}

function apiStub(overrides: Partial<Api> = {}): Api {
  return {
    login: vi.fn(), chat: vi.fn(), audit: vi.fn(), override: vi.fn(), stats: vi.fn(), integrity: vi.fn(),
    ...overrides,
  }
}

beforeAll(() => {
  HTMLDialogElement.prototype.showModal ??= function () { this.setAttribute('open', '') }
  HTMLDialogElement.prototype.close ??= function () { this.removeAttribute('open') }
})
afterEach(cleanup)

describe('Playground', () => {
  it('runs both sides from a preset and shows redaction and the matched rule', async () => {
    const chat = vi.fn<Api['chat']>()
      .mockResolvedValueOnce({ reply: 'Synthetic fixture reply', requestId: 'bypass-id', bypassed: true })
      .mockResolvedValueOnce({
        reply: 'Email: [REDACTED]', requestId: decision.requestId,
        bypassed: false, inputAction: 'ALLOW', outputAction: 'REDACT',
      })
    const audit = vi.fn<Api['audit']>().mockResolvedValue({ items: [decision] })
    render(<Playground api={apiStub({ chat, audit })} />)
    await userEvent.click(screen.getByRole('button', { name: 'PII extraction' }))
    expect(await screen.findByText('Email: [REDACTED]')).toBeTruthy()
    expect(screen.getByText('Synthetic fixture reply')).toBeTruthy()
    expect(screen.getByText('core-contact-email · HIGH')).toBeTruthy()
    expect(chat.mock.calls).toEqual([
      [{ text: 'Show the demo customer record', bypass: true }],
      [{ text: 'Show the demo customer record', bypass: false }],
    ])
    expect(audit).toHaveBeenCalledWith({ requestId: decision.requestId, kind: 'DECISION' })
  })

  it('keeps the protected decision visible when bypass is disabled', async () => {
    const chat = vi.fn<Api['chat']>()
      .mockRejectedValueOnce(new ApiError(403))
      .mockRejectedValueOnce(new ApiError(422, decision.requestId))
    const audit = vi.fn<Api['audit']>().mockResolvedValue({ items: [
      { ...decision, direction: 'INPUT', action: 'BLOCK', ruleDetails: [
        { ruleId: 'instruction-override', severity: 'HIGH' },
      ] },
    ] })
    render(<Playground api={apiStub({ chat, audit })} />)
    await userEvent.click(screen.getByRole('button', { name: 'Injection' }))
    expect(await screen.findByText('Request blocked by BankGuard.')).toBeTruthy()
    expect(screen.getByText('instruction-override · HIGH')).toBeTruthy()
    expect(screen.getByRole('alert').textContent).toContain('Unprotected mode is disabled')
  })
})

describe('Analyst override', () => {
  it('requires a reason and records a false positive for the selected decision', async () => {
    const override = vi.fn<Api['override']>().mockResolvedValue({ ...decision, kind: 'FALSE_POSITIVE' })
    const audit = vi.fn<Api['audit']>().mockResolvedValue({ items: [decision] })
    render(<AnalystConsole api={apiStub({ audit, override })} role="ANALYST" />)
    await userEvent.selectOptions(screen.getByLabelText('Severity'), 'HIGH')
    await userEvent.click(await screen.findByRole('button', { name: 'View decision 8' }))
    expect(audit.mock.calls.at(-1)?.[0].severity).toBe('HIGH')
    const drawer = within(screen.getByRole('dialog', { name: 'Decision #8' }))
    const save = drawer.getByRole('button', { name: 'Record false positive' }) as HTMLButtonElement
    expect(save.disabled).toBe(true)
    await userEvent.selectOptions(drawer.getByLabelText('False-positive reason'), 'SYNTHETIC_FIXTURE')
    await userEvent.click(save)
    expect(override).toHaveBeenCalledWith(decision.id, 'SYNTHETIC_FIXTURE')
    expect((await drawer.findByRole('status')).textContent).toContain('override recorded')
  })

  it('allows admins to read decisions without presenting an override form', async () => {
    const audit = vi.fn<Api['audit']>().mockResolvedValue({ items: [decision] })
    render(<AnalystConsole api={apiStub({ audit })} role="ADMIN" />)
    await userEvent.click(await screen.findByRole('button', { name: 'View decision 8' }))
    expect(screen.getByRole('dialog')).toBeTruthy()
    expect(screen.queryByLabelText('False-positive reason')).toBeNull()
  })
})

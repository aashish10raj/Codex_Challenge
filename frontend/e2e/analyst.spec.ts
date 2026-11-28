import { expect, test } from '@playwright/test'

test('blocked synthetic prompt is audited and can be annotated by an analyst', async ({ page }) => {
  const username = process.env.BANKGUARD_ANALYST_USERNAME
  const password = process.env.BANKGUARD_ANALYST_PASSWORD
  if (!username || !password) throw new Error('Set the Example Bank analyst credentials.')

  await page.goto('/')
  // SEC-03. The same-origin client remains usable under the document CSP.
  await expect(page.locator('meta[http-equiv="Content-Security-Policy"]'))
    .toHaveAttribute('content', /object-src 'none'; base-uri 'none'/)
  await page.getByLabel('Username').fill(username)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('heading', { name: 'Playground' })).toBeVisible()
  const denied = page.waitForResponse((response) =>
    response.url().endsWith('/v1/chat/proxy') && response.status() === 422)
  await page.getByRole('button', { name: 'Injection', exact: true }).click()
  const requestId = (await (await denied).json()) as { requestId: string }
  await expect(page.getByText('Request blocked by BankGuard.')).toBeVisible()
  await expect(page.getByText('instruction-override · HIGH')).toBeVisible()

  await page.getByRole('link', { name: 'Analyst Console' }).click()
  await page.getByLabel('Decision', { exact: true }).selectOption('BLOCK')
  await page.getByLabel('Category', { exact: true }).selectOption('INJECTION')
  await page.getByLabel('Severity', { exact: true }).selectOption('HIGH')
  await page.getByRole('row').filter({ hasText: 'instruction-override' }).first()
    .getByRole('button', { name: /View decision/ }).click()
  const drawer = page.getByRole('dialog')
  await expect(drawer.getByText(requestId.requestId)).toBeVisible()
  await drawer.getByLabel('False-positive reason').selectOption('SYNTHETIC_FIXTURE')
  await drawer.getByRole('button', { name: 'Record false positive' }).click()
  await expect(drawer.getByRole('status')).toHaveText('False-positive override recorded.')
})

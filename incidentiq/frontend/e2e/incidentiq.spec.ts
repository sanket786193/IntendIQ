import { test, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';
test('connect, detect, read notification, resolve and verify dashboard', async ({ page }) => {
  const email = 'ui-' + Date.now() + '@example.com',
    password = randomUUID() + 'Az1!';
  page.on('response', (r) => {
    if (r.status() >= 400) console.log(r.status(), new URL(r.url()).pathname);
  });
  page.on('pageerror', (e) => console.log(e.message));
  await page.goto('/register');
  for (const [key, value] of Object.entries({ first: 'Test', last: 'Engineer', email, password }))
    await page.locator('#reg-' + key).fill(value);
  await page.getByRole('button', { name: 'Create Account' }).click();
  await page.locator('#ob-proj-name').fill('Checkout ' + Date.now());
  await page.locator('#ob-svc-name').fill('payment-api');
  await page.getByRole('button', { name: /create project, service/i }).click();
  await page.getByText('Workspace Provisioned').waitFor();
  await page.getByText('Send test log').click();
  await expect(page.getByText('Log verified in Log Explorer')).toBeVisible();
  await page.getByText('Configure default rules').click();
  await expect(page.getByText('Default rules configured')).toBeVisible();
  const key = await page.locator('code').innerText();
  await page.getByText('Enter Command Center').click();
  await expect(page.getByRole('heading', { name: 'Operational Command Overview' })).toBeVisible();
  await page.getByLabel('Sign out').click();
  await page.locator('#login-email').fill(email);
  await page.locator('#login-password').fill(password);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page.getByRole('heading', { name: 'Operational Command Overview' })).toBeVisible();
  await page.mouse.move(1, 1);
  await page.getByRole('link', { name: 'Log Explorer' }).click();
  await expect(page.getByText('IncidentIQ connection test', { exact: false }).first()).toBeVisible();
  await page.setViewportSize({ width: 375, height: 812 });
  await page.screenshot({ path: '../docs/frontend/mobile-logs.png', fullPage: true });
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375);
  for (const width of [768, 1024, 1440]) {
    await page.setViewportSize({width, height:960});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await page.getByRole('link', {name:'Overview'}).click();
  await expect(page.getByText(/Live Event Stream.*connected/i)).toBeVisible();
  const ingest = await page.request.post('/api/v1/logs/ingest', {
    headers: { 'X-IncidentIQ-API-Key': key },
    data: {
      eventId: randomUUID(),
      level: 'FATAL',
      message: 'Checkout worker terminated',
      exceptionType: 'OutOfMemoryError',
      occurredAt: new Date().toISOString(),
    },
  });
  expect(ingest.ok()).toBeTruthy();
  await page.getByRole('link', { name: 'Overview' }).click();
  await expect(page.getByText('Operational Command Overview')).toBeVisible();
  await page.mouse.move(1, 1);
  await expect(
      page
        .getByText('Active Incidents', { exact: true })
        .first()
        .locator('..')
        .locator('..')
        .locator('p')
        .first(),
    ).toHaveText('1', { timeout: 25000 });
  await page.screenshot({ path: '../docs/frontend/overview.png', fullPage: true });
  await page.getByRole('link', { name: /Notifications inbox/ }).click();
  await expect(page.getByRole('link', { name: 'Inspect' }).first()).toBeVisible({ timeout: 32000 });
  await page.getByRole('button', { name: 'Mark Read', exact: true }).first().click();
  await expect(page.getByText('READ', { exact: true }).first()).toBeVisible();
  await page.getByRole('link', { name: 'Inspect' }).first().click();
  await page.getByRole('button', { name: 'Acknowledge', exact: true }).click();
  await expect(page.locator('#resolve-note')).toBeVisible();
  await expect(page.getByText('ACKNOWLEDGED', { exact: true }).first()).toBeVisible();
  await page.screenshot({ path: '../docs/frontend/incident.png', fullPage: true });
  const detail = page.url();
  if (process.env.IQ_LIVE_AI === '1') {
    await page.getByRole('button', { name: 'Trigger AI Investigation' }).click();
    await expect(page.getByText('Ranked Root Cause Hypotheses')).toBeVisible({ timeout: 60000 });
    await page.locator('button:has-text("E1")').first().click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await page.getByRole('link', { name: 'Knowledge Base' }).click();
    await page.getByLabel('RAG search query').fill('Checkout worker');
    await page.getByRole('button', { name: 'Retrieve' }).click();
    await expect(page.getByText(/Semantic hits/)).toBeVisible();
    await page.goto(detail);
  }
  await page.locator('#resolve-note').fill('Worker restarted and checked');
  await page.getByRole('button', { name: 'Resolve', exact: true }).click();
  await page.getByRole('button', { name: 'Confirm Transition', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Reopen', exact: true })).toBeVisible();
  await page.getByRole('link', { name: 'Overview' }).click();
  await expect(page.getByText('Resolved (24H)').locator('..').locator('..').locator('p').first()).toHaveText(
    '1',
  );
  await page.getByRole('link', { name: 'Detection Rules' }).click();
  await page.getByText('Create detection rule').click();
  await page.getByLabel('Name', { exact: true }).first().fill('Backend failures');
  await page.getByRole('button', { name: 'Create rule', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Backend failures' })).toBeVisible();
  await page.getByRole('link', { name: 'Services & Keys' }).click();
  await expect(page.getByRole('button', { name: 'Rotate' })).toBeVisible();
  await page.getByRole('button', { name: 'Rotate' }).click();
  await page.getByRole('button', { name: 'Rotate Key' }).click();
  await expect(page.getByText(/New Ingestion API Key/)).toBeVisible();
  await page.getByText('Dismiss', { exact: true }).click();
  await page
    .getByRole('button', { name: /Revoke/ })
    .first()
    .click();
  await page.getByRole('button', { name: 'Revoke Key' }).click();
  await expect(page.getByRole('button', { name: 'Rotate' })).toHaveCount(0);
  await page.getByRole('link', { name: 'Projects', exact: true }).click();
  await page.getByLabel('Project name', { exact: true }).fill('Isolated workspace ' + Date.now());
  await page.getByRole('button', { name: 'Create project' }).click();
  await page.getByRole('row').filter({ hasText: 'Isolated workspace' }).getByText('Open').click();
  await page.getByRole('link', { name: 'Incidents', exact: true }).click();
  await expect(page.getByText('No incidents found')).toBeVisible();
  const viewer = 'viewer-' + Date.now() + '@example.com';
  const registration = await page.request.post('/api/v1/auth/register', {
    data: { email: viewer, password, firstName: 'Test', lastName: 'Viewer' },
  });
  expect(registration.ok()).toBeTruthy();
  await page.getByRole('link', { name: 'Project Settings' }).click();
  await page.getByLabel('Member email').fill(viewer);
  await page.getByLabel('Member role', { exact: true }).selectOption('VIEWER');
  await page.getByRole('button', { name: 'Add Member' }).click();
  await expect(page.getByText(viewer, { exact: true })).toBeVisible();
  await page.getByLabel('Sign out').click();
  await page.locator('#login-email').fill(viewer);
  await page.locator('#login-password').fill(password);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page.getByText('Operational Command Overview')).toBeVisible();
  await expect(page.getByRole('link', { name: 'Integrations' })).toHaveCount(0);
  await page.getByRole('link', { name: 'Services & Keys' }).click();
  await expect(page.getByText('Registered Services')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Register' })).toHaveCount(0);
  await page.goto(detail);
  await expect(page.getByRole('button', { name: 'Trigger AI Investigation' })).toHaveCount(0);
  await expect(page.getByRole('alert').first()).toBeVisible();
  await page.getByLabel('Sign out').click();
  await expect(page).toHaveURL(/login/);
  expect(await page.evaluate(() => sessionStorage.getItem('iiq_auth_tokens') === null)).toBe(true);
});

test('public landing page, docs portal, responsive viewports and isolated demo workflow', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: /From Production Errors to Actionable Insights/i })).toBeVisible();
  for (const width of [1920, 1440, 1280, 1024, 768, 390, 375]) {
    await page.setViewportSize({ width, height: 800 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.getByRole('link', { name: /Explore Live Demo/i }).first().click();
  await expect(page.getByText(/Commerce Platform — Interactive IncidentIQ Demonstration/i)).toBeVisible();
  await page.getByRole('button', { name: /Scenario A: DB Connection Exhaustion/i }).click();
  await page.getByRole('tab', { name: /Incidents & AI RCA/i }).click();
  await page.getByRole('button', { name: /Run Deterministic AI RCA/i }).click();
  await expect(page.getByText(/Deterministic AI Investigation Report/i)).toBeVisible();
  await page.getByRole('button', { name: /Resolve Incident/i }).click();
  await page.goto('/docs/log-ingestion');
  await expect(page.getByRole('heading', { name: /Structured Log Ingestion & SDK Examples/i })).toBeVisible();
});

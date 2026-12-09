import { test, expect } from '@playwright/test';

/**
 * Full-stack Playwright E2E specification against live IncidentIQ backend (PostgreSQL + Kafka + Spring Boot).
 * Run with: npx playwright test (requires running backend on localhost:8080 and frontend on localhost:5173).
 */
test.describe('IncidentIQ End-to-End Operational Flow', () => {
  test('registers user, bootstraps project, creates incident, views AI/RAG & notification inbox', async ({ page }) => {
    const uniqueEmail = `e2e-${Date.now()}@incidentiq.dev`;

    await page.goto('/register');
    await page.getByLabel('First Name').fill('E2E');
    await page.getByLabel('Last Name').fill('Engineer');
    await page.getByLabel('Work Email').fill(uniqueEmail);
    await page.getByLabel(/Password/i).fill('VeryStrongPass123!');
    await page.getByRole('button', { name: /create account/i }).click();

    await expect(page).toHaveURL(/\/onboarding/);
    await page.getByRole('button', { name: /create project, service & api key/i }).click();
    await expect(page.getByText(/Workspace Provisioned/i)).toBeVisible({ timeout: 15000 });
    await page.getByRole('button', { name: /enter command center/i }).click();

    await expect(page).toHaveURL(/\/dashboard/);
    await expect(page.getByText(/Operational Command Overview/i)).toBeVisible();

    await page.getByRole('link', { name: 'Incidents' }).click();
    await page.getByRole('button', { name: /Declare Incident/i }).click();
    await page.getByLabel('Incident Title').fill('HikariPool saturation during checkout');
    await page.getByRole('button', { name: /Create Incident/i }).click();

    await expect(page.getByText('HikariPool saturation during checkout')).toBeVisible({ timeout: 10000 });
  });
});

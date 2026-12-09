import { test, expect } from '@playwright/test'

test('teacher can open grouping contexts', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('tab', { name: 'Contexts' }).click()
  await expect(page.getByRole('heading', { name: 'Grouping contexts' })).toBeVisible()
  await expect(page.getByLabel('Teacher dashboard')).toBeVisible()
})

test('student area exposes search and profile controls', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('searchbox', { name: 'Search students' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'New student' })).toBeVisible()
})

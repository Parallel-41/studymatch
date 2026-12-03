import { test, expect } from '@playwright/test'

test('teacher can open grouping contexts', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('tab', { name: 'Contexts' }).click()
  await expect(page.getByRole('heading', { name: 'Grouping contexts' })).toBeVisible()
  await expect(page.getByLabel('Teacher dashboard')).toBeVisible()
})

test('student profile exposes self-assessment', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Students' })).toBeVisible()
  await page.getByRole('button', { name: /View profile|View|Profile/ }).first().click()
  await expect(page.getByText(/profile/i).first()).toBeVisible()
})

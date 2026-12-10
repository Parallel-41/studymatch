import { test, expect } from '@playwright/test'

async function signIn(page: import('@playwright/test').Page, email: string) {
  await page.goto('/entrar')
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Palavra-passe').fill('studymatch')
  await page.getByRole('button', { name: 'Entrar' }).click()
}

test('teacher can open grouping contexts', async ({ page }) => {
  await signIn(page, 'teacher1@upt.pt')
  await expect(page).toHaveURL(/\/contextos$/)
  await expect(page.getByRole('heading', { name: 'Contextos de agrupamento' })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Grouping contexts' })).toBeVisible()
})

test('admin can open student management', async ({ page }) => {
  await signIn(page, 'admin@upt.pt')
  await expect(page).toHaveURL(/\/alunos$/)
  await expect(page.getByRole('searchbox', { name: 'Search students' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'New student' })).toBeVisible()
})

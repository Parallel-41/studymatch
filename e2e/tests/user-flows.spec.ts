import { test, expect } from '@playwright/test'

async function signIn(page: import('@playwright/test').Page, email: string) {
  await page.goto('/entrar')
  await page.getByLabel('E-mail').fill(email)
  await page.getByLabel('Palavra-passe').fill('studymatch')
  await page.getByRole('button', { name: 'Entrar' }).click()
}

test('teacher can create and review a formation', async ({ page }) => {
  await signIn(page, 'teacher1@upt.pt')
  await expect(page).toHaveURL(/\/contextos$/)
  await expect(page.getByRole('heading', { name: 'Formação de grupos' })).toBeVisible()

  const context = page.getByRole('link', { name: /Software Quality Final Project \(LEI\)/ })
  await expect(context).toBeVisible()
  await context.click()
  await expect(page).toHaveURL(/\/contextos\/\d+$/)

  await page.getByRole('button', { name: 'Generate groups' }).click()
  const createFormation = page.getByRole('button', { name: 'Criar formação' }).first()
  await expect(createFormation).toBeVisible()
  await createFormation.click()

  await expect(page).toHaveURL(/\/contextos\/\d+\/formacoes\/\d+$/)
  await expect(page.getByRole('heading', { name: 'Quadro de grupos' })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Grupo 1' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Aceitar formação' })).toBeVisible()
})

test('admin can open student management', async ({ page }) => {
  await signIn(page, 'admin@upt.pt')
  await expect(page).toHaveURL(/\/alunos$/)
  await expect(page.getByRole('searchbox', { name: 'Search students' })).toBeVisible()
  await expect(page.getByRole('button', { name: 'New student' })).toBeVisible()
})

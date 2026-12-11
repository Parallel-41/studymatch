import axe from 'axe-core'
import { expect } from 'vitest'

/**
 * Accessibility check with axe-core (#211): WCAG 2.1 A and AA rules plus axe's best practices.
 *
 * `color-contrast` is off because jsdom does not compute styles or draw the page, so axe cannot measure
 * colours here; contrast is checked on the design tokens and by hand (docs/quality/accessibility.md).
 * axe does not replace a manual keyboard and screen reader check.
 */
const OPTIONS: axe.RunOptions = {
  runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'best-practice'] },
  rules: { 'color-contrast': { enabled: false } },
}

function describeViolations(violations: axe.Result[]): string {
  return violations
    .map((violation) => {
      const targets = violation.nodes.map((node) => `    ${node.target.join(' ')}`).join('\n')
      return `${violation.id} (${violation.impact}): ${violation.help}\n  ${violation.helpUrl}\n${targets}`
    })
    .join('\n\n')
}

/** Fails with the list of rules, elements and links to the fix when axe finds a violation. */
export async function expectNoA11yViolations(
  container: axe.ElementContext,
  options: axe.RunOptions = {},
): Promise<void> {
  const results = await axe.run(container, { ...OPTIONS, ...options })
  expect(results.violations, describeViolations(results.violations)).toEqual([])
}

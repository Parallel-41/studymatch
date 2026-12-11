# Accessibility checks with axe (#211)

ISO/IEC 25010 lists accessibility as part of usability: the product can be used by people with the widest range of abilities. The frontend tests check it automatically with [axe-core](https://github.com/dequelabs/axe-core), the engine behind most accessibility checkers.

## How it works

- `frontend/src/test/a11y.ts` has the helper `expectNoA11yViolations(container)`. It runs axe on the rendered page and fails with the rule, the element and a link to the fix for each violation.
- **Rules checked:** WCAG 2.1 levels A and AA (`wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`) and axe's best practices (`best-practice`). For example: names for buttons, links and form fields; labels; headings in order; landmarks (`main`, `nav`, one `h1`); valid ARIA; `lang` and page title.
- **Where it is used** (`npm test`, so also in CI):

  | Test | What is checked |
  |---|---|
  | `src/App.test.tsx` | The app shell and the landing page of #180 at `/`, `/alunos` (signed in as admin), `/contextos` (signed in as teacher), the 404 page, and with the menu open on small screens |
  | `src/components/ui/ui.test.tsx` | Every base component (#180 PR 1) together on one page |

  Every new page of F2–F4 (#181–#183) gets one `await expectNoA11yViolations(container)` in its test once it is merged.
- We use axe-core directly instead of `vitest-axe`: that wrapper has had no release since 2022, and the helper needs only a few lines.

## Violations found

| Violation | Where | State |
|---|---|---|
| `region`: the top bar shown on small screens (logo and menu button) was outside every landmark | App shell, #180 (PR #201) | #225, fixed in #201 (5c0180d: the bar is a `<header>`); the axe tests check the whole shell |

With that fix there are no violations in the shell, the landing page or the base components.

## Limits

- **No colour contrast.** jsdom does not lay out or draw the page, so axe cannot measure contrast (`color-contrast` is off). Contrast is checked on the design tokens of #180 and by hand in the browser (for example with the axe DevTools extension or Lighthouse).
- **Automatic checks find only part of the problems.** axe cannot tell whether an alternative text is meaningful, whether the focus order makes sense, or whether a screen reader announces a change at the right moment.
- **So axe does not replace a manual check.** Before the v1.1.0 release, someone goes through the main flows with the keyboard only (Tab, Shift+Tab, Enter, Esc; visible focus; the "skip to content" link) and with a screen reader (VoiceOver on macOS or NVDA on Windows).

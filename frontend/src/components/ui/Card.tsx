import { useId, type HTMLAttributes, type ReactNode } from 'react'
import { cx } from './cx'

type CardProps = HTMLAttributes<HTMLElement> & {
  title?: string
  description?: string
  actions?: ReactNode
}

/** A panel on the dark background. With a title it is a labelled region. */
export function Card({ title, description, actions, className, children, ...rest }: CardProps) {
  const titleId = useId()

  return (
    <section
      aria-labelledby={title ? titleId : undefined}
      className={cx('rounded-xl border border-line bg-ink-900 p-5 text-fg', className)}
      {...rest}
    >
      {(title || actions) && (
        <header className="mb-4 flex items-start justify-between gap-4">
          <div>
            {title && <h2 id={titleId} className="m-0 text-base font-bold">{title}</h2>}
            {description && <p className="m-0 mt-1 text-sm text-muted">{description}</p>}
          </div>
          {actions && <div className="flex shrink-0 gap-2">{actions}</div>}
        </header>
      )}
      {children}
    </section>
  )
}

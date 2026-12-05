import type { ReactNode } from 'react'

type PageHeaderProps = {
  title: string
  kicker?: string
  subtitle?: ReactNode
  actions?: ReactNode
}

/** The top of every page: the page's only h1, with optional kicker, subtitle and actions. */
export function PageHeader({ title, kicker, subtitle, actions }: PageHeaderProps) {
  return (
    <header className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <div className="min-w-0">
        {kicker && <p className="m-0 mb-1 text-xs font-bold tracking-widest text-accent uppercase">{kicker}</p>}
        <h1 className="m-0 text-2xl font-extrabold text-fg md:text-3xl">{title}</h1>
        {subtitle && <p className="m-0 mt-2 max-w-2xl text-muted">{subtitle}</p>}
      </div>
      {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
    </header>
  )
}

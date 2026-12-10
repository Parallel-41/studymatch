import { Link, useParams } from 'react-router'
import GroupingContexts from '../features/grouping/GroupingContexts'
import StudentList from '../features/students/StudentList'
import { PageHeader } from '../components/ui'
import { messages } from '../i18n/messages'

/** The v1.0 students page inside the new shell; it moves to the new components with F4 (#183). */
export function StudentsPage() {
  return (
    <>
      <PageHeader kicker={messages.pages.students.kicker} title={messages.pages.students.title} />
      <StudentList />
    </>
  )
}

/** The v1.0 contexts page inside the new shell; it moves to the new components with F2 (#181). */
export function ContextsPage() {
  const { contextId } = useParams()

  return (
    <>
      <PageHeader kicker={messages.pages.contexts.kicker} title={messages.pages.contexts.title} />
      <GroupingContexts initialContextId={contextId ? Number(contextId) : undefined} />
    </>
  )
}

export function NotFoundPage() {
  return (
    <>
      <PageHeader title={messages.notFound.title} subtitle={messages.notFound.text} />
      <Link to="/" className="font-semibold text-accent">
        {messages.notFound.back}
      </Link>
    </>
  )
}

import { Link, useParams } from 'react-router'
import GroupingContexts from '../features/grouping/GroupingContexts'
import { StudentImport } from '../features/imports/StudentImport'
import { StudentAreaProfile } from '../features/student-area/StudentAreaProfile'
import { StudentDashboard } from '../features/student-area/StudentDashboard'
import { StudentGroups } from '../features/student-area/StudentGroups'
import { StudentSelfAssessment } from '../features/student-area/StudentSelfAssessment'
import { StudentTrajectory } from '../features/student-area/StudentTrajectory'
import StudentList from '../features/students/StudentList'
import { PageHeader } from '../components/ui'
import { messages } from '../i18n/messages'

export function StudentDashboardPage() {
  const page = messages.pages.studentDashboard
  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={page.kicker} title={page.title} subtitle={page.subtitle} />
      <StudentDashboard />
    </div>
  )
}

export function StudentProfilePage() {
  const page = messages.pages.studentProfile
  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={page.kicker} title={page.title} subtitle={page.subtitle} />
      <StudentAreaProfile />
    </div>
  )
}

export function StudentSelfAssessmentPage() {
  const page = messages.pages.studentSelfAssessment
  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={page.kicker} title={page.title} subtitle={page.subtitle} />
      <StudentSelfAssessment />
    </div>
  )
}

export function StudentGroupsPage() {
  const page = messages.pages.studentGroups
  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={page.kicker} title={page.title} subtitle={page.subtitle} />
      <StudentGroups />
    </div>
  )
}

export function StudentTrajectoryPage() {
  const page = messages.pages.studentTrajectory
  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={page.kicker} title={page.title} subtitle={page.subtitle} />
      <StudentTrajectory />
    </div>
  )
}

/** The v1.0 students page inside the new shell; it moves to the new components with F4 (#183). */
export function StudentsPage() {
  return (
    <>
      <PageHeader kicker={messages.pages.students.kicker} title={messages.pages.students.title} />
      <StudentList />
    </>
  )
}

export function StudentImportPage() {
  const page = messages.pages.imports
  return (
    <div className="mx-auto max-w-5xl">
      <PageHeader kicker={page.kicker} title={page.title} subtitle={page.subtitle} />
      <StudentImport />
    </div>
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

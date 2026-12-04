import { useEffect, useState } from 'react'
import { api } from '../../api/client'
import type { Student } from '../../api/types'
import { EmptyState, ErrorState, LoadingState } from '../../components/AsyncState'
import { academicYearStart } from './academicYear'
import StudentForm, { type StudentFormValues } from './StudentForm'
import { DEGREE_PROGRAMMES } from './studentOptions'
import StudentHistory from './StudentHistory'
import StudentProfile from './StudentProfile'

function StudentList() {
  const [students, setStudents] = useState<Student[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [retryKey, setRetryKey] = useState(0)
  const [search, setSearch] = useState('')
  const [editingStudent, setEditingStudent] = useState<Student | null>(null)
  const [historyStudent, setHistoryStudent] = useState<Student | null>(null)
  const [profileStudent, setProfileStudent] = useState<Student | null>(null)

  useEffect(() => {
    let isMounted = true

    const loadStudents = async () => {
      try {
        const data = await api.students(search)
        if (isMounted) {
          setStudents(data)
          setError(null)
        }
      } catch (err) {
        if (isMounted) {
          setError(err instanceof Error ? err.message : 'Unable to load students')
        }
      } finally {
        if (isMounted) {
          setLoading(false)
        }
      }
    }

    void loadStudents()

    return () => {
      isMounted = false
    }
  }, [search, retryKey])

  const handleSubmit = async (values: StudentFormValues) => {
    if (editingStudent?.id) {
      const updated = await api.updateStudent(editingStudent.id, values)

      setStudents((current) =>
        current.map((student) => (student.id === updated.id ? updated : student)),
      )
      setEditingStudent(null)
      return
    }

    const created = await api.createStudent(values)
    setStudents((current) => [created, ...current])
    setEditingStudent(null)
  }

  const retryStudents = () => {
    setLoading(true)
    setError(null)
    setRetryKey((key) => key + 1)
  }

  const handleCancel = () => {
    setEditingStudent(null)
  }

  if (loading) {
    return <LoadingState message="Loading students..." />
  }

  return (
    <div className="student-list-shell">
      <div className="student-toolbar">
        <div className="search-box">
          <label htmlFor="student-search">Search students</label>
          <input
            id="student-search"
            type="search"
            value={search}
            placeholder="Search by name or number"
            onChange={(event) => {
              setLoading(true)
              setError(null)
              setSearch(event.target.value)
            }}
          />
        </div>

        <button
          type="button"
          onClick={() => setEditingStudent({
            id: 0,
            number: '',
            name: '',
            email: '',
            currentYear: 1,
          })}
        >
          New student
        </button>
      </div>

      {error ? <ErrorState error={error} onRetry={retryStudents} /> : null}

      {editingStudent ? (
        <div className="student-form-panel">
          <h2>{editingStudent.id ? 'Edit student' : 'Create student'}</h2>
          <StudentForm
            initialValues={
              editingStudent.id
                ? {
                    number: editingStudent.number,
                    name: editingStudent.name,
                    email: editingStudent.email,
                    registrationYear:
                      editingStudent.registrationYear ?? academicYearStart() - editingStudent.currentYear + 1,
                    degreeProgramCode: editingStudent.degreeProgram?.code ?? DEGREE_PROGRAMMES[0].code,
                  }
                : undefined
            }
            onSubmit={handleSubmit}
            onCancel={handleCancel}
            submitLabel={editingStudent.id ? 'Save changes' : 'Create student'}
          />
        </div>
      ) : null}

      {!error && students.length === 0 ? <EmptyState message="No students yet." /> : null}
      {!error && students.length > 0 ? (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Number</th>
                <th>Name</th>
                <th>Email</th>
                <th>Year</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {students.map((student) => (
                <tr key={student.id}>
                  <td>{student.number}</td>
                  <td>{student.name}</td>
                  <td>{student.email}</td>
                  <td>{student.currentYear}</td>
                  <td>
                    <button type="button" onClick={() => setEditingStudent(student)}>
                      Edit
                    </button>
                    <button
                      type="button"
                      onClick={() => setHistoryStudent((current) => current?.id === student.id ? null : student)}
                    >
                      {historyStudent?.id === student.id ? 'Hide history' : 'History'}
                    </button>
                    <button
                      type="button"
                      onClick={() => setProfileStudent((current) => current?.id === student.id ? null : student)}
                    >
                      {profileStudent?.id === student.id ? 'Hide profile' : 'Profile'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      {historyStudent ? (
        <div className="student-history-panel">
          <h2>{historyStudent.name}</h2>
          <StudentHistory studentId={historyStudent.id} />
        </div>
      ) : null}

      {profileStudent ? <StudentProfile key={profileStudent.id} student={profileStudent} /> : null}
    </div>
  )
}

export default StudentList

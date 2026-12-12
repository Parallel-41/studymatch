import type {
  CompetencyExplanation,
  CourseUnit,
  HealthResponse,
  GroupingContext,
  GroupingContextDraft,
  StudentProfileData,
  Student,
  StudentAttempt,
  StudentAttemptDraft,
  GroupGeneration,
  GroupGenerationHistoryItem,
  GroupFormation,
  SelfAssessmentData,
  Quiz,
  QuizAttemptResult,
  QuizScore,
  StudentGroup,
  Trajectory,
  PeerReview,
  PeerReviewDraft,
} from './types'
import {
  fromBackendExplanation,
  fromBackendHistory,
  fromBackendProfile,
  toBackendAttempt,
  type BackendExplanation,
  type BackendHistory,
  type BackendProfile,
} from './mappers'
import { apiFetch, type Session, type SessionUser } from './session'

/** Body of POST and PUT /api/students (StudentRequest in the backend). */
export type StudentDraft = {
  number: string
  name: string
  email: string
  registrationYear: number
  degreeProgramCode: string
}

export type GroupingConstraintType = 'TOGETHER' | 'APART'

export type GroupingConstraint = {
  id: number
  type: GroupingConstraintType
  studentIds: number[]
}

export type GroupingConstraintDraft = Omit<GroupingConstraint, 'id'>

/** One problem of an import file (#179); `field` is null when it is the whole line or file. */
export type ImportError = { line: number; field: string | null; code: string; message: string }

export type ImportReport = { rows: number; valid: number; errors: ImportError[] }

/** Shown once after an import (#239): each new student's account and its initial password. */
export type InitialPassword = { number: string; email: string; initialPassword: string }

export type ImportResult = { created: number; initialPasswords?: InitialPassword[] }

const academicYearStart = (now = new Date()) => (now.getMonth() >= 8 ? now.getFullYear() : now.getFullYear() - 1)

const draftToStudent = (id: number, draft: StudentDraft): Student => ({
  id,
  number: draft.number,
  name: draft.name,
  email: draft.email,
  registrationYear: draft.registrationYear,
  currentYear: academicYearStart() - draft.registrationYear + 1,
  degreeProgram: { code: draft.degreeProgramCode, name: draft.degreeProgramCode },
})

const mockCourseUnits: CourseUnit[] = [
  { code: 'DB1', name: 'Bases de Dados I', curricularYear: 2, semester: 1, ects: 6 },
  { code: 'PROG1', name: 'Programação I', curricularYear: 1, semester: 1, ects: 6 },
]

export class ApiError extends Error {
  status?: number
  code?: string
  details?: unknown

  constructor(message: string, status?: number, code?: string, details?: unknown) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
  }
}

const mockHealth: HealthResponse = {
  status: 'UP',
  service: 'studymatch-backend',
  timestamp: '2026-10-07T09:00:00Z',
}

const mockStudents: Student[] = [
  { id: 1, number: 'a20240001', name: 'Ana Ribeiro', email: 'ana.ribeiro@example.pt', currentYear: 3 },
  { id: 2, number: 'a20240002', name: 'Bruno Silva', email: 'bruno.silva@example.pt', currentYear: 2 },
  { id: 3, number: 'a20240003', name: 'Carla Costa', email: 'carla.costa@example.pt', currentYear: 1 },
  { id: 4, number: 'a20240004', name: 'Diogo Almeida', email: 'diogo.almeida@example.pt', currentYear: 4 },
  { id: 5, number: 'a20240005', name: 'Eva Martins', email: 'eva.martins@example.pt', currentYear: 3 },
  { id: 6, number: 'a20240006', name: 'Filipe Rocha', email: 'filipe.rocha@example.pt', currentYear: 2 },
]

const mockAttempts: Record<number, StudentAttempt[]> = {
  1: [
    { id: 1, course: 'Algorithms', academicYear: '2024/2025', semester: 1, grade: 15 },
    { id: 2, course: 'Databases', academicYear: '2024/2025', semester: 1, grade: 18 },
    { id: 3, course: 'Software Engineering', academicYear: '2024/2025', semester: 2, grade: 17 },
  ],
}

const mockCompetencyExplanation: CompetencyExplanation = {
  level: 3.6,
  contributions: [
    { courseUnit: 'Algorithms', grade: 16, weight: 0.45, recencyFactor: 0.9, percentageOfLevel: 35 },
    { courseUnit: 'Software Engineering', grade: 17, weight: 0.35, recencyFactor: 0.8, percentageOfLevel: 30 },
  ],
  selfAssessmentShare: 35,
}

const mockStudentProfile: StudentProfileData = {
  areas: [
    { code: 'technical', name: 'Technical', level: 76, confidence: 0.7 },
    { code: 'analytical', name: 'Analytical', level: 84, confidence: 0.8 },
    { code: 'collaboration', name: 'Collaboration', level: 58, confidence: 0.5 },
    { code: 'communication', name: 'Communication', level: 0, confidence: 0.2 },
  ],
  competencies: [
    { code: 'problem-solving', name: 'Problem solving', areaCode: 'analytical', level: 84, confidence: 'HIGH' },
    { code: 'programming', name: 'Programming', areaCode: 'technical', level: 76, confidence: 'MEDIUM' },
    { code: 'teamwork', name: 'Teamwork', areaCode: 'collaboration', level: 58, confidence: 'LOW' },
    { code: 'presentation', name: 'Presentation', areaCode: 'communication', level: 0, confidence: 'LOW' },
  ],
}

const matchQuery = (student: Student, query: string) => {
  const normalizedQuery = query.trim().toLowerCase()

  if (!normalizedQuery) {
    return true
  }

  return [student.number, student.name, student.email]
    .join(' ')
    .toLowerCase()
    .includes(normalizedQuery)
}

const buildStudentUrl = (query?: string) => {
  if (!query) {
    return '/api/students'
  }

  return `/api/students?q=${encodeURIComponent(query)}`
}

async function getJson<T>(path: string, fallback: T): Promise<T> {
  try {
    const response = await apiFetch(path)
    const payload = (await response.json().catch(() => null)) as
      | { code?: string; message?: string; details?: unknown }
      | null

    if (!response.ok) {
      const responseMessage =
        typeof payload?.message === 'string'
          ? payload.message
          : `${response.status}: ${response.statusText}`

      throw new ApiError(`${responseMessage} (${response.status})`, response.status, payload?.code, payload?.details)
    }

    return ((payload as T) ?? fallback) as T
  } catch (error) {
    if (error instanceof ApiError) {
      throw error
    }

    return fallback
  }
}

async function getRequiredJson<T>(path: string): Promise<T> {
  try {
    const response = await apiFetch(path)
    const payload = (await response.json().catch(() => null)) as
      | (T & { code?: string; message?: string; details?: unknown })
      | null

    if (!response.ok) {
      const message = typeof payload?.message === 'string'
        ? payload.message
        : `${response.status}: ${response.statusText}`
      throw new ApiError(message, response.status, payload?.code, payload?.details)
    }

    if (payload == null) throw new ApiError('The API returned no data.', response.status)
    return payload
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError(error instanceof Error ? error.message : 'Unable to reach the API.')
  }
}

type Request = (input: string, init?: RequestInit) => Promise<Response>

async function sendJson<T>(
  method: string,
  path: string,
  body: unknown,
  errorMessage: string,
  request: Request = apiFetch,
): Promise<T> {
  try {
    const response = await request(path, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
    const payload = (await response.json().catch(() => null)) as
      | (T & { code?: string; message?: string; details?: unknown })
      | null

    if (!response.ok) {
      throw new ApiError(payload?.message ?? errorMessage, response.status, payload?.code, payload?.details)
    }
    if (payload == null) throw new ApiError('The API returned no data.', response.status)
    return payload
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError(error instanceof Error ? error.message : errorMessage)
  }
}

/** Sends a file as a form. A 400 with a list of errors keeps it in `details`. */
async function sendFile<T>(path: string, file: File, errorMessage: string): Promise<T> {
  try {
    const form = new FormData()
    form.append('file', file)
    const response = await apiFetch(path, { method: 'POST', body: form })
    const payload = (await response.json().catch(() => null)) as
      | (T & Partial<ImportReport> & { message?: string })
      | null

    if (!response.ok) {
      const details = payload?.errors && { rows: payload.rows, valid: payload.valid, errors: payload.errors }
      throw new ApiError(payload?.message ?? errorMessage, response.status, undefined, details)
    }
    if (payload == null) throw new ApiError('The API returned no data.', response.status)
    return payload
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError(error instanceof Error ? error.message : errorMessage)
  }
}

async function sendDelete(path: string, errorMessage: string): Promise<void> {
  try {
    const response = await apiFetch(path, { method: 'DELETE' })
    if (!response.ok) throw new ApiError(errorMessage, response.status)
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw new ApiError(error instanceof Error ? error.message : errorMessage)
  }
}

export const api = {
  health: () => getJson<HealthResponse>('/api/health', mockHealth),
  // Sign-in (ADR-0005). The API answers 401 for a wrong e-mail or password and 429 while the account is locked.
  // Plain fetch: a token still stored from an earlier session is not sent, and a failed sign-in does not end it.
  login: (email: string, password: string) =>
    sendJson<Session>('POST', '/api/auth/login', { email, password }, 'Unable to sign in.', (input, init) =>
      fetch(input, init)),
  me: () => getRequiredJson<SessionUser>('/api/auth/me'),
  logout: async () => {
    try {
      await apiFetch('/api/auth/logout', { method: 'POST' })
    } catch {
      // Signing out always ends the session in the browser, even when the API cannot be reached.
    }
  },
  students: async (query = '') => {
    const path = buildStudentUrl(query)
    const fallback = mockStudents.filter((student) => matchQuery(student, query))

    return getJson<Student[]>(path, fallback)
  },
  createStudent: async (draft: StudentDraft) => {
    const payload = draftToStudent(Date.now(), draft)

    try {
      const response = await apiFetch('/api/students', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(draft),
      })
      const body = (await response.json().catch(() => null)) as
        | (Student & { message?: string; code?: string; details?: unknown })
        | null

      if (!response.ok) {
        throw new ApiError(body?.message ?? 'Unable to create student.', response.status, body?.code, body?.details)
      }

      return (body ?? payload) as Student
    } catch (error) {
      if (error instanceof ApiError) {
        throw error
      }

      mockStudents.unshift(payload)
      return payload
    }
  },
  updateStudent: async (id: number, draft: StudentDraft) => {
    const payload = draftToStudent(id, draft)

    try {
      const response = await apiFetch(`/api/students/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(draft),
      })
      const body = (await response.json().catch(() => null)) as
        | (Student & { message?: string; code?: string; details?: unknown })
        | null

      if (!response.ok) {
        throw new ApiError(body?.message ?? 'Unable to update student.', response.status, body?.code, body?.details)
      }

      return (body ?? payload) as Student
    } catch (error) {
      if (error instanceof ApiError) {
        throw error
      }

      const index = mockStudents.findIndex((currentStudent) => currentStudent.id === id)
      if (index >= 0) {
        mockStudents[index] = payload
      }
      return payload
    }
  },
  previewStudentImport: (file: File) =>
    sendFile<ImportReport>('/api/imports/students/preview', file, 'Unable to check the file.'),
  importStudents: (file: File) =>
    sendFile<ImportResult>('/api/imports/students', file, 'Unable to import the file.'),
  courseUnits: () => getJson<CourseUnit[]>('/api/course-units', mockCourseUnits),
  studentAttempts: async (studentId: number) => {
    const history = await getJson<BackendHistory | null>(`/api/students/${studentId}/history`, null)
    return history ? fromBackendHistory(history) : (mockAttempts[studentId] ?? [])
  },
  competencyExplanation: async (studentId: number, competencyCode: string) => {
    const explanation = await getJson<BackendExplanation | null>(
      `/api/students/${studentId}/profile/competencies/${encodeURIComponent(competencyCode)}/explanation`,
      null,
    )
    return explanation ? fromBackendExplanation(explanation) : mockCompetencyExplanation
  },
  studentProfile: async (studentId: number) => {
    const profile = await getJson<BackendProfile | null>(`/api/students/${studentId}/profile`, null)
    return profile ? fromBackendProfile(profile) : mockStudentProfile
  },
  // The v1 grouping page loads one profile per eligible student; JMeter #121 measures this N+1-style request pattern.
  groupingStudents: async () => {
    const students = await getRequiredJson<Student[]>('/api/students')
    return await Promise.all(students.map(async (student) => {
      const backendProfile = await getRequiredJson<BackendProfile>(`/api/students/${student.id}/profile`)
      const profile = fromBackendProfile(backendProfile)
      const hasEvidence = profile.areas.some((area) => area.level !== null && (area.confidence ?? 0) > 0)
      return { ...student, profile, coldStart: !hasEvidence }
    }))
  },
  groupingContexts: () => getRequiredJson<GroupingContext[]>('/api/grouping-contexts'),
  groupingContext: (contextId: number) =>
    getRequiredJson<GroupingContext>(`/api/grouping-contexts/${contextId}`),
  createGroupingContext: (draft: GroupingContextDraft) =>
    sendJson<GroupingContext>('POST', '/api/grouping-contexts', draft, 'Unable to create grouping context.'),
  addStudentAttempt: async (studentId: number, attempt: StudentAttemptDraft) => {
    const { season, ...fields } = attempt
    const payload: StudentAttempt = {
      ...fields,
      id: Date.now(),
      course: season && season !== 'NORMAL' ? `${fields.course} (${season})` : fields.course,
    }

    try {
      const response = await apiFetch(`/api/students/${studentId}/attempts`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(toBackendAttempt(attempt)),
      })
      const body = (await response.json().catch(() => null)) as
        | (StudentAttempt & { message?: string; code?: string; details?: unknown })
        | null

      if (!response.ok) {
        throw new ApiError(body?.message ?? 'Unable to add attempt.', response.status, body?.code, body?.details)
      }

      return payload
    } catch (error) {
      if (error instanceof ApiError) {
        throw error
      }

      mockAttempts[studentId] ??= []
      mockAttempts[studentId].push(payload)
      return payload
    }
  },
  studentGroups: (studentId: number) => getRequiredJson<StudentGroup[]>(`/api/students/${studentId}/groups`),
  studentTrajectory: (studentId: number) => getRequiredJson<Trajectory>(`/api/students/${studentId}/trajectory`),
  peerReviews: (studentId: number) => getRequiredJson<PeerReview[]>(`/api/students/${studentId}/peer-reviews`),
  reviewPeer: (studentId: number, draft: PeerReviewDraft) =>
    sendJson<PeerReview>('POST', `/api/students/${studentId}/peer-reviews`, draft, 'Não foi possível enviar a avaliação.'),
  getSelfAssessment: (studentId: number) =>
    getRequiredJson<SelfAssessmentData>(`/api/students/${studentId}/self-assessment`),
  saveSelfAssessment: (studentId: number, data: SelfAssessmentData) =>
    sendJson<SelfAssessmentData>(
      'PUT',
      `/api/students/${studentId}/self-assessment`,
      data,
      'Error saving self-assessment',
    ),
  saveGroupingParticipants: (contextId: number, studentIds: number[]) =>
    sendJson<GroupingContext>(
      'PUT',
      `/api/grouping-contexts/${contextId}/participants`,
      { studentIds },
      'Unable to save participants.',
    ),
  groupGenerations: (contextId: number) =>
    getRequiredJson<GroupGenerationHistoryItem[]>(`/api/grouping-contexts/${contextId}/generations`),
  groupGeneration: (contextId: number, generationId: number) =>
    getRequiredJson<GroupGeneration>(`/api/grouping-contexts/${contextId}/generations/${generationId}`),
  createFormation: (contextId: number, generationId: number) =>
    sendJson<GroupFormation>(
      'POST',
      `/api/grouping-contexts/${contextId}/formations`,
      { generationId },
      'Unable to create a formation.',
    ),
  groupFormation: (contextId: number, formationId: number) =>
    getRequiredJson<GroupFormation>(`/api/grouping-contexts/${contextId}/formations/${formationId}`),
  moveFormationStudent: (contextId: number, formationId: number, studentId: number, toGroup: number) =>
    sendJson<GroupFormation>(
      'POST',
      `/api/grouping-contexts/${contextId}/formations/${formationId}/moves`,
      { studentId, toGroup },
      'Unable to move the student.',
    ),
  markGroupingContextReady: (contextId: number) =>
    sendJson<GroupingContext>(
      'POST',
      `/api/grouping-contexts/${contextId}/ready`,
      {},
      'Unable to mark the context as ready.',
    ),
  acceptFormation: (contextId: number, formationId: number) =>
    sendJson<GroupFormation>(
      'POST',
      `/api/grouping-contexts/${contextId}/formations/${formationId}/accept`,
      {},
      'Unable to accept the formation.',
    ),
  generateGroups: async (contextId: number) => {
    try {
      const response = await apiFetch(`/api/grouping-contexts/${contextId}/generations`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({}),
      })
      const body = (await response.json().catch(() => null)) as
        | (GroupGeneration & { message?: string; code?: string; details?: unknown })
        | null

      if (!response.ok) {
        throw new ApiError(body?.message ?? 'Unable to generate groups.', response.status, body?.code, body?.details)
      }
      if (body == null) throw new ApiError('The API returned no data.', response.status)
      return body
    } catch (error) {
      if (error instanceof ApiError) {
        throw error
      }

      throw new ApiError(error instanceof Error ? error.message : 'Unable to generate groups.')
    }
  },
  groupingConstraints: (contextId: number) =>
    getRequiredJson<GroupingConstraint[]>(`/api/grouping-contexts/${contextId}/constraints`),
  addGroupingConstraint: (contextId: number, draft: GroupingConstraintDraft) =>
    sendJson<GroupingConstraint>('POST', `/api/grouping-contexts/${contextId}/constraints`, draft, 'Unable to add constraint.'),
  removeGroupingConstraint: (contextId: number, constraintId: number) =>
    sendDelete(`/api/grouping-contexts/${contextId}/constraints/${constraintId}`, 'Unable to remove constraint.'),
  quizzes: () => getRequiredJson<Quiz[]>('/api/quizzes'),
  quiz: (quizId: number) => getRequiredJson<Quiz>(`/api/quizzes/${quizId}`),
  attemptQuiz: (studentId: number, quizId: number, answers: Record<number, number>) =>
    sendJson<QuizAttemptResult>('POST', `/api/students/${studentId}/quiz-attempts`, { quizId, answers }, 'Unable to submit quiz.'),
  quizScores: (studentId: number) => getRequiredJson<QuizScore[]>(`/api/students/${studentId}/quiz-scores`),
}

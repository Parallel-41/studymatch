export type HealthResponse = {
  status: string
  service: string
  timestamp: string
}

export type Student = {
  id: number
  number: string
  name: string
  email: string
  currentYear: number
  registrationYear?: number
  degreeProgram?: { code: string; name: string }
}

export type CourseUnit = {
  code: string
  name: string
  curricularYear: number
  semester: number
  ects: number
}

export type StudentAttempt = {
  id: number
  course: string
  academicYear: string
  semester: number
  grade: number
}

export type AssessmentSeason = 'NORMAL' | 'RECURSO' | 'ESPECIAL' | 'MELHORIA'

export type StudentAttemptDraft = Omit<StudentAttempt, 'id'> & { season?: AssessmentSeason }

export type CompetencyContribution = {
  courseUnit: string
  grade: number
  weight: number
  recencyFactor: number
  percentageOfLevel: number
}

export type CompetencyExplanation = {
  level: number
  contributions: CompetencyContribution[]
  selfAssessmentShare: number
}

export type ProfileConfidence = 'HIGH' | 'MEDIUM' | 'LOW'

export type ProfileArea = {
  code: string
  name: string
  level: number | null
  confidence?: number
}

/** The six competency areas of the catalogue (ADR-0003). The API sends them as plain strings. */
export type AreaCode = 'PROG' | 'DB' | 'WEB' | 'QUAL' | 'MATH' | 'SOFT'

export type ProfileCompetency = {
  code: string
  name: string
  areaCode: string
  level: number | null
  confidence: ProfileConfidence | null
}

export type StudentProfileData = {
  areas: ProfileArea[]
  competencies: ProfileCompetency[]
}

export type SelfAssessmentData = {
  levels: Record<string, number>
}

/** One line of GET /api/students/{id}/groups (#192): the group mates come by name only. */
/** GET /api/students/{id}/trajectory (#176): enrolments per academic year and semester, with their attempts. */
export type TrajectoryAttempt = { id: number; season: AssessmentSeason; grade: number | null; date: string | null }

export type EnrolmentStatus = 'ENROLLED' | 'PASSED' | 'FAILED' | 'WITHDRAWN'

export type TrajectoryEnrolment = {
  id: number
  courseUnitCode: string
  courseUnitName: string
  curricularYear: number
  semester: number
  ects: number
  academicYear: string
  status: EnrolmentStatus
  withdrawnAt: string | null
  finalGrade: number | null
  attempts: TrajectoryAttempt[]
}

export type Trajectory = {
  summary: { completedEcts: number; weightedAverage: number | null; passedUnits: number; inProgressUnits: number }
  years: { academicYear: string; semesters: { semester: number; enrolments: TrajectoryEnrolment[] }[] }[]
}

export type StudentGroup = {
  contextId: number
  contextName: string
  contextStatus: 'PUBLISHED' | 'CLOSED'
  formationId: number
  acceptedAt: string
  groupNumber: number
  groupExplanation: string
  explanation: string
  members: { studentId: number; number: string; name: string }[]
}

/** A review the student made of a group mate (#178). */
export type PeerReview = {
  id: number
  formationId: number
  revieweeId: number
  score: number
  comment: string | null
  createdAt: string
}

export type PeerReviewDraft = Pick<PeerReview, 'formationId' | 'revieweeId' | 'score'> & { comment: string }

export type GroupingContext = {
  id: number
  name: string
  description: string
  status: 'DRAFT' | 'READY' | 'PUBLISHED' | 'CLOSED'
  createdAt: string
  studentIds: number[]
}

export type GroupingContextDraft = Pick<GroupingContext, 'name' | 'description'>

export type GroupingEligibleStudent = Student & {
  profile: StudentProfileData
  coldStart: boolean
}

export type GroupMemberArea = ProfileArea & { confidence: number }

export type GroupMemberSummary = {
  studentId: number
  number: string
  name: string
  areas: GroupMemberArea[]
  explanation: string
}

export type GroupAreaSummary = {
  code: string
  name: string
  level: number | null
}

export type GeneratedGroup = {
  id: number
  number: number
  score: number
  areas: GroupAreaSummary[]
  explanation: string
  members: GroupMemberSummary[]
}

export type GroupGeneration = {
  id: number
  generatedAt: string
  score: number
  warning?: string
  groups: GeneratedGroup[]
}

export type GroupGenerationHistoryItem = {
  id: number
  generatedAt: string
  score: number
  groupCount: number
  warning?: string
}

export type QuizOption = { id: number; text: string }
export type QuizQuestion = { id: number; prompt: string; options: QuizOption[] }
export type Quiz = { id: number; title: string; areaCode: string; questions: QuizQuestion[] }
export type QuizAttemptResult = { quizId: number; areaCode: string; score: number; correctAnswers: number; totalQuestions: number }
export type QuizScore = { quizId: number; title: string; areaCode: string; score: number; attemptedAt: string }

export type GroupFormationGroup = Omit<GeneratedGroup, 'id'> & { id: number | null }

export type GroupFormation = {
  id: number
  contextId: number
  generationId: number
  createdAt: string
  acceptedAt: string | null
  score: number
  groups: GroupFormationGroup[]
}

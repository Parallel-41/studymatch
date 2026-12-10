import type { AreaCode } from '../../api/types'

export type ContextState = 'DRAFT' | 'READY' | 'PUBLISHED' | 'CLOSED'

export type TeacherContext = {
  id: number
  name: string
  description: string
  state: ContextState
  groupSize: number
  participantIds: number[]
}

export type ConstraintKind = 'TOGETHER' | 'APART'
export type EligibleStudent = { id: number; name: string; number: string; areas: AreaCode[] }
export type ContextConstraint = { id: number; kind: ConstraintKind; studentIds: [number, number] }
export type FormationGroup = { id: number; number: number; members: EligibleStudent[] }

export const DEMO_CONTEXTS: TeacherContext[] = [
  { id: 1, name: 'Laboratório de produto', description: 'Equipas para o projeto interdisciplinar.', state: 'READY', groupSize: 4, participantIds: [1, 2, 3, 4, 5, 6, 7, 8] },
  { id: 2, name: 'Projeto de bases de dados', description: 'Modelação e implementação de dados.', state: 'DRAFT', groupSize: 4, participantIds: [1, 3, 5, 7] },
  { id: 3, name: 'Sprint de experiência', description: 'Prototipagem e avaliação de interfaces.', state: 'PUBLISHED', groupSize: 4, participantIds: [2, 4, 6, 8] },
  { id: 4, name: 'Atividade de qualidade', description: 'Revisão e validação de software.', state: 'CLOSED', groupSize: 4, participantIds: [1, 2, 3, 4] },
]

export const DEMO_FORMATIONS = [
  { id: 42, contextId: 1, name: 'Formação 42', generatedAt: '2026-12-09T14:30:00Z' },
  { id: 41, contextId: 2, name: 'Formação 41', generatedAt: '2026-12-08T10:20:00Z' },
  { id: 39, contextId: 3, name: 'Formação 39', generatedAt: '2026-12-08T11:10:00Z' },
]

export const ELIGIBLE_STUDENTS: EligibleStudent[] = [
  { id: 1, name: 'Ana Ribeiro', number: 'A1042', areas: ['PROG', 'DB', 'WEB'] },
  { id: 2, name: 'Beatriz Almeida', number: 'A1087', areas: ['SOFT', 'QUAL', 'MATH'] },
  { id: 3, name: 'Carlos Silva', number: 'A1113', areas: ['PROG', 'MATH', 'QUAL'] },
  { id: 4, name: 'Inês Ferreira', number: 'A1149', areas: ['WEB', 'SOFT', 'DB'] },
  { id: 5, name: 'João Costa', number: 'A1170', areas: ['DB', 'QUAL', 'SOFT'] },
  { id: 6, name: 'Leonor Santos', number: 'A1205', areas: ['PROG', 'WEB', 'MATH'] },
  { id: 7, name: 'Miguel Rocha', number: 'A1238', areas: ['MATH', 'DB', 'WEB'] },
  { id: 8, name: 'Rita Alves', number: 'A1274', areas: ['QUAL', 'SOFT', 'PROG'] },
]

export const DEMO_CONSTRAINTS: ContextConstraint[] = [
  { id: 1, kind: 'TOGETHER', studentIds: [1, 3] },
]

export const DEMO_FORMATION_GROUPS: FormationGroup[] = [
  { id: 1, number: 1, members: ELIGIBLE_STUDENTS.slice(0, 4) },
  { id: 2, number: 2, members: ELIGIBLE_STUDENTS.slice(4, 8) },
]

export type ContextState = 'DRAFT' | 'READY' | 'PUBLISHED' | 'CLOSED'

export type TeacherContext = {
  id: number
  name: string
  description: string
  state: ContextState
  groupSize: number
  participantIds: number[]
}

export const DEMO_CONTEXTS: TeacherContext[] = [
  { id: 1, name: 'Laboratório de produto', description: 'Equipas para o projeto interdisciplinar.', state: 'READY', groupSize: 4, participantIds: [1, 2, 3, 4, 5, 6, 7, 8] },
  { id: 2, name: 'Projeto de bases de dados', description: 'Modelação e implementação de dados.', state: 'DRAFT', groupSize: 4, participantIds: [1, 3, 5, 7] },
  { id: 3, name: 'Sprint de experiência', description: 'Prototipagem e avaliação de interfaces.', state: 'PUBLISHED', groupSize: 4, participantIds: [2, 4, 6, 8] },
  { id: 4, name: 'Atividade de qualidade', description: 'Revisão e validação de software.', state: 'CLOSED', groupSize: 4, participantIds: [1, 2, 3, 4] },
]

export const DEMO_FORMATIONS = [
  { id: 42, contextId: 1, name: 'Formação 42', generatedAt: '2026-12-09T14:30:00Z' },
  { id: 39, contextId: 3, name: 'Formação 39', generatedAt: '2026-12-08T11:10:00Z' },
]
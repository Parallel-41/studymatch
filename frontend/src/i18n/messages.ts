/**
 * Every text of the interface, in Portuguese (Portugal), in one place (#180, replaces #184).
 * New pages take their texts from here; the v1.0 pages move here when they are restyled.
 * Code, comments and documentation stay in English.
 */
export const messages = {
  app: {
    name: 'StudyMatch',
    skipToContent: 'Saltar para o conteúdo',
  },
  nav: {
    label: 'Navegação principal',
    home: 'Início',
    students: 'Alunos',
    contexts: 'Contextos',
    openMenu: 'Abrir o menu',
    closeMenu: 'Fechar o menu',
  },
  landing: {
    kicker: 'Qualidade de Software · LEI',
    title: 'Grupos de estudo que se completam, e com explicação.',
    subtitle:
      'O StudyMatch calcula o perfil de competências de cada aluno a partir do percurso académico, forma grupos de 4 ou 5 em que os pontos fortes se completam e explica cada colocação.',
    openContexts: 'Formar grupos',
    openStudents: 'Ver alunos',
    stepsLabel: 'Como funciona',
    steps: [
      {
        title: '1 · Perfil',
        text: 'As notas e os ECTS dão um nível por área de competência, com um grau de confiança.',
      },
      {
        title: '2 · Grupos',
        text: 'Os grupos cobrem as seis áreas e ficam equilibrados; o docente pode juntar ou separar alunos.',
      },
      {
        title: '3 · Explicação',
        text: 'Cada grupo e cada aluno trazem o motivo da colocação, para o docente rever e ajustar.',
      },
    ],
  },
  auth: {
    title: 'Entrar',
    subtitle: 'Use o e-mail e a palavra-passe da sua conta StudyMatch.',
    email: 'E-mail',
    password: 'Palavra-passe',
    submit: 'Entrar',
    submitting: 'A entrar…',
    signIn: 'Entrar',
    signOut: 'Sair',
    wrongCredentials: 'E-mail ou palavra-passe incorretos.',
    locked: 'Demasiadas tentativas falhadas: a conta ficou bloqueada. Tente de novo daqui a alguns minutos.',
    unreachable: 'Não foi possível contactar o servidor. Tente de novo.',
    checking: 'A confirmar a sessão…',
    checkFailed: 'Não foi possível confirmar a sessão',
    checkFailedText: 'O servidor não respondeu. Tente de novo dentro de momentos.',
    retry: 'Tentar de novo',
    forbidden: 'Sem acesso',
    forbiddenText: 'A sua conta não tem acesso a esta página.',
    roles: { ADMIN: 'Administrador', TEACHER: 'Docente', STUDENT: 'Aluno' },
  },
  pages: {
    students: { kicker: 'Gestão', title: 'Alunos' },
    contexts: { kicker: 'Formação de grupos', title: 'Contextos de agrupamento' },
  },
  notFound: {
    title: 'Página não encontrada',
    text: 'O endereço não corresponde a nenhuma página do StudyMatch.',
    back: 'Voltar ao início',
  },
} as const

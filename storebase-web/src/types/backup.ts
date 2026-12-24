export type DiaSemana =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY'

export interface ConfiguracaoBackup {
  ligado: boolean
  dias: DiaSemana[]
  /** HH:mm ou HH:mm:ss. */
  hora: string
  /** Vazia: a pasta backups do sistema. */
  pasta: string
  manter: number
}

export interface ExecucaoBackup {
  id: number
  inicio: string
  fim: string
  sucesso: boolean
  automatico: boolean
  arquivo: string | null
  tamanho: number | null
  erro: string | null
  funcionario: string | null
}

export interface SituacaoBackup {
  configuracao: ConfiguracaoBackup
  estado: 'DESLIGADO' | 'EM_DIA' | 'FALHOU' | 'ATRASADO'
  /** O caminho completo no computador do servidor. */
  pasta: string
  ultimoSucesso: string | null
  proximo: string | null
  rodando: boolean
  execucoes: ExecucaoBackup[]
}

export type RecursoApi = 'PRODUTOS' | 'ESTOQUE' | 'CLIENTES' | 'VENDAS' | 'FINANCEIRO'

/** Uma chave da API, sem o segredo. */
export interface ChaveApi {
  id: number
  nome: string
  empresa: string
  prefixo: string
  recursos: RecursoApi[]
  dadosPessoais: boolean
  limiteMinuto: number
  criadaEm: string
  criadaPor: string | null
  canceladaEm: string | null
  ultimoUso: string | null
}

export interface NovaChaveApi {
  nome: string
  recursos: RecursoApi[]
  dadosPessoais: boolean
  limiteMinuto: number
}

export interface AcessoApi {
  id: number
  quando: string
  chave: string
  caminho: string
  status: number
  origem: string | null
}

export type FrequenciaPlanilha = 'MANUAL' | 'HORA' | 'DIA'

export interface OpcoesPlanilha {
  vendas: boolean
  estoque: boolean
  nomes: boolean
  meses: number
  frequencia: FrequenciaPlanilha
  hora: number
}

export interface SituacaoPlanilha extends OpcoesPlanilha {
  /** Há credenciais do Google (as mesmas do quadro de tarefas). */
  configurado: boolean
  clientId: string | null
  /** A conta Google desta empresa foi ligada. */
  ligado: boolean
  endereco: string | null
  ultimoEnvio: string | null
  ultimoErro: string | null
}

export interface SituacaoStripe {
  temChave: boolean
  ligado: boolean
  formaBaixa: string | null
}

export interface CobrancaStripe {
  id: number
  url: string
  descricao: string
  valor: number
  contaReceberId: number | null
  vendaId: number | null
  situacao: 'PENDENTE' | 'PAGA' | 'CANCELADA'
  criadaEm: string
  pagaEm: string | null
  autor: string | null
  aviso: string | null
}

export interface ExecucaoTeste {
  id: number
  inicio: string
  fim: string
  sucesso: boolean
  automatico: boolean
  arquivo: string | null
  backupDe: string | null
  tabelas: number | null
  linhas: number | null
  detalhe: string | null
  funcionario: string | null
}

export interface SituacaoTeste {
  mensal: boolean
  rodando: boolean
  execucoes: ExecucaoTeste[]
}

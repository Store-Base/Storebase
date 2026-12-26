export interface Aviso {
  id: number
  tipo: string
  titulo: string
  texto: string | null
  caminho: string
  criadoEm: string
  lido: boolean
}

export interface RegraDeAviso {
  tipo: string
  titulo: string
  ligado: boolean
  telegram: boolean
  email: boolean
  hora: number
  destinatarios: number[]
  emails: string
}

export interface Pessoa {
  id: number
  nome: string
}

export interface ConfiguracaoAvisos {
  regras: RegraDeAviso[]
  pessoas: Pessoa[]
  telegramLigado: boolean
  emailDisponivel: boolean
}

export interface ResumoDoDia {
  mostrar: boolean
  desligado: boolean
  dia: string
  secoes: { titulo: string; linhas: string[]; caminho: string }[]
}

export type EventoAutomacao =
  | 'ESTOQUE_BAIXO'
  | 'CONTA_PAGAR_VENCENDO'
  | 'CONTA_RECEBER_ATRASADA'
  | 'ORCAMENTO_PARADO'
  | 'OS_ATRASADA'
  | 'ANIVERSARIO'
  | 'VENDA_GRANDE'

export type AcaoAutomacao = 'AVISAR' | 'TAREFA' | 'PEDIDO_COMPRA'

export interface RegraAutomacao {
  id: number
  nome: string
  evento: EventoAutomacao
  acao: AcaoAutomacao
  dias: number
  valor: number
  categoria: string | null
  responsavelId: number | null
  responsavel: string | null
  ligada: boolean
}

export interface PainelAutomacoes {
  regras: RegraAutomacao[]
  eventos: { evento: EventoAutomacao; titulo: string; usaDias: string | null; usaValor: string | null }[]
  modelos: { nome: string; evento: EventoAutomacao; acao: AcaoAutomacao; dias: number; valor: number }[]
  pessoas: Pessoa[]
  categorias: string[]
  registro: { id: number; regra: string; descricao: string; resultado: string; sucesso: boolean; quando: string }[]
}

export type Periodicidade = 'DIARIA' | 'SEMANAL' | 'MENSAL' | 'ANUAL'

export interface TarefaRepetida {
  id: number
  titulo: string
  descricao: string | null
  responsavelId: number | null
  responsavel: string | null
  periodo: Periodicidade
  inicio: string
  fim: string | null
  hora: string | null
  antecedencia: number
  diaUtil: boolean
  ligada: boolean
}

export type Frequencia = 'DIARIO' | 'SEMANAL' | 'MENSAL'

export interface RelatorioAgendado {
  id: number
  nome: string
  relatorio: string
  formato: 'PDF' | 'PLANILHA'
  pasta: string
  frequencia: Frequencia
  dia: number
  hora: number
  nomes: boolean
  ligado: boolean
  ultimoArquivo: string | null
  ultimoErro: string | null
}

export interface PainelRelatorios {
  relatorios: RelatorioAgendado[]
  opcoes: { relatorio: string; titulo: string }[]
  administrador: boolean
}

export interface PastaContador {
  ligado: boolean
  pasta: string
  dia: number
  nomes: boolean
  xml: boolean
  ultimoMes: string | null
  ultimoArquivo: string | null
  ultimoErro: string | null
}

export interface LeituraConsumo {
  id: number
  competencia: string
  valor: number
  consumo: number | null
  contaPagarId: number | null
  vencimento: string | null
  paga: boolean
  cancelada: boolean
  observacao: string | null
  anteriorValor: number | null
  anteriorConsumo: number | null
}

export interface ContaDeConsumo {
  id: number
  nome: string
  unidade: string
  limiteValor: number | null
  limiteConsumo: number | null
  ativa: boolean
  leituras: LeituraConsumo[]
}

export interface NovaLeitura {
  competencia: string
  valor: number | null
  consumo: number | null
  contaPagarId: number | null
  vencimento: string | null
  observacao: string
}

export interface ContaLivre {
  id: number
  descricao: string
  valor: number
  vencimento: string
}

export type TipoMarco = 'VENDAS_VALOR' | 'VENDAS_QUANTIDADE' | 'CLIENTES' | 'DATA'

export interface Marco {
  id: number
  nome: string
  tipo: TipoMarco
  alvo: number | null
  data: string | null
  atingidoEm: string | null
  atual: number | null
}

export interface DataComercial {
  id: number
  nome: string
  regra: 'FIXA' | 'MAES' | 'PAIS' | 'PASCOA' | 'BLACK_FRIDAY'
  dia: number | null
  mes: number | null
  antecedencia: number
  janela: number
  checklist: string | null
  ligada: boolean
  proxima: string
  tarefaId: number | null
  ultima: { dia: string; vendas: number; total: number; vendasAntes: number; totalAntes: number } | null
}

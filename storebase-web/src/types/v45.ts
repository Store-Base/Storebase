export interface MesFechamento {
  /** AAAA-MM. */
  mes: string
  situacao: 'ABERTO' | 'FECHADO' | 'REABERTO'
  fechadoEm: string | null
  fechadoPor: string | null
  reabertoEm: string | null
  reabertoPor: string | null
  motivo: string | null
  vendas: number
  totalVendas: number
}

export interface LinhaFechamento {
  valor: number
  situacao: string
}

export interface DetalheFechamento {
  mes: MesFechamento
  mudancas: { descricao: string; antes: LinhaFechamento | null; depois: LinhaFechamento | null }[]
}

export interface Conversao {
  unidade: string
  fator: number
  fornecedorId: number | null
  fornecedor: string | null
}

export interface Receita {
  id: number
  produtoId: number
  produto: string
  rendimento: number
  perdaPercentual: number
  outrosCustos: number
  observacao: string | null
  itens: { produtoId: number; nome: string; unidade: string; quantidade: number; custo: number; estoque: number }[]
}

export interface ReceitaEntrada {
  produtoId: number
  rendimento: number
  perdaPercentual: number
  outrosCustos: number
  observacao: string | null
  itens: { produtoId: number; quantidade: number }[]
}

export interface Simulacao {
  materiais: {
    produtoId: number
    nome: string
    unidade: string
    necessario: number
    estoque: number
    falta: number
    custo: number
    total: number
    fornecedorId: number | null
  }[]
  quantidadePrevista: number
  custoMateriais: number
  outrosCustos: number
  custoUnitario: number
  custoAtual: number
  precoAtual: number
  precoSugerido: number | null
}

export interface ProducaoFeita {
  id: number
  produto: string
  data: string
  lotes: number
  quantidade: number
  custoMateriais: number
  outrosCustos: number
  custoUnitario: number
  funcionario: string
}

export type Sinal = 'VERDE' | 'AMARELO' | 'VERMELHO'

export interface Saude {
  geral: Sinal
  itens: { nome: string; sinal: Sinal; detalhe: string; caminho: string | null }[]
}

export interface Atualizacao {
  disponivel: boolean
  motivo: string | null
  versaoAtual: string | null
  versaoNova: string | null
  mudancas: number
  novidades: string
  resultado: { situacao: 'ANDANDO' | 'ATUALIZADO' | 'VOLTOU' | 'FALHOU'; mensagem: string; quando: string } | null
}

/** Cada empresa tem os próprios produtos, clientes, estoque, vendas e configurações. */
export interface Empresa {
  id: number
  nome: string
  ativa: boolean
  /** Nulo nas empresas anteriores aos módulos. */
  ramo: Ramo | null
  /** Os ligados nesta empresa. */
  modulos: Modulo[]
}

export type Modulo =
  | 'SERVICOS'
  | 'PRODUCAO'
  | 'RELACIONAMENTO'
  | 'BANCOS'
  | 'FISCAL'
  | 'AVISOS'
  | 'INTEGRACOES'
  | 'FROTA'
  | 'ASSINATURAS'
  | 'ALUGUEIS'
  | 'OFICINA'
  | 'ASSISTENCIA'
  | 'RESTAURANTE'
  | 'PADARIA'
  | 'GRAFICA'
  | 'CONSTRUCAO'
  | 'ACADEMIA'
  | 'SALAO'

export type Ramo = 'LOJA' | 'SERVICOS' | 'FABRICACAO' | 'TUDO' | 'PERSONALIZADO'

export interface ItemTransferencia {
  produtoId: number
  produto: string
  codigo: string
  quantidade: number
}

/** Uma transferência entre empresas, vista por uma delas. */
export interface Transferencia {
  id: number
  /** Data e hora ISO, sem fuso. */
  data: string
  /** Verdadeiro: saiu desta empresa. Falso: chegou nela. */
  enviada: boolean
  outraEmpresa: string
  funcionario: string
  observacao: string | null
  itens: ItemTransferencia[]
}

export interface TransferenciaEntrada {
  destinoId: number
  observacao: string
  itens: {
    produtoId: number
    quantidade: number
    /** O produto da outra empresa. Sem ele, vale o de mesmo código de barras ou a cópia. */
    destinoProdutoId?: number
    cadastrar?: boolean
  }[]
}

export interface ProdutoDoDestino {
  id: number
  nome: string
  codigo: string
}

export interface Correspondencia {
  disponivel: number
  /** Nulo quando a outra empresa não tem produto com o mesmo código de barras. */
  destino: ProdutoDoDestino | null
}

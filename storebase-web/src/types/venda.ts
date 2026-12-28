import type { Cliente } from './cliente'
import type { Funcionario } from './funcionario'
import type { ProdutoDoItem } from './produto'

export interface ItemVenda {
  produto: ProdutoDoItem
  nomeProduto: string | null
  quantidade: number
  precoUnitario: number
  /** Em reais, por unidade. Zero quando o desconto é no total. */
  descontoUnitario: number
  quantidadeDevolvida: number
  valorDevolvido: number
  /** Nulos na venda feita antes da v2.3 ou sem os dados da loja. */
  cfop: string | null
  cst: string | null
  /** Tributos deste item que entraram no total da venda. */
  impostosSomados: number
  /** Sem tirar o desconto do item. */
  subtotal: number
}

export interface Venda {
  dataEntrega?: string | null
  sinal?: PagamentoVenda | null
  enderecoId?: number | null
  id: number
  /** Onde a venda foi feita. */
  /** Nulo na venda avulsa. */
  cliente: Cliente | null
  clienteNome: string
  funcionario: Funcionario
  funcionarioNome: string | null
  itens: ItemVenda[]
  valorTotal: number
  /** Igual a valorTotal. */
  total: number
  desconto: number
  /** Tributos por fora do preço, já dentro do total. */
  impostosSomados: number
  /** Nula em venda convertida de orçamento antes da v1.6. */
  formaPagamento: string | null
  status: string
  cancelada: boolean
  /** Data e hora ISO, sem fuso. Nulos na venda que vale. */
  canceladaEm: string | null
  canceladaPor: string | null
  motivoCancelamento: string | null
  /** AAAA-MM-DD. */
  data: string
  /** Igual a data: a API não devolve a hora. */
  dataHora: string
  parcelas: number
  taxaJuros: number
  /** Sem a parte paga com crédito. */
  valorParcela: number
  /** Parte do total paga com o crédito do cliente. */
  creditoUsado: number
  valorDevolvido: number
  /** O total menos o devolvido. Zero na cancelada. */
  valorLiquido: number
  observacoes: string | null
  /** Só na venda paga em mais de uma forma. */
  pagamentos: PagamentoVenda[]
  /** Dinheiro entregue pelo cliente, quando informado. */
  valorRecebido: number | null
  troco: number | null
}

export interface PagamentoVenda {
  formaPagamento: string
  valor: number
}

export interface FiltroVendas {
  dataInicio?: string
  dataFim?: string
  formaPagamento?: string
}

export interface ListaVendas {
  vendas: Venda[]
  totalVendas: number
  receitaPeriodo: number
}

export interface VendaEntrada {
  /** A venda não finalizada que está sendo concluída: sai da lista junto. */
  esperaId?: number
  /** A venda que se repete de onde o pedido saiu, e a data que a tela mostrava. */
  repeticaoId?: number
  repeticaoData?: string
  /** O cliente vai levar depois, em partes. */
  retiradaPosterior?: boolean
  /** Opcionais, no próprio pedido. */
  dataEntrega?: string
  sinal?: PagamentoVenda
  /** Sem ele, o endereço principal do cliente. */
  enderecoId?: number
  /** Sem cliente, a venda é avulsa. */
  clienteId?: number | null
  formaPagamento: string
  /** Total, em reais. Com o desconto por item, é a soma dos itens. */
  desconto?: number
  parcelas?: number
  taxaJuros?: number
  /** Quando cobre a venda inteira, o servidor ignora a forma de pagamento. */
  creditoUsado?: number
  observacoes?: string | null
  /** O tipo no plano de contas; sem ele, o automático. */
  planoContaId?: number | null
  /** Com duas ou mais, a venda é à vista e cada parte entra na sua forma. */
  pagamentos?: PagamentoVenda[]
  /** Maquininha e bandeira de cada forma no cartão. */
  cartoes?: { formaPagamento: string; operadoraId: number; bandeira: string | null }[]
  valorRecebido?: number
  /** A senha do gerente para o desconto acima do limite. */
  autorizacaoId?: number
  /** O que a tela mostrou. Se o cálculo do servidor for outro, ele recusa a venda. */
  impostosSomados?: number
  /** Verdadeiro grava os tributos com o município do cliente como destino; falso, com o da loja. */
  entrega?: boolean
  /** O preço não vai: o servidor usa o preço cadastrado. */
  itens: {
    produtoId: number
    quantidade: number
    descontoUnitario?: number
    /** Sem o código, vale o do cadastro do produto. */
    cfop?: string | null
    cst?: string | null
  }[]
}

export interface Comprovante {
  numeroVenda: number
  data: string
  nomeCliente: string
  nomeFuncionario: string
  itens: ItemVenda[]
  desconto: number
  valorTotal: number
  formaPagamento: string | null
}

/** Resposta da criação de venda e de orçamento. */
export interface RegistroCriado {
  id: number
  total: number
}

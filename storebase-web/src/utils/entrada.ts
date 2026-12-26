import type { EntradaNotaPedido, ItemNotaLida, PedidoCompra, TributosDaEntrada } from '../types'
import { formatarQuantidade, lerQuantidade, quantidadeValida } from './quantidade'

/** Item da nota enquanto a pessoa confere. Os números ficam como texto durante a digitação. */
export interface ItemEntrada {
  chave: string
  descricao: string | null
  codigoFornecedor: string | null
  /** Como veio na nota, "10 CX". Nulo no item digitado. */
  naNota: string | null
  quantidade: string
  valorTotal: string
  /** O produto da loja. Nulo quando vai ser cadastrado ou ainda não foi escolhido. */
  produto: { id: number; nome: string; codigo: string } | null
  novo: ProdutoDigitado | null
  /** Impostos que vieram no XML; a devolução ao fornecedor os repete. */
  tributos?: TributosDaEntrada | null
  /** Unidade e quantidade como na nota; o fator é quantas unidades do estoque vale cada uma. */
  unidadeNota?: string | null
  quantidadeNota?: number
  fator?: string
  lembrar?: boolean
  /** Preço de venda a aplicar ao produto junto com a entrada. */
  novoPreco?: number | null
}

/** Muda a conversão e refaz a quantidade; com casas demais, fica em branco. */
export function converter(item: ItemEntrada, parte: Partial<ItemEntrada>): ItemEntrada {
  const novo = { ...item, ...parte }
  if (!novo.fator || !novo.quantidadeNota) return novo
  const unidades = Math.round(novo.quantidadeNota * Number(novo.fator) * 10000) / 10000
  return { ...novo, quantidade: lerQuantidade(unidades) > 0 ? formatarQuantidade(unidades) : '' }
}

export interface ProdutoDigitado {
  nome: string
  codigo: string
  categoria: string
  precoVenda: string
  codigoBarras: string
  ncm: string
  cest: string
  origem: number
  unidadeTributavel: string
}

export function produtoVazio(): ProdutoDigitado {
  return {
    nome: '',
    codigo: '',
    categoria: '',
    precoVenda: '',
    codigoBarras: '',
    ncm: '',
    cest: '',
    origem: 0,
    unidadeTributavel: 'UN',
  }
}

/** O produto que a loja não tem já vem com o cadastro preenchido com os dados da nota. */
export function itemDaNota(item: ItemNotaLida, indice: number): ItemEntrada {
  const quantidade = item.quantidade.toLocaleString('pt-BR', { maximumFractionDigits: 4 })
  return {
    chave: `nota-${indice}`,
    descricao: item.descricao,
    codigoFornecedor: item.codigoFornecedor,
    naNota: `${quantidade} ${item.unidade ?? ''}`.trim(),
    unidadeNota: item.unidade?.trim().toUpperCase().slice(0, 6) || null,
    quantidadeNota: item.quantidade,
    // Com mais de 3 casas na nota, a pessoa decide como entra.
    quantidade: lerQuantidade(item.quantidade) > 0 ? formatarQuantidade(item.quantidade) : '',
    valorTotal: item.valorTotal.toFixed(2),
    produto: item.produto,
    tributos: item.tributos,
    novo: item.produto
      ? null
      : {
          nome: item.descricao ?? '',
          codigo: (item.codigoFornecedor ?? '').slice(0, 50),
          categoria: '',
          precoVenda: '',
          codigoBarras: item.codigoBarras ?? '',
          ncm: item.ncm ?? '',
          cest: item.cest ?? '',
          origem: item.origem,
          unidadeTributavel: (item.unidade ?? 'UN').slice(0, 6),
        },
  }
}

/** O item pedido, para conferir com a nota que chegou. Sem custo combinado, o valor fica em branco. */
export function itemDoPedido(item: PedidoCompra['itens'][number], indice: number): ItemEntrada {
  const valor = item.quantidade * item.custoUnitario
  return {
    chave: `pedido-${indice}`,
    descricao: null,
    codigoFornecedor: null,
    naNota: null,
    quantidade: formatarQuantidade(item.quantidade),
    valorTotal: valor > 0 ? valor.toFixed(2) : '',
    produto: { id: item.produtoId, nome: item.nome, codigo: item.codigo },
    novo: null,
  }
}

export function custoUnitario({ quantidade, valorTotal }: ItemEntrada): number {
  const unidades = lerQuantidade(quantidade)
  return unidades > 0 ? Math.round((Number(valorTotal) / unidades) * 100) / 100 : 0
}

/** Preço para a margem pedida, calculada sobre o preço de venda, como no cadastro do produto. */
export function precoComMargem(custo: number, margem: number): number {
  return Math.round((custo / (1 - margem / 100)) * 100) / 100
}

export interface ErrosItem {
  quantidade?: string
  valorTotal?: string
  produto?: string
  nome?: string
  codigo?: string
  precoVenda?: string
}

export function errosDoItem(item: ItemEntrada): ErrosItem {
  const erros: ErrosItem = {}
  if (!quantidadeValida(item.quantidade)) {
    erros.quantidade = 'Informe uma quantidade maior que zero, com até 3 casas.'
  }
  if (item.valorTotal === '' || Number(item.valorTotal) < 0) erros.valorTotal = 'Informe o valor.'
  if (!item.produto && !item.novo) erros.produto = 'Escolha o produto ou cadastre um novo.'
  if (item.novo) {
    if (!item.novo.nome.trim()) erros.nome = 'Informe o nome.'
    if (!item.novo.codigo.trim()) erros.codigo = 'Informe a referência.'
    if (!(Number(item.novo.precoVenda) > 0)) erros.precoVenda = 'Informe um preço maior que zero.'
  }
  return erros
}

export function itemParaGravar(item: ItemEntrada): EntradaNotaPedido['itens'][number] {
  const { novo } = item
  return {
    produtoId: novo ? null : (item.produto?.id ?? null),
    novoProduto: novo && {
      ...novo,
      nome: novo.nome.trim(),
      codigo: novo.codigo.trim(),
      precoVenda: Number(novo.precoVenda),
    },
    codigoFornecedor: item.codigoFornecedor,
    descricao: item.descricao,
    quantidade: lerQuantidade(item.quantidade),
    valorTotal: Number(item.valorTotal),
    tributos: item.tributos ?? null,
    compra:
      item.unidadeNota && item.fator && item.quantidadeNota
        ? {
            unidade: item.unidadeNota,
            quantidade: item.quantidadeNota,
            fator: Number(item.fator),
            lembrar: item.lembrar ?? false,
          }
        : null,
    novoPreco: novo ? null : (item.novoPreco ?? null),
  }
}

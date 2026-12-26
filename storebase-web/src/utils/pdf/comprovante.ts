import type { TextosDocumento, TributosVenda, Venda } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarNcm, textoCodigos, totaisPorTributo } from '../fiscal'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../formatadores'
import { linhasDepoisDoTotal, linhasDoPagamento, resumoDaVenda, totalDoItem } from '../pagamento'
import type { Conteudo } from './modelo'

/** O bloco fiscal só sai quando a venda tem tributo gravado. */
export function conteudoDaVenda(
  venda: Venda,
  { itens, totais }: TributosVenda,
  nomePagamento: string,
  textos: TextosDocumento,
): Conteudo {
  const resumo = resumoDaVenda(venda)
  const porTributo = totais ? totaisPorTributo(itens) : null
  return {
    titulo: 'Comprovante do pedido de venda',
    numero: formatarCodigo(venda.id),
    textos,
    alerta: venda.cancelada ? 'PEDIDO DE VENDA CANCELADO' : undefined,
    dados: [
      { chave: 'DATA', nome: 'Data', valor: formatarData(venda.data) },
      { chave: 'CLIENTE', nome: 'Cliente', valor: venda.clienteNome },
      ...(venda.cliente
        ? [
            {
              chave: 'DOCUMENTO',
              nome: 'CPF ou CNPJ',
              valor: formatarDocumento(venda.cliente.cpf),
            },
          ]
        : []),
      { chave: 'ATENDIMENTO', nome: 'Atendimento', valor: venda.funcionarioNome ?? '' },
      { chave: 'PAGAMENTO', nome: 'Pagamento', valor: nomePagamento },
      ...(venda.canceladaEm
        ? [
            {
              nome: 'Cancelada',
              valor: `${formatarDataHora(venda.canceladaEm)}, por ${venda.canceladaPor}. Motivo: ${venda.motivoCancelamento}`,
            },
          ]
        : []),
    ],
    itens: venda.itens.map((item) => {
      const fiscal = itens.find(({ produtoId }) => produtoId === item.produto.id)
      return {
        nome: item.nomeProduto ?? '',
        quantidade: item.quantidade,
        preco: item.precoUnitario,
        descontoUnitario: resumo.porItem ? item.descontoUnitario : 0,
        total: totalDoItem(item),
        ncm: totais && fiscal?.ncm ? formatarNcm(fiscal.ncm) : undefined,
        cClassTrib: totais ? (fiscal?.cClassTrib ?? undefined) : undefined,
        codigos: item.cfop ? textoCodigos(item) : undefined,
      }
    }),
    totais: [
      ...linhasDoPagamento(resumo).map(({ nome, valor }) => ({ nome, valor })),
      { nome: 'Total', valor: formatarMoeda(resumo.total), destaque: true },
      ...linhasDepoisDoTotal(resumo).map(({ nome, valor }) => ({ nome, valor })),
      ...(resumo.parcelas > 1
        ? [{ nome: 'Parcelas', valor: `${resumo.parcelas}x de ${formatarMoeda(resumo.valorParcela)}` }]
        : []),
      ...(venda.valorRecebido !== null && venda.troco !== null
        ? [
            { nome: 'Recebido em dinheiro', valor: formatarMoeda(venda.valorRecebido) },
            { nome: 'Troco', valor: formatarMoeda(venda.troco) },
          ]
        : []),
    ],
    tributos: porTributo
      ? [
          ...porTributo.somam.map(({ nome, valor }) => ({
            nome,
            situacao: 'Somado',
            valor: formatarMoeda(valor),
          })),
          ...porTributo.naoSomam.map(({ nome, valor }) => ({
            nome,
            situacao: nome === 'ICMS' ? 'Já está no preço' : 'Não somado',
            valor: formatarMoeda(valor),
          })),
        ]
      : undefined,
    observacoes: venda.observacoes ?? undefined,
    aviso: 'Documento sem valor fiscal.',
  }
}

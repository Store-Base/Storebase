import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { TributosVenda, Venda } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarNcm, textoCodigos, totaisPorTributo } from '../fiscal'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../formatadores'
import { linhasDepoisDoTotal, linhasDoPagamento, resumoDaVenda, totalDoItem } from '../pagamento'
import { AZUL, CINZA, fimDaTabela, MARGEM, VERMELHO } from './comum'

/** O bloco fiscal só sai quando a venda tem tributo gravado. */
export function gerarComprovante(
  venda: Venda,
  { itens, totais }: TributosVenda,
  nomePagamento: string,
): jsPDF {
  const doc = new jsPDF()
  const direita = doc.internal.pageSize.getWidth() - MARGEM
  const margin = { left: MARGEM, right: MARGEM, bottom: 20 }
  const codigo = formatarCodigo(venda.id)
  const resumo = resumoDaVenda(venda)
  const comCodigos = venda.itens.some((item) => item.cfop)
  doc.setProperties({ title: `Comprovante da venda ${codigo}` })

  doc.setFont('helvetica', 'bold').setFontSize(20).setTextColor(AZUL).text('StoreBase', MARGEM, 22)
  doc.setFontSize(12).text(`Comprovante da venda ${codigo}`, direita, 22, { align: 'right' })
  doc.setDrawColor(AZUL).line(MARGEM, 26, direita, 26)

  if (venda.cancelada) {
    doc.setTextColor(VERMELHO).setFontSize(12).text('VENDA CANCELADA', direita, 34, { align: 'right' })
  }

  autoTable(doc, {
    startY: 30,
    margin,
    theme: 'plain',
    styles: { cellPadding: 1 },
    columnStyles: { 0: { textColor: CINZA, cellWidth: 30 } },
    body: [
      ['Data', formatarData(venda.data)],
      ['Cliente', venda.clienteNome],
      ...(venda.cliente ? [['CPF ou CNPJ', formatarDocumento(venda.cliente.cpf)]] : []),
      ['Atendimento', venda.funcionarioNome ?? ''],
      ['Pagamento', nomePagamento],
      ...(venda.canceladaEm
        ? [
            [
              'Cancelada',
              `${formatarDataHora(venda.canceladaEm)}, por ${venda.canceladaPor}. Motivo: ${venda.motivoCancelamento}`,
            ],
          ]
        : []),
    ],
  })

  autoTable(doc, {
    startY: fimDaTabela(doc) + 5,
    margin,
    headStyles: { fillColor: AZUL },
    head: [
      [
        'Produto',
        ...(totais ? ['NCM', 'cClassTrib'] : []),
        ...(comCodigos ? ['CFOP / CST'] : []),
        ...['Quantidade', 'Preço', ...(resumo.porItem ? ['Desc. por un.'] : []), 'Total'].map(aDireita),
      ],
    ],
    body: venda.itens.map((item) => {
      const fiscal = itens.find(({ produtoId }) => produtoId === item.produto.id)
      return [
        item.nomeProduto ?? '',
        ...(totais
          ? [fiscal?.ncm ? formatarNcm(fiscal.ncm) : '-', fiscal?.cClassTrib ?? '-']
          : []),
        ...(comCodigos ? [textoCodigos(item)] : []),
        ...[
          String(item.quantidade),
          formatarMoeda(item.precoUnitario),
          ...(resumo.porItem ? [formatarMoeda(item.descontoUnitario)] : []),
          formatarMoeda(totalDoItem(item)),
        ].map(aDireita),
      ]
    }),
  })

  autoTable(doc, {
    startY: fimDaTabela(doc) + 4,
    margin: { ...margin, left: direita - 90 },
    // Os totais não se separam entre duas páginas.
    pageBreak: 'avoid',
    theme: 'plain',
    styles: { cellPadding: 1 },
    columnStyles: { 1: { halign: 'right' } },
    body: [
      ...linhasDoPagamento(resumo).map(({ nome, valor }) => [nome, valor]),
      ['Total', formatarMoeda(resumo.total)].map((content) => ({
        content,
        styles: { fontStyle: 'bold' as const, fontSize: 13, textColor: AZUL },
      })),
      ...linhasDepoisDoTotal(resumo).map(({ nome, valor }) => [nome, valor]),
      ...(resumo.parcelas > 1
        ? [['Parcelas', `${resumo.parcelas}x de ${formatarMoeda(resumo.valorParcela)}`]]
        : []),
    ],
  })

  if (totais) {
    const { somam, naoSomam } = totaisPorTributo(itens)
    autoTable(doc, {
      startY: fimDaTabela(doc) + 6,
      margin,
      pageBreak: 'avoid',
      theme: 'grid',
      headStyles: { fillColor: AZUL },
      head: [['Tributo', 'No total da venda', aDireita('Valor')]],
      body: [
        ...somam.map(({ nome, valor }) => [nome, 'Somado', aDireita(formatarMoeda(valor))]),
        ...naoSomam.map(({ nome, valor }) => [
          nome,
          nome === 'ICMS' ? 'Já está no preço' : 'Não somado',
          aDireita(formatarMoeda(valor)),
        ]),
        [
          {
            content:
              'Tributos calculados pela matriz tributária da loja no momento da venda. ' +
              'Este documento não é nota fiscal.',
            colSpan: 3,
            styles: { textColor: CINZA, fontSize: 9 },
          },
        ],
      ],
    })
  }

  if (venda.observacoes) {
    autoTable(doc, {
      startY: fimDaTabela(doc) + 6,
      margin,
      theme: 'plain',
      styles: { cellPadding: 1 },
      headStyles: { textColor: CINZA },
      head: [['Observações']],
      body: [[venda.observacoes]],
    })
  }

  const rodape = doc.internal.pageSize.getHeight() - 10
  const paginas = doc.getNumberOfPages()
  doc.setFont('helvetica', 'normal').setFontSize(9).setTextColor(CINZA)
  for (let pagina = 1; pagina <= paginas; pagina++) {
    doc.setPage(pagina)
    doc.text('Documento sem valor fiscal.', MARGEM, rodape)
    doc.text(`Página ${pagina} de ${paginas}`, direita, rodape, { align: 'right' })
  }
  return doc
}

function aDireita(content: string) {
  return { content, styles: { halign: 'right' as const } }
}

export function baixarComprovante(
  venda: Venda,
  tributos: TributosVenda,
  nomePagamento: string,
): void {
  gerarComprovante(venda, tributos, nomePagamento).save(`comprovante-${formatarCodigo(venda.id)}.pdf`)
}

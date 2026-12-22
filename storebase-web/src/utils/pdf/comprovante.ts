import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { TributosVenda, Venda } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarNcm } from '../fiscal'
import { formatarCodigo, formatarData, formatarMoeda } from '../formatadores'
import { linhasDoPagamento, NOME_FORMA_PAGAMENTO, resumoDaVenda } from '../pagamento'

const MARGEM = 15
const AZUL = '#1e3a5f'
const CINZA = '#56606b'

/** Onde a última tabela terminou. O tipo do jsPDF não traz o que o autoTable acrescenta. */
function fimDaTabela(doc: jsPDF): number {
  return (doc as jsPDF & { lastAutoTable: { finalY: number } }).lastAutoTable.finalY
}

/** O bloco fiscal só sai quando a venda tem tributo gravado. */
export function gerarComprovante(venda: Venda, { itens, totais }: TributosVenda): jsPDF {
  const doc = new jsPDF()
  const direita = doc.internal.pageSize.getWidth() - MARGEM
  const margin = { left: MARGEM, right: MARGEM, bottom: 20 }
  const codigo = formatarCodigo(venda.id)
  const resumo = resumoDaVenda(venda)
  doc.setProperties({ title: `Comprovante da venda ${codigo}` })

  doc.setFont('helvetica', 'bold').setFontSize(20).setTextColor(AZUL).text('StoreBase', MARGEM, 22)
  doc.setFontSize(12).text(`Comprovante da venda ${codigo}`, direita, 22, { align: 'right' })
  doc.setDrawColor(AZUL).line(MARGEM, 26, direita, 26)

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
      [
        'Pagamento',
        venda.formaPagamento ? NOME_FORMA_PAGAMENTO[venda.formaPagamento] : 'Não informado',
      ],
    ],
  })

  autoTable(doc, {
    startY: fimDaTabela(doc) + 5,
    margin,
    headStyles: { fillColor: AZUL },
    head: [
      [
        'Produto',
        ...(totais ? ['NCM', 'CST', 'cClassTrib'] : []),
        ...['Quantidade', 'Preço', 'Total'].map(aDireita),
      ],
    ],
    body: venda.itens.map((item) => {
      const fiscal = itens.find(({ produtoId }) => produtoId === item.produto.id)
      return [
        item.nomeProduto ?? '',
        ...(totais
          ? [
              fiscal?.ncm ? formatarNcm(fiscal.ncm) : '-',
              fiscal?.cstIbsCbs ?? '-',
              fiscal?.cClassTrib ?? '-',
            ]
          : []),
        ...[
          String(item.quantidade),
          formatarMoeda(item.precoUnitario),
          formatarMoeda(item.subtotal),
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
      ...(resumo.parcelas > 1
        ? [['Parcelas', `${resumo.parcelas}x de ${formatarMoeda(resumo.valorParcela)}`]]
        : []),
    ],
  })

  if (totais) {
    autoTable(doc, {
      startY: fimDaTabela(doc) + 6,
      margin,
      pageBreak: 'avoid',
      theme: 'grid',
      headStyles: { fillColor: AZUL },
      head: [['Total CBS', 'Total IBS (UF + município)', 'Total IS', 'Total dos tributos'].map(aDireita)],
      body: [
        [
          totais.valorCbs,
          totais.valorIbsUf + totais.valorIbsMun,
          totais.valorIs,
          totais.totalReforma,
        ].map((valor) => aDireita(formatarMoeda(valor))),
        [
          {
            content:
              'Tributos calculados pela matriz tributária da loja no momento da venda e não somados ' +
              'ao total cobrado. Este documento não é nota fiscal.',
            colSpan: 4,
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

export function baixarComprovante(venda: Venda, tributos: TributosVenda): void {
  gerarComprovante(venda, tributos).save(`comprovante-${formatarCodigo(venda.id)}.pdf`)
}

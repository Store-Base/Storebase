import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { Venda } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarCodigo, formatarData, formatarMoeda } from '../formatadores'
import { linhasDoPagamento, NOME_FORMA_PAGAMENTO, resumoDaVenda } from '../pagamento'

const MARGEM = 15
const AZUL = '#1e3a5f'
const CINZA = '#56606b'

/** Onde a última tabela terminou. O tipo do jsPDF não traz o que o autoTable acrescenta. */
function fimDaTabela(doc: jsPDF): number {
  return (doc as jsPDF & { lastAutoTable: { finalY: number } }).lastAutoTable.finalY
}

export function gerarComprovante(venda: Venda): jsPDF {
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
    columnStyles: { 1: { halign: 'right' }, 2: { halign: 'right' }, 3: { halign: 'right' } },
    head: [
      ['Produto', ...['Quantidade', 'Preço', 'Total'].map(aDireita)],
    ],
    body: venda.itens.map((item) => [
      item.nomeProduto ?? '',
      item.quantidade,
      formatarMoeda(item.precoUnitario),
      formatarMoeda(item.subtotal),
    ]),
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

export function baixarComprovante(venda: Venda): void {
  gerarComprovante(venda).save(`comprovante-${formatarCodigo(venda.id)}.pdf`)
}

import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { Devolucao } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../formatadores'
import { AZUL, CINZA, fimDaTabela, MARGEM } from './comum'

/** Uma página, com lugar para o cliente assinar. */
export function gerarComprovanteDevolucao(devolucao: Devolucao): jsPDF {
  const doc = new jsPDF()
  const direita = doc.internal.pageSize.getWidth() - MARGEM
  const margin = { left: MARGEM, right: MARGEM, bottom: 20 }
  const codigo = formatarCodigo(devolucao.id)
  doc.setProperties({ title: `Comprovante da devolução ${codigo}` })

  doc.setFont('helvetica', 'bold').setFontSize(20).setTextColor(AZUL).text('StoreBase', MARGEM, 22)
  doc.setFontSize(12).text(`Comprovante da devolução ${codigo}`, direita, 22, { align: 'right' })
  doc.setDrawColor(AZUL).line(MARGEM, 26, direita, 26)

  autoTable(doc, {
    startY: 30,
    margin,
    theme: 'plain',
    styles: { cellPadding: 1 },
    columnStyles: { 0: { textColor: CINZA, cellWidth: 30 } },
    body: [
      ['Data', formatarDataHora(devolucao.data)],
      ['Venda', formatarCodigo(devolucao.vendaId)],
      ['Cliente', devolucao.cliente ?? 'Avulso'],
      ...(devolucao.documento ? [['CPF ou CNPJ', formatarDocumento(devolucao.documento)]] : []),
      ['Atendimento', devolucao.funcionario],
      ...(devolucao.motivo ? [['Motivo', devolucao.motivo]] : []),
    ],
  })

  autoTable(doc, {
    startY: fimDaTabela(doc) + 5,
    margin,
    headStyles: { fillColor: AZUL },
    head: [['Produto', 'Referência', aDireita('Quantidade'), aDireita('Valor')]],
    body: devolucao.itens.map((item) => [
      item.nome,
      item.codigo,
      aDireita(String(item.quantidade)),
      aDireita(formatarMoeda(item.valor)),
    ]),
  })

  autoTable(doc, {
    startY: fimDaTabela(doc) + 4,
    margin: { ...margin, left: direita - 90 },
    pageBreak: 'avoid',
    theme: 'plain',
    styles: { cellPadding: 1 },
    columnStyles: { 1: { halign: 'right' } },
    body: [
      ...(devolucao.valorAbatido > 0
        ? [['Abatido do que devia', formatarMoeda(devolucao.valorAbatido)]]
        : []),
      ['Devolvido em dinheiro', formatarMoeda(devolucao.valorDinheiro)],
      ['Virou crédito na loja', formatarMoeda(devolucao.valorCredito)],
      ['Total devolvido', formatarMoeda(devolucao.valorTotal)].map((content) => ({
        content,
        styles: { fontStyle: 'bold' as const, fontSize: 13, textColor: AZUL },
      })),
    ],
  })

  // A assinatura não se separa da linha dela.
  autoTable(doc, {
    startY: fimDaTabela(doc) + 25,
    margin: { ...margin, left: MARGEM, right: direita - 90 },
    pageBreak: 'avoid',
    theme: 'plain',
    styles: { textColor: CINZA, halign: 'center', lineColor: CINZA, lineWidth: { top: 0.2 } },
    body: [['Assinatura do cliente']],
  })

  const rodape = doc.internal.pageSize.getHeight() - 10
  doc.setFont('helvetica', 'normal').setFontSize(9).setTextColor(CINZA)
  doc.text('Documento sem valor fiscal.', MARGEM, rodape)
  return doc
}

function aDireita(content: string) {
  return { content, styles: { halign: 'right' as const } }
}

export function baixarComprovanteDevolucao(devolucao: Devolucao): void {
  gerarComprovanteDevolucao(devolucao).save(`devolucao-${formatarCodigo(devolucao.id)}.pdf`)
}

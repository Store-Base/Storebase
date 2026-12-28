import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { NotaServico } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarDataHora, formatarMoeda } from '../formatadores'
import { fimDaTabela, VERMELHO } from './comum'

/** O documento da NFS-e simulada, em A4. Não segue o leiaute oficial do DANFSe. */
export function gerarDanfse(nota: NotaServico): jsPDF {
  const doc = new jsPDF()
  const largura = doc.internal.pageSize.getWidth()
  doc.setFont('helvetica', 'bold').setFontSize(14)
  doc.text(`NFS-e ${nota.numero}, série ${nota.serie}`, 15, 20)
  doc.setTextColor(VERMELHO).text('SEM VALOR FISCAL', largura - 15, 20, { align: 'right' })
  if (nota.canceladaEm) doc.text('CANCELADA', largura - 15, 27, { align: 'right' })
  doc.setTextColor('#000000').setFont('helvetica', 'normal').setFontSize(9)
  doc.text('Simulação: não enviada à prefeitura nem ao ambiente nacional.', 15, 27)

  autoTable(doc, {
    startY: 33,
    theme: 'plain',
    styles: { fontSize: 9, cellPadding: 1 },
    columnStyles: { 0: { fontStyle: 'bold', cellWidth: 40 } },
    body: [
      ['Emitida em', formatarDataHora(nota.emitidaEm)],
      ['Chave', nota.chave],
      ['Tomador', nota.cliente],
      ['CPF ou CNPJ', nota.documento ? formatarDocumento(nota.documento) : 'Não informado'],
      ['Código do serviço', nota.codigo],
      ['Serviço', nota.descricao],
    ],
  })
  autoTable(doc, {
    startY: fimDaTabela(doc) + 4,
    head: [['Valor do serviço', 'Alíquota do ISS', 'ISS']],
    body: [[formatarMoeda(nota.valor), `${nota.aliquotaIss}%`, formatarMoeda(nota.valorIss)]],
  })
  if (nota.liquido < nota.valor) {
    const { irrf, csll, pis, cofins, inss, iss } = nota.retido
    autoTable(doc, {
      startY: fimDaTabela(doc) + 4,
      head: [['IRRF retido', 'CSLL', 'PIS', 'Cofins', 'INSS', 'ISS', 'Líquido a pagar']],
      body: [[irrf, csll, pis, cofins, inss, iss, nota.liquido].map(formatarMoeda)],
    })
  }
  doc.setProperties({ title: `NFS-e ${nota.numero}` })
  return doc
}

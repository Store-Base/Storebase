import JsBarcode from 'jsbarcode'
import { jsPDF } from 'jspdf'
import type { Boleto } from '../../types/cobranca'
import { formatarData, formatarMoeda } from '../formatadores'
import { AZUL, CINZA, MARGEM, VERMELHO } from './comum'

const AVISO = 'SIMULAÇÃO, NÃO PAGAR'
const LARGURA = 210 - 2 * MARGEM
const porcento = (valor: number) => `${valor.toLocaleString('pt-BR')}%`

export interface Beneficiario {
  nome: string
  cnpj: string | null
}

/** As barras do Intercalado 2 de 5, um 1 por módulo preto. */
function barras(valor: string): string {
  const saida: { encodings?: { data: string }[] } = {}
  JsBarcode(saida, valor, { format: 'ITF' })
  return (saida.encodings ?? []).map(({ data }) => data).join('')
}

function campo(doc: jsPDF, rotulo: string, valor: string, x: number, y: number, largura: number) {
  doc.setDrawColor(160).rect(x, y, largura, 11)
  doc.setFont('helvetica', 'normal').setFontSize(7).setTextColor(CINZA)
  doc.text(rotulo, x + 1.5, y + 3.5)
  doc.setFontSize(10).setTextColor('#000000')
  doc.text(doc.splitTextToSize(valor, largura - 3)[0] ?? '', x + 1.5, y + 8.5)
}

function desenhar(doc: jsPDF, boleto: Boleto, beneficiario: Beneficiario) {
  let y = 20
  doc.setFont('helvetica', 'bold').setFontSize(13).setTextColor(AZUL)
  doc.text('Banco Simulado StoreBase | 000', MARGEM, y)
  doc.setFontSize(12).setTextColor(VERMELHO)
  doc.text(AVISO, MARGEM + LARGURA, y, { align: 'right' })
  y += 6
  doc.setFont('courier', 'bold').setFontSize(9).setTextColor('#000000')
  doc.text(boleto.linhaDigitavel, MARGEM, y)
  y += 4

  const metade = LARGURA / 2
  const quarto = LARGURA / 4
  campo(doc, 'Beneficiário', beneficiario.nome, MARGEM, y, metade + quarto)
  campo(doc, 'CNPJ', beneficiario.cnpj ?? '', MARGEM + metade + quarto, y, quarto)
  y += 11
  campo(doc, 'Emissão', formatarData(boleto.emitidoEm), MARGEM, y, quarto)
  campo(doc, 'Nosso número', String(boleto.nossoNumero).padStart(11, '0'), MARGEM + quarto, y, quarto)
  campo(doc, 'Vencimento', formatarData(boleto.vencimento), MARGEM + metade, y, quarto)
  campo(doc, 'Valor do documento', formatarMoeda(boleto.valor), MARGEM + metade + quarto, y, quarto)
  y += 11
  campo(
    doc,
    'Pagador',
    [boleto.cliente, boleto.documento].filter(Boolean).join(' - '),
    MARGEM,
    y,
    LARGURA,
  )
  y += 11
  campo(doc, 'Endereço', boleto.endereco ?? '', MARGEM, y, LARGURA)
  y += 11
  campo(doc, 'Referente a', boleto.descricao, MARGEM, y, LARGURA)
  y += 17

  const instrucoes = [
    boleto.multa > 0 ? `Depois do vencimento, multa de ${porcento(boleto.multa)}.` : '',
    boleto.jurosMes > 0 ? `Juros de ${porcento(boleto.jurosMes)} ao mês, contados por dia de atraso.` : '',
    boleto.descontoAte
      ? `Desconto de ${porcento(boleto.desconto)} para pagamento até ${formatarData(boleto.descontoAte)}.`
      : '',
    boleto.instrucoes ?? '',
  ].filter(Boolean)
  doc.setFont('helvetica', 'normal').setFontSize(7).setTextColor(CINZA)
  doc.text('Instruções', MARGEM, y)
  doc.setFontSize(9).setTextColor('#000000')
  const linhas = doc.splitTextToSize(instrucoes.join('\n') || 'Sem instruções.', LARGURA) as string[]
  doc.text(linhas, MARGEM, y + 5)
  y += 10 + linhas.length * 4

  const modulos = barras(boleto.codigoBarras)
  const modulo = Math.min(103 / Math.max(modulos.length, 1), 0.3)
  doc.setFillColor(0, 0, 0)
  for (let i = 0; i < modulos.length; i++) {
    if (modulos[i] === '1') doc.rect(MARGEM + i * modulo, y, modulo, 13, 'F')
  }
  y += 19
  doc.setFontSize(8).setTextColor(VERMELHO)
  doc.text(
    'Documento de demonstração, sem valor de cobrança. O código de barras é inválido de propósito.',
    MARGEM,
    y,
  )

  // Por cima de tudo, para sobreviver a um recorte do papel.
  doc.saveGraphicsState()
  doc.setGState(doc.GState({ opacity: 0.16 }))
  doc.setFont('helvetica', 'bold').setFontSize(42).setTextColor(VERMELHO)
  doc.text(AVISO, 42, y - 8, { angle: 27 })
  doc.restoreGraphicsState()
}

/** Um boleto por página. */
export async function pdfDosBoletos(boletos: Boleto[], beneficiario: Beneficiario): Promise<jsPDF> {
  const doc = new jsPDF()
  boletos.forEach((boleto, i) => {
    if (i > 0) doc.addPage()
    desenhar(doc, boleto, beneficiario)
  })
  return doc
}

import { formatarQuantidade } from '../quantidade'
import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import QRCode from 'qrcode'
import type { Nfce, Papel } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarDataHora, formatarMoeda } from '../formatadores'
import { fimDaTabela, VERMELHO } from './comum'

const LADO_QR = 36

/** O DANFE NFC-e em bobina de 80 ou 58 mm. Sai com a altura que o conteúdo pede. */
export function gerarDanfe(nfce: Nfce, papel: Papel = 'BOBINA_80'): jsPDF {
  const largura = papel === 'BOBINA_58' ? 58 : 80
  const altura = desenharCupom(new jsPDF({ unit: 'mm', format: [largura, 2000] }), nfce)
  const doc = new jsPDF({ unit: 'mm', format: [largura, Math.max(altura + 4, largura + 1)] })
  desenharCupom(doc, nfce)
  doc.setProperties({ title: `DANFE NFC-e ${nfce.numero}` })
  return doc
}

/** Desenha o cupom na página atual e devolve onde terminou. */
export function desenharCupom(doc: jsPDF, nfce: Nfce): number {
  const { cupom } = nfce
  // Largura e margem, em milímetros.
  const LARGURA = doc.internal.pageSize.getWidth()
  const estreita = LARGURA < 70
  const BORDA = estreita ? 2.5 : 4
  const UTIL = LARGURA - 2 * BORDA
  const CENTRO = LARGURA / 2
  let y = BORDA + 2

  function escrever(texto: string, tamanho = 7.5, negrito = false) {
    doc.setFont('helvetica', negrito ? 'bold' : 'normal').setFontSize(tamanho)
    for (const linha of doc.splitTextToSize(texto, UTIL) as string[]) {
      doc.text(linha, CENTRO, y, { align: 'center' })
      y += tamanho * 0.42
    }
  }
  function par(nome: string, valor: string, negrito = false) {
    doc.setFont('helvetica', negrito ? 'bold' : 'normal').setFontSize(negrito ? 9 : 7.5)
    doc.text(nome, BORDA, y)
    doc.text(valor, LARGURA - BORDA, y, { align: 'right' })
    y += negrito ? 4 : 3.3
  }
  function risco() {
    doc.setLineWidth(0.1).line(BORDA, y - 1.5, LARGURA - BORDA, y - 1.5)
    y += 2
  }

  escrever(cupom.emitente, 9, true)
  escrever(`CNPJ ${formatarDocumento(cupom.cnpj)}  IE ${cupom.inscricaoEstadual}`)
  escrever(cupom.endereco)
  risco()
  escrever('DANFE NFC-e - Documento Auxiliar da Nota Fiscal de Consumidor Eletrônica', 7.5, true)
  y += 1
  doc.setTextColor(VERMELHO)
  escrever('SEM VALOR FISCAL', 12, true)
  escrever('Homologação simulada: esta nota não foi enviada à SEFAZ', 7)
  if (nfce.canceladaEm) escrever('NFC-e CANCELADA', 11, true)
  doc.setTextColor('#000000')

  autoTable(doc, {
    startY: y,
    margin: { left: BORDA, right: BORDA },
    theme: 'plain',
    styles: { fontSize: 6.5, cellPadding: 0.4, textColor: '#000000' },
    headStyles: { fontStyle: 'bold', lineWidth: { bottom: 0.1 } },
    // Na bobina estreita a quantidade e o preço vão embaixo do nome.
    columnStyles: estreita
      ? { 1: { halign: 'right', cellWidth: 16 } }
      : {
          1: { halign: 'right', cellWidth: 12 },
          2: { halign: 'right', cellWidth: 15 },
          3: { halign: 'right', cellWidth: 16 },
        },
    head: [estreita ? ['Item', 'Total'] : ['Item', 'Qtd', 'Unitário', 'Total']],
    body: cupom.itens.map((item) => {
      const nome = `${item.codigo} ${item.descricao}`
      const quantidade = `${formatarQuantidade(item.quantidade)} ${item.unidade}`
      const unitario = formatarMoeda(item.valorUnitario)
      const total = formatarMoeda(item.valorTotal)
      return estreita
        ? [`${nome}\n${quantidade} x ${unitario}`, total]
        : [nome, quantidade, unitario, total]
    }),
  })
  y = fimDaTabela(doc) + 4
  risco()

  par('Quantidade de itens', String(cupom.itens.length))
  par('Valor dos produtos', formatarMoeda(cupom.valorProdutos))
  if (cupom.desconto > 0) par('Desconto', `- ${formatarMoeda(cupom.desconto)}`)
  if (cupom.outros > 0) par(estreita ? 'Acréscimos' : 'Acréscimos (juros e impostos)', formatarMoeda(cupom.outros))
  par('Valor a pagar', formatarMoeda(cupom.valorTotal), true)
  for (const pagamento of cupom.pagamentos) par(pagamento.nome, formatarMoeda(pagamento.valor))
  risco()

  escrever('Consulte pela chave de acesso em', 7, true)
  escrever(nfce.urlChave, 6.5)
  escrever(nfce.chave.replace(/(.{4})/g, '$1 ').trim(), 6.5)
  y += 1
  escrever(
    cupom.consumidor
      ? `CONSUMIDOR ${formatarDocumento(cupom.consumidor)}`
      : 'CONSUMIDOR NÃO IDENTIFICADO',
    7.5,
    true,
  )
  escrever(`NFC-e nº ${nfce.numero}  Série ${nfce.serie}  ${formatarDataHora(nfce.emitidaEm)}`)
  escrever(`Protocolo de autorização (simulado): ${nfce.protocolo}`, 6.5)
  y += 1

  const { modules } = QRCode.create(nfce.qrCode, { errorCorrectionLevel: 'M' })
  const passo = LADO_QR / modules.size
  const inicio = CENTRO - LADO_QR / 2
  doc.setFillColor('#000000')
  for (let linha = 0; linha < modules.size; linha++) {
    for (let coluna = 0; coluna < modules.size; coluna++) {
      if (modules.get(linha, coluna)) {
        doc.rect(inicio + coluna * passo, y + linha * passo, passo, passo, 'F')
      }
    }
  }
  return y + LADO_QR
}

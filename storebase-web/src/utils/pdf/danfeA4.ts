import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { Danfe, ParteDanfe } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarDataHora, formatarMoeda } from '../formatadores'
import { fimDaTabela, MARGEM, VERMELHO } from './comum'

const FRETE: Record<string, string> = {
  '0': 'Por conta do remetente (CIF)',
  '1': 'Por conta do destinatário (FOB)',
  '2': 'Por conta de terceiros',
  '3': 'Transporte próprio do remetente',
  '4': 'Transporte próprio do destinatário',
  '9': 'Sem transporte',
}

const numero = (valor: number) =>
  valor.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

/**
 * O DANFE da NF-e em folha A4, simplificado e marcado como sem valor fiscal. Não traz o código de
 * barras da chave: a nota não existe na SEFAZ para ser consultada.
 */
export function gerarDanfeA4(danfe: Danfe, cancelada = false, junto?: jsPDF): jsPDF {
  // Na impressão em lote, desenha na página atual do documento que já existe.
  const doc = junto ?? new jsPDF({ unit: 'mm', format: 'a4' })
  const largura = doc.internal.pageSize.getWidth()
  const util = largura - 2 * MARGEM
  let y = MARGEM

  function escrever(texto: string, tamanho = 9, negrito = false) {
    doc.setFont('helvetica', negrito ? 'bold' : 'normal').setFontSize(tamanho)
    for (const linha of doc.splitTextToSize(texto, util) as string[]) {
      if (y > 280) {
        doc.addPage()
        y = MARGEM
      }
      doc.text(linha, MARGEM, y)
      y += tamanho * 0.45
    }
  }

  function tabela(titulo: string, pares: [string, string][]) {
    autoTable(doc, {
      startY: y + 1,
      margin: { left: MARGEM, right: MARGEM },
      theme: 'grid',
      styles: { fontSize: 7.5, cellPadding: 1, textColor: '#000000' },
      head: [[{ content: titulo, colSpan: 4 }]],
      headStyles: { fillColor: '#e7e9ec', textColor: '#000000' },
      body: Array.from({ length: Math.ceil(pares.length / 2) }, (_, i) =>
        [pares[2 * i], pares[2 * i + 1] ?? ['', '']].flat(),
      ),
      columnStyles: { 0: { fontStyle: 'bold', cellWidth: 30 }, 2: { fontStyle: 'bold', cellWidth: 30 } },
    })
    y = fimDaTabela(doc) + 1
  }

  function parte(titulo: string, pessoa: ParteDanfe | null) {
    if (!pessoa) return
    tabela(titulo, [
      ['Nome', pessoa.nome],
      ['CNPJ ou CPF', formatarDocumento(pessoa.documento ?? '')],
      ['Endereço', pessoa.endereco ?? ''],
      ['Inscrição estadual', pessoa.inscricaoEstadual ?? ''],
      ['Município', [pessoa.municipio, pessoa.uf].filter(Boolean).join(' - ')],
      ['CEP', pessoa.cep ?? ''],
    ])
  }

  doc.setTextColor(VERMELHO)
  escrever('SEM VALOR FISCAL - homologação simulada, não enviada à SEFAZ', 12, true)
  if (cancelada) escrever('NF-e CANCELADA', 14, true)
  doc.setTextColor('#000000')
  y += 2
  escrever('DANFE - Documento Auxiliar da Nota Fiscal Eletrônica', 11, true)
  escrever(
    `NF-e nº ${danfe.numero}, série ${danfe.serie ?? ''} - ${danfe.tipo === '0' ? 'Entrada' : 'Saída'} - ${danfe.natureza ?? ''}`,
  )
  escrever(`Chave de acesso: ${danfe.chave.replace(/(.{4})/g, '$1 ').trim()}`, 8)
  escrever(
    `Emissão: ${danfe.emissao ? formatarDataHora(danfe.emissao) : ''}   Protocolo simulado: ${danfe.protocolo ?? 'não informado'}`,
    8,
  )
  if (danfe.referencia) escrever(`Nota referenciada: ${danfe.referencia}`, 8)

  parte('Emitente', danfe.emitente)
  parte('Destinatário', danfe.destinatario)
  tabela('Cálculo do imposto', [
    ['Base do ICMS', formatarMoeda(danfe.baseIcms)],
    ['Valor do ICMS', formatarMoeda(danfe.valorIcms)],
    ['Base do ICMS ST', formatarMoeda(danfe.baseSt)],
    ['Valor do ICMS ST', formatarMoeda(danfe.valorSt)],
    ['Total dos produtos', formatarMoeda(danfe.valorProdutos)],
    ['Desconto', formatarMoeda(danfe.desconto)],
    ['Outras despesas', formatarMoeda(danfe.outros)],
    ['Frete e seguro', formatarMoeda(danfe.frete + danfe.seguro)],
    ['IPI', formatarMoeda(danfe.valorIpi)],
    ['Valor total da nota', formatarMoeda(danfe.valorTotal)],
  ])
  tabela('Transporte', [
    ['Frete', FRETE[danfe.modalidadeFrete ?? '9'] ?? ''],
    ['Transportadora', danfe.transportadora ?? ''],
    ['CNPJ ou CPF', formatarDocumento(danfe.documentoTransportadora ?? '')],
    ['Placa', danfe.placa ?? ''],
    ['Volumes', [danfe.volumes, danfe.especie].filter(Boolean).join(' ')],
    ['Peso líquido / bruto', [danfe.pesoLiquido, danfe.pesoBruto].map((p) => p ?? '-').join(' / ')],
  ])

  autoTable(doc, {
    startY: y + 1,
    margin: { left: MARGEM, right: MARGEM },
    theme: 'grid',
    styles: { fontSize: 7, cellPadding: 0.8, textColor: '#000000' },
    headStyles: { fillColor: '#e7e9ec', textColor: '#000000' },
    head: [['Código', 'Descrição', 'NCM', 'CST', 'CFOP', 'Un', 'Qtd', 'Unitário', 'Total', 'ICMS']],
    body: danfe.itens.map((item) => [
      item.codigo ?? '',
      item.descricao ?? '',
      item.ncm ?? '',
      item.cst,
      item.cfop ?? '',
      item.unidade ?? '',
      item.quantidade.toLocaleString('pt-BR'),
      numero(item.valorUnitario),
      numero(item.valorTotal),
      numero(item.valorIcms),
    ]),
    columnStyles: {
      1: { cellWidth: 52 },
      6: { halign: 'right' },
      7: { halign: 'right' },
      8: { halign: 'right' },
      9: { halign: 'right' },
    },
  })
  y = fimDaTabela(doc) + 5
  if (danfe.observacoes) {
    escrever('Informações complementares', 8, true)
    escrever(danfe.observacoes, 8)
  }
  doc.setProperties({ title: `DANFE NF-e ${danfe.numero}` })
  return doc
}

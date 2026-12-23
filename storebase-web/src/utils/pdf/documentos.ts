import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import type { Orcamento, OrdemServico } from '../../types'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../formatadores'
import { AZUL, CINZA, fimDaTabela, MARGEM } from './comum'

const margin = { left: MARGEM, right: MARGEM, bottom: 20 }

/** Cabeçalho e os dados em duas colunas, comuns aos documentos entregues ao cliente. */
function abrir(titulo: string, dados: [string, string][]): jsPDF {
  const doc = new jsPDF()
  const direita = doc.internal.pageSize.getWidth() - MARGEM
  doc.setProperties({ title: titulo })
  doc.setFont('helvetica', 'bold').setFontSize(20).setTextColor(AZUL).text('StoreBase', MARGEM, 22)
  doc.setFontSize(12).text(titulo, direita, 22, { align: 'right' })
  doc.setDrawColor(AZUL).line(MARGEM, 26, direita, 26)
  autoTable(doc, {
    startY: 30,
    margin,
    theme: 'plain',
    styles: { cellPadding: 1 },
    columnStyles: { 0: { textColor: CINZA, cellWidth: 30 } },
    body: dados,
  })
  return doc
}

function itens(
  doc: jsPDF,
  linhas: { nome: string; quantidade: number; precoUnitario: number; total: number }[],
  totais: [string, string][],
) {
  if (linhas.length > 0) {
    autoTable(doc, {
      startY: fimDaTabela(doc) + 5,
      margin,
      headStyles: { fillColor: AZUL },
      head: [['Item', 'Quantidade', 'Preço', 'Total']],
      body: linhas.map((linha) => [
        linha.nome,
        String(linha.quantidade),
        formatarMoeda(linha.precoUnitario),
        formatarMoeda(linha.total),
      ]),
      columnStyles: { 1: { halign: 'right' }, 2: { halign: 'right' }, 3: { halign: 'right' } },
    })
  }
  autoTable(doc, {
    startY: fimDaTabela(doc) + 4,
    margin: { ...margin, left: doc.internal.pageSize.getWidth() - MARGEM - 90 },
    pageBreak: 'avoid',
    theme: 'plain',
    styles: { cellPadding: 1 },
    columnStyles: { 1: { halign: 'right' } },
    body: totais,
  })
}

export function gerarPdfOrcamento(orcamento: Orcamento, nomePagamento: string): jsPDF {
  const codigo = formatarCodigo(orcamento.id)
  const doc = abrir(`Orçamento ${codigo}`, [
    ['Data', orcamento.data ? formatarData(orcamento.data) : ''],
    ['Cliente', orcamento.clienteNome],
    ['Válido até', orcamento.venceEm ? formatarData(orcamento.venceEm) : ''],
    [
      'Pagamento',
      nomePagamento +
        (orcamento.parcelas > 1
          ? ` em ${orcamento.parcelas}x de ${formatarMoeda(orcamento.valorParcela)}`
          : ''),
    ],
  ])
  itens(
    doc,
    orcamento.itens.map((item) => ({
      nome: item.produto.nome,
      quantidade: item.quantidade,
      precoUnitario: item.precoUnitario,
      total: item.subtotal - item.descontoUnitario * item.quantidade,
    })),
    [
      ...(orcamento.desconto > 0 && orcamento.itens.every((item) => item.descontoUnitario === 0)
        ? [['Desconto', formatarMoeda(orcamento.desconto)] as [string, string]]
        : []),
      ...(orcamento.impostosSomados > 0
        ? [['Impostos estimados', formatarMoeda(orcamento.impostosSomados)] as [string, string]]
        : []),
      ['Total', formatarMoeda(orcamento.total)],
    ],
  )
  return doc
}

export function gerarPdfOrdem(ordem: OrdemServico): jsPDF {
  const doc = abrir(`Ordem de serviço ${formatarCodigo(ordem.id)}`, [
    ['Aberta em', formatarDataHora(ordem.abertaEm)],
    ['Cliente', ordem.cliente],
    ['Equipamento', ordem.equipamento],
    ['Defeito', ordem.defeito],
    ...(ordem.servico ? [['Serviço', ordem.servico] as [string, string]] : []),
    ...(ordem.tecnico ? [['Responsável', ordem.tecnico] as [string, string]] : []),
    ...(ordem.previsao ? [['Previsão', formatarData(ordem.previsao)] as [string, string]] : []),
    ...(ordem.observacoes ? [['Observações', ordem.observacoes] as [string, string]] : []),
  ])
  itens(
    doc,
    ordem.itens.map((peca) => ({
      nome: peca.nome,
      quantidade: peca.quantidade,
      precoUnitario: peca.precoUnitario,
      total: peca.subtotal,
    })),
    [
      ['Mão de obra', formatarMoeda(ordem.valorServico)],
      ['Peças', formatarMoeda(ordem.totalPecas)],
      ['Total', formatarMoeda(ordem.total)],
    ],
  )
  // Espaço para o cliente assinar na entrega do aparelho.
  const y = Math.min(fimDaTabela(doc) + 30, doc.internal.pageSize.getHeight() - 25)
  doc.setDrawColor(CINZA).line(MARGEM, y, MARGEM + 80, y)
  doc.setFontSize(9).setTextColor(CINZA).text('Assinatura do cliente', MARGEM, y + 5)
  doc.text('Documento sem valor fiscal.', MARGEM, doc.internal.pageSize.getHeight() - 10)
  return doc
}

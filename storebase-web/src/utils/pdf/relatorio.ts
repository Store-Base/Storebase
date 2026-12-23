import { jsPDF } from 'jspdf'
import { autoTable, type RowInput } from 'jspdf-autotable'
import { moedaCurta } from '../../components/graficos/opcoes'
import type { Emitente } from '../../types'
import { formatarDocumento } from '../documento'
import { formatarDataHora } from '../formatadores'
import { AZUL, CINZA, fimDaTabela } from './comum'

const MARGEM = 12
const CLARO = '#f1f4f8'
const LINHA = '#d5dbe3'
const TOPO_CONTINUACAO = 22
const RODAPE = 16
const INDICADORES_POR_LINHA = 3

export interface SecaoPdf {
  titulo: string
  colunas: { titulo: string; numerica?: boolean; largura?: number }[]
  linhas: string[][]
  /** Texto que sai embaixo de cada linha, na largura toda. */
  detalhes?: string[]
  total?: string[]
  /** O que escrever sem nenhuma linha. */
  vazio?: string
}

export interface RelatorioPdf {
  titulo: string
  /** Período ou data a que o relatório se refere. */
  recorte: string
  indicadores: { nome: string; valor: string; detalhe?: string }[]
  /** Valores em reais. */
  grafico?: { titulo: string; pontos: { nome: string; valor: number }[] }
  secoes: SecaoPdf[]
  observacao?: string
}

export interface Emissao {
  /** Nulo enquanto a loja não foi cadastrada. */
  emitente: Emitente | null
  /** Quem gerou o relatório. */
  emissor: string
}

export function gerarRelatorio(
  { titulo, recorte, indicadores, grafico, secoes, observacao }: RelatorioPdf,
  { emitente, emissor }: Emissao,
): jsPDF {
  const doc = new jsPDF()
  const largura = doc.internal.pageSize.getWidth()
  const altura = doc.internal.pageSize.getHeight()
  const direita = largura - MARGEM
  const loja = emitente?.razaoSocial ?? 'StoreBase'
  const emitidoEm = formatarDataHora(new Date().toISOString())
  doc.setProperties({ title: `${titulo}, ${recorte}` })

  // Papel timbrado.
  doc.setFillColor(AZUL).rect(0, 0, largura, 30, 'F')
  doc.setTextColor('#ffffff').setFont('helvetica', 'bold').setFontSize(15)
  doc.text(doc.splitTextToSize(loja, 120)[0], MARGEM, 14)
  doc.setFont('helvetica', 'normal').setFontSize(9)
  if (emitente) {
    doc.text(`CNPJ ${formatarDocumento(emitente.cnpj)}  |  ${emitente.uf}`, MARGEM, 21)
  }
  doc.text('Emitido em', direita, 12, { align: 'right' })
  doc.text(emitidoEm, direita, 17, { align: 'right' })
  doc.setTextColor(AZUL).setFont('helvetica', 'bold').setFontSize(18).text(titulo, MARGEM, 42)
  doc.setTextColor(CINZA).setFont('helvetica', 'normal').setFontSize(10).text(recorte, MARGEM, 48)
  let y = 54

  // Pula de página quando o bloco não cabe no que sobrou.
  function reservar(espaco: number) {
    if (y + espaco <= altura - RODAPE) return
    doc.addPage()
    y = TOPO_CONTINUACAO + 4
  }

  function subtitulo(texto: string) {
    doc.setTextColor(AZUL).setFont('helvetica', 'bold').setFontSize(11).text(texto, MARGEM, y)
    y += 3
  }

  const vao = 4
  const larguraCaixa =
    (direita - MARGEM - vao * (INDICADORES_POR_LINHA - 1)) / INDICADORES_POR_LINHA
  indicadores.forEach(({ nome, valor, detalhe }, i) => {
    const coluna = i % INDICADORES_POR_LINHA
    const x = MARGEM + coluna * (larguraCaixa + vao)
    doc.setFillColor(CLARO).rect(x, y, larguraCaixa, 19, 'F')
    doc.setFillColor(AZUL).rect(x, y, 1, 19, 'F')
    doc.setTextColor(CINZA).setFont('helvetica', 'normal').setFontSize(8).text(nome, x + 4, y + 5)
    doc.setTextColor(AZUL).setFont('helvetica', 'bold').setFontSize(13).text(valor, x + 4, y + 11.5)
    if (detalhe) {
      doc.setTextColor(CINZA).setFont('helvetica', 'normal').setFontSize(7.5)
      doc.text(doc.splitTextToSize(detalhe, larguraCaixa - 6)[0], x + 4, y + 16.5)
    }
    if (coluna === INDICADORES_POR_LINHA - 1 || i === indicadores.length - 1) y += 19 + vao
  })
  y += 5

  if (grafico) {
    reservar(60)
    subtitulo(grafico.titulo)
    desenharBarras(doc, grafico.pontos, { x: MARGEM, y: y + 2, largura: direita - MARGEM, altura: 44 })
    y += 58
  }

  for (const { titulo: nome, colunas, linhas, detalhes, total, vazio } of secoes) {
    reservar(30)
    subtitulo(nome)
    if (linhas.length === 0) {
      doc.setTextColor(CINZA).setFont('helvetica', 'normal').setFontSize(9)
      doc.text(vazio ?? 'Nenhum registro no período.', MARGEM, y + 4)
      y += 14
      continue
    }
    const alinhar = (celulas: string[]) =>
      celulas.map((content, i) => ({
        content,
        styles: { halign: colunas[i].numerica ? ('right' as const) : ('left' as const) },
      }))
    autoTable(doc, {
      startY: y,
      margin: { left: MARGEM, right: MARGEM, top: TOPO_CONTINUACAO, bottom: RODAPE },
      theme: 'plain',
      showFoot: 'lastPage',
      rowPageBreak: 'avoid',
      // Com muitas colunas, a letra diminui para os valores não quebrarem.
      styles: {
        fontSize: colunas.length > 7 ? 7 : 8,
        cellPadding: colunas.length > 7 ? 1.3 : 1.6,
        lineColor: LINHA,
        lineWidth: { bottom: 0.1 },
      },
      headStyles: { fillColor: AZUL, textColor: '#ffffff', fontStyle: 'bold' },
      footStyles: { fillColor: CLARO, textColor: AZUL, fontStyle: 'bold' },
      columnStyles: Object.fromEntries(
        colunas.flatMap(({ largura: cellWidth }, i) => (cellWidth ? [[i, { cellWidth }]] : [])),
      ),
      head: [alinhar(colunas.map((coluna) => coluna.titulo))],
      body: linhas.flatMap((linha, i): RowInput[] => [
        alinhar(linha),
        ...(detalhes
          ? [
              [
                {
                  content: detalhes[i],
                  colSpan: colunas.length,
                  styles: {
                    fontSize: 7,
                    textColor: CINZA,
                    fillColor: CLARO,
                    cellPadding: { top: 1.2, bottom: 1.8, left: 6, right: 2 },
                  },
                },
              ],
            ]
          : []),
      ]),
      foot: total && [alinhar(total)],
    })
    y = fimDaTabela(doc) + 11
  }

  if (observacao) {
    doc.setFont('helvetica', 'normal').setFontSize(8)
    const texto: string[] = doc.splitTextToSize(observacao, direita - MARGEM)
    reservar(texto.length * 4)
    doc.setTextColor(CINZA).text(texto, MARGEM, y - 2)
  }

  const paginas = doc.getNumberOfPages()
  for (let pagina = 1; pagina <= paginas; pagina++) {
    doc.setPage(pagina).setFont('helvetica', 'normal').setFontSize(8).setTextColor(CINZA)
    if (pagina > 1) {
      doc.text(doc.splitTextToSize(loja, 85)[0], MARGEM, 12)
      doc.text(`${titulo}  |  ${recorte}`, direita, 12, { align: 'right' })
      doc.setDrawColor(AZUL).setLineWidth(0.4).line(MARGEM, 15, direita, 15)
    }
    doc.setDrawColor(LINHA).setLineWidth(0.2).line(MARGEM, altura - 12, direita, altura - 12)
    doc.text(`Emitido em ${emitidoEm} por ${emissor}`, MARGEM, altura - 7)
    doc.text(`Página ${pagina} de ${paginas}`, direita, altura - 7, { align: 'right' })
  }
  return doc
}

/** Barras em pé com a escala à esquerda, desenhadas no PDF para sair nítidas na impressão. */
function desenharBarras(
  doc: jsPDF,
  pontos: { nome: string; valor: number }[],
  area: { x: number; y: number; largura: number; altura: number },
) {
  const maximo = escalaAte(Math.max(...pontos.map(({ valor }) => valor), 0))
  const divisoes = 4
  const x = area.x + 18
  const largura = area.largura - 18
  const base = area.y + area.altura
  doc.setFont('helvetica', 'normal').setFontSize(7).setTextColor(CINZA)
  doc.setDrawColor(LINHA).setLineWidth(0.1)
  for (let i = 0; i <= divisoes; i++) {
    const altura = base - (area.altura * i) / divisoes
    doc.line(x, altura, x + largura, altura)
    doc.text(moedaCurta((maximo * i) / divisoes), x - 2, altura + 1, { align: 'right' })
  }
  const passo = largura / pontos.length
  const larguraBarra = Math.min(passo * 0.62, 14)
  // Com muitos pontos, só parte dos nomes cabe embaixo.
  const pular = Math.ceil(11 / passo)
  pontos.forEach(({ nome, valor }, i) => {
    const centro = x + passo * (i + 0.5)
    const altura = (valor / maximo) * area.altura
    if (altura > 0) {
      doc.setFillColor(AZUL).rect(centro - larguraBarra / 2, base - altura, larguraBarra, altura, 'F')
    }
    if (i % pular === 0) doc.text(nome, centro, base + 4, { align: 'center' })
  })
}

/** Primeiro número redondo que cobre o valor, para a escala não sair quebrada. */
function escalaAte(valor: number): number {
  if (valor <= 0) return 100
  const potencia = 10 ** Math.floor(Math.log10(valor))
  return ([1, 2, 4, 6, 8].find((fator) => fator * potencia >= valor) ?? 10) * potencia
}

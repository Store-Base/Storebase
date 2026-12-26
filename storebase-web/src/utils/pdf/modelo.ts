import { jsPDF } from 'jspdf'
import { autoTable, type CellInput, type RowInput, type UserOptions } from 'jspdf-autotable'
import type { Bloco, ModeloDocumento, Papel, TextosDocumento } from '../../types'
import { formatarMoeda } from '../formatadores'
import { fimDaTabela, VERMELHO } from './comum'
import { formatarQuantidade } from '../quantidade'

export interface ItemDocumento {
  nome: string
  referencia?: string
  quantidade: number
  preco?: number
  descontoUnitario?: number
  total: number
  ncm?: string
  cClassTrib?: string
  codigos?: string
}

/** O que um documento entregue ao cliente tem para mostrar. O modelo decide como e o que sai. */
export interface Conteudo {
  /** Sem título próprio no modelo, é este. */
  titulo: string
  numero: string
  textos: TextosDocumento
  /** Sai em destaque e não se esconde, como "VENDA CANCELADA". */
  alerta?: string
  /** Com chave, o dado pode ser escondido pelo modelo. */
  dados: { chave?: string; nome: string; valor: string }[]
  itens: ItemDocumento[]
  totais: { nome: string; valor: string; destaque?: boolean }[]
  tributos?: { nome: string; situacao: string; valor: string }[]
  observacoes?: string
  /** A linha de assinatura sai mesmo que o modelo a esconda. */
  assinar?: boolean
  /** Aviso legal no pé, que não se esconde. */
  aviso?: string
}

export interface Folha {
  modelo: ModeloDocumento
  nomeEmpresa: string
}

export const MEDIDAS: Record<Papel, { largura: number; altura: number; margem: number; letra: number }> = {
  A4: { largura: 210, altura: 297, margem: 15, letra: 10 },
  A5: { largura: 148, altura: 210, margem: 10, letra: 9 },
  BOBINA_80: { largura: 80, altura: 2000, margem: 4, letra: 8 },
  BOBINA_58: { largura: 58, altura: 2000, margem: 2.5, letra: 7 },
}
const ESCALA = { PEQUENA: 0.85, NORMAL: 1, GRANDE: 1.18 }
const TEMAS = { LISTRADA: 'striped', GRADE: 'grid', SIMPLES: 'plain' } as const
/** Pontos para milímetros, com a entrelinha. */
const LINHA = 0.42

const VIAS = ['VIA DO CLIENTE', 'VIA DA LOJA']

export function gerarDocumento(conteudo: Conteudo, folha: Folha, papel?: Papel, vias = 1): jsPDF {
  const escolhido = papel ?? folha.modelo.papel
  const medidas = MEDIDAS[escolhido]
  const bobina = escolhido.startsWith('BOBINA')
  const novo = (altura: number) =>
    new jsPDF({
      unit: 'mm',
      format: [medidas.largura, altura],
      // Sem isto, o jsPDF troca largura e altura de uma página mais larga que alta.
      orientation: altura >= medidas.largura ? 'portrait' : 'landscape',
    })
  const nomes = vias > 1 ? VIAS.slice(0, vias) : [undefined]
  let doc = novo(medidas.altura)
  if (bobina) {
    // Cada via da bobina é uma página só, da altura que o conteúdo pede.
    const alturas = nomes.map(
      (via) => desenhar(novo(medidas.altura), conteudo, folha, escolhido, via) + medidas.margem * 2,
    )
    doc = novo(alturas[0])
    nomes.forEach((via, i) => {
      if (i > 0) {
        doc.addPage(
          [medidas.largura, alturas[i]],
          alturas[i] >= medidas.largura ? 'portrait' : 'landscape',
        )
      }
      desenhar(doc, conteudo, folha, escolhido, via)
    })
  } else {
    nomes.forEach((via, i) => {
      if (i > 0) doc.addPage()
      desenhar(doc, conteudo, folha, escolhido, via)
    })
  }
  doc.setProperties({ title: `${conteudo.textos.titulo || conteudo.titulo} ${conteudo.numero}` })
  return doc
}

/** Desenha na página atual e devolve onde o desenho terminou. */
export function desenhar(
  doc: jsPDF,
  conteudo: Conteudo,
  folha: Folha,
  papel: Papel,
  via?: string,
): number {
  // Com vias, cada uma numera as próprias páginas.
  const primeira = doc.getNumberOfPages()
  const { modelo } = folha
  const { margem, letra: base } = MEDIDAS[papel]
  const bobina = papel.startsWith('BOBINA')
  const estreita = papel === 'BOBINA_58'
  const letra = base * ESCALA[modelo.letra]
  const largura = doc.internal.pageSize.getWidth()
  const altura = doc.internal.pageSize.getHeight()
  const direita = largura - margem
  const margin = { left: margem, right: margem, bottom: bobina ? margem : 18 }
  // Na bobina, a impressora térmica só tem preto.
  const principal = bobina ? '#000000' : modelo.corPrincipal
  const suave = bobina ? '#000000' : modelo.corTexto
  // Cada documento pode ter a própria ordem e os próprios campos.
  const ocultos = conteudo.textos.ocultos ?? modelo.ocultos
  const oculto = (chave: string) => ocultos.includes(chave)
  let y = margem

  /** Quebra o texto na largura útil e passa de página quando precisa. */
  function escrever(
    texto: string,
    {
      tamanho = letra,
      negrito = false,
      cor = '#000000',
      alinhar = bobina ? 'center' : 'left',
      x = margem,
      util = direita - margem,
    }: {
      tamanho?: number
      negrito?: boolean
      cor?: string
      alinhar?: 'left' | 'center' | 'right'
      x?: number
      util?: number
    } = {},
  ) {
    if (!texto) return
    doc.setFont(modelo.fonte, negrito ? 'bold' : 'normal').setFontSize(tamanho).setTextColor(cor)
    const posicao = alinhar === 'left' ? x : alinhar === 'right' ? x + util : x + util / 2
    for (const linha of doc.splitTextToSize(texto, util) as string[]) {
      if (y + tamanho * LINHA > altura - margin.bottom) {
        doc.addPage()
        y = margem
      }
      doc.text(linha, posicao, y + tamanho * 0.3, { align: alinhar })
      y += tamanho * LINHA
    }
  }

  function tabela(opcoes: UserOptions) {
    autoTable(doc, {
      margin,
      theme: 'plain',
      ...opcoes,
      startY: y,
      styles: {
        font: modelo.fonte,
        fontSize: letra,
        cellPadding: bobina ? 0.4 : 1.2,
        textColor: '#000000',
        ...opcoes.styles,
      },
    })
    y = fimDaTabela(doc)
  }

  function risco() {
    y += 1.5
    doc.setDrawColor(principal).setLineWidth(bobina ? 0.15 : 0.3).line(margem, y, direita, y)
    y += bobina ? 1.5 : 3
  }

  // Cabeçalho: logo, nome, dados da empresa e título.
  const nome = modelo.nome || folha.nomeEmpresa
  const titulo = `${conteudo.textos.titulo || conteudo.titulo} ${conteudo.numero}`
  const logo = medidaDoLogo(doc, modelo, bobina ? (direita - margem) * 0.7 : (direita - margem) * 0.35)
  const centrado = bobina || modelo.posicaoLogo === 'CENTRO'
  if (centrado) {
    if (modelo.logo && logo) {
      doc.addImage(modelo.logo, (largura - logo.largura) / 2, y, logo.largura, logo.altura)
      y += logo.altura + 2
    }
    escrever(nome, { tamanho: letra * 1.6, negrito: true, cor: principal, alinhar: 'center' })
    escrever(modelo.dados, { cor: suave, alinhar: 'center' })
    y += 1.5
    escrever(titulo, { tamanho: letra * 1.15, negrito: true, cor: principal, alinhar: 'center' })
  } else {
    const inicio = y
    let x = margem
    if (modelo.logo && logo) {
      doc.addImage(modelo.logo, margem, y, logo.largura, logo.altura)
      x += logo.largura + 4
    }
    const util = (direita - x) * 0.6
    escrever(nome, { tamanho: letra * 1.8, negrito: true, cor: principal, x, util })
    escrever(modelo.dados, { cor: suave, x, util })
    const fimEsquerda = y
    y = inicio + 1
    const aDireita = x + util + 3
    escrever(titulo, {
      tamanho: letra * 1.2,
      negrito: true,
      cor: principal,
      alinhar: 'right',
      x: aDireita,
      util: direita - aDireita,
    })
    y = Math.max(y, fimEsquerda, inicio + (logo?.altura ?? 0))
  }
  risco()
  if (via) {
    escrever(via, { negrito: true, alinhar: 'center' })
    y += 1
  }
  if (conteudo.alerta) {
    escrever(conteudo.alerta, { tamanho: letra * 1.2, negrito: true, cor: VERMELHO, alinhar: 'center' })
    y += 1
  }

  const partes: Record<Bloco, () => void> = {
    DADOS() {
      const dados = conteudo.dados.filter(({ chave }) => !chave || !oculto(chave))
      if (bobina) {
        for (const { nome, valor } of dados) escrever(`${nome}: ${valor}`, { alinhar: 'left' })
        risco()
      } else if (dados.length > 0) {
        tabela({
          columnStyles: { 0: { textColor: suave, cellWidth: letra * 3.2 } },
          styles: { cellPadding: 0.8 },
          body: dados.map(({ nome, valor }) => [nome, valor]),
        })
        y += 4
      }
    },
    ITENS() {
      if (conteudo.itens.length === 0) return
      desenharItens()
      y += bobina ? 0 : 4
      if (bobina) risco()
    },
    TOTAIS() {
      tabela({
        // Os totais não se separam entre duas páginas.
        pageBreak: 'avoid',
        margin: { ...margin, left: bobina ? margem : Math.max(margem, direita - 100) },
        columnStyles: { 1: { halign: 'right' } },
        styles: { cellPadding: bobina ? 0.3 : 0.8 },
        body: conteudo.totais.map(({ nome, valor, destaque }) =>
          [nome, valor].map((content) => ({
            content,
            styles: destaque
              ? { fontStyle: 'bold' as const, fontSize: letra * 1.3, textColor: principal }
              : {},
          })),
        ),
      })
      y += bobina ? 1 : 5
    },
    TRIBUTOS() {
      if (!conteudo.tributos || oculto('TRIBUTOS')) return
      tabela({
        pageBreak: 'avoid',
        theme: bobina ? 'plain' : 'grid',
        headStyles: bobina
          ? { fontStyle: 'bold' }
          : { fillColor: principal, textColor: '#ffffff' },
        head: [['Tributo', ...(estreita ? [] : ['No total do pedido de venda']), aDireita('Valor')]],
        body: [
          ...conteudo.tributos.map(({ nome, situacao, valor }) => [
            nome,
            ...(estreita ? [] : [situacao]),
            aDireita(valor),
          ]),
          [
            {
              content:
                'Tributos calculados pela matriz tributária da loja no momento do pedido de venda. ' +
                'Este documento não é nota fiscal.',
              colSpan: estreita ? 2 : 3,
              styles: { textColor: suave, fontSize: letra * 0.85 },
            },
          ],
        ],
      })
      y += bobina ? 1 : 5
    },
    OBSERVACOES() {
      if (!conteudo.observacoes || oculto('OBSERVACOES')) return
      escrever('Observações', { negrito: true, cor: suave, alinhar: 'left' })
      escrever(conteudo.observacoes, { alinhar: 'left' })
      y += 4
    },
    MENSAGEM() {
      if (!conteudo.textos.mensagem || oculto('MENSAGEM')) return
      escrever(conteudo.textos.mensagem, { alinhar: 'center' })
      y += 4
    },
    ASSINATURA() {
      if (!conteudo.assinar && oculto('ASSINATURA')) return
      // O espaço e a linha não se separam entre duas páginas.
      if (y + 22 > altura - margin.bottom) {
        doc.addPage()
        y = margem
      }
      y += bobina ? 12 : 18
      const tamanho = Math.min(80, direita - margem)
      doc.setDrawColor(suave).setLineWidth(0.2).line(margem, y, margem + tamanho, y)
      y += 1.5
      escrever('Assinatura do cliente', { cor: suave, x: margem, util: tamanho, alinhar: 'center' })
      y += 2
    },
  }

  function desenharItens() {
    const temNcm = !oculto('NCM') && conteudo.itens.some((item) => item.ncm)
    const temClasse = !oculto('CCLASSTRIB') && conteudo.itens.some((item) => item.cClassTrib)
    const temCodigos = !oculto('CFOP_CST') && conteudo.itens.some((item) => item.codigos)
    const temPreco = !oculto('PRECO') && conteudo.itens.some((item) => item.preco !== undefined)
    const temDesconto =
      !oculto('DESCONTO') && conteudo.itens.some((item) => (item.descontoUnitario ?? 0) > 0)

    if (bobina) {
      // Duas colunas: o nome e, embaixo, a conta; o total fica à direita.
      tabela({
        head: [['Item', aDireita('Total')]],
        headStyles: { fontStyle: 'bold', lineWidth: { bottom: 0.1 } },
        columnStyles: { 1: { halign: 'right' } },
        body: conteudo.itens.map((item): RowInput => {
          const conta =
            temPreco && item.preco !== undefined
              ? `${formatarQuantidade(item.quantidade)} x ${formatarMoeda(item.preco)}`
              : `Qtd. ${formatarQuantidade(item.quantidade)}`
          const extras = [
            temDesconto && (item.descontoUnitario ?? 0) > 0
              ? `desc. ${formatarMoeda(item.descontoUnitario!)} por un.`
              : '',
            item.referencia ?? '',
            temNcm && item.ncm ? `NCM ${item.ncm}` : '',
            temClasse && item.cClassTrib ? `cClassTrib ${item.cClassTrib}` : '',
            temCodigos && item.codigos ? item.codigos : '',
          ].filter(Boolean)
          return [[item.nome, conta, ...extras].join('\n'), formatarMoeda(item.total)]
        }),
      })
      return
    }

    const colunas: { titulo: string; numero?: boolean; valor: (item: ItemDocumento) => string }[] = [
      { titulo: 'Item', valor: (item) => item.nome },
      ...(conteudo.itens.some((item) => item.referencia)
        ? [{ titulo: 'Referência', valor: (item: ItemDocumento) => item.referencia ?? '' }]
        : []),
      ...(temNcm ? [{ titulo: 'NCM', valor: (item: ItemDocumento) => item.ncm ?? '-' }] : []),
      ...(temClasse
        ? [{ titulo: 'cClassTrib', valor: (item: ItemDocumento) => item.cClassTrib ?? '-' }]
        : []),
      ...(temCodigos
        ? [{ titulo: 'CFOP / CST', valor: (item: ItemDocumento) => item.codigos ?? '' }]
        : []),
      { titulo: 'Qtd.', numero: true, valor: (item) => formatarQuantidade(item.quantidade) },
      ...(temPreco
        ? [{ titulo: 'Preço', numero: true, valor: (item: ItemDocumento) => formatarMoeda(item.preco ?? 0) }]
        : []),
      ...(temDesconto
        ? [
            {
              titulo: 'Desc. por un.',
              numero: true,
              valor: (item: ItemDocumento) => formatarMoeda(item.descontoUnitario ?? 0),
            },
          ]
        : []),
      { titulo: 'Total', numero: true, valor: (item) => formatarMoeda(item.total) },
    ]
    const celula = (content: string, numero?: boolean): CellInput => ({
      content,
      styles: numero ? { halign: 'right' } : {},
    })
    tabela({
      theme: TEMAS[modelo.estiloTabela],
      headStyles:
        modelo.estiloTabela === 'SIMPLES'
          ? { textColor: principal, fontStyle: 'bold', lineWidth: { bottom: 0.3 }, lineColor: principal }
          : { fillColor: principal, textColor: '#ffffff' },
      head: [colunas.map(({ titulo, numero }) => celula(titulo, numero))],
      body: conteudo.itens.map((item) =>
        colunas.map(({ valor, numero }) => celula(valor(item), numero)),
      ),
    })
  }

  for (const bloco of conteudo.textos.blocos ?? modelo.blocos) {
    // Itens e totais saem sempre.
    if (bloco === 'DADOS' && oculto('DADOS')) continue
    partes[bloco]()
  }

  const pe = [conteudo.textos.rodape, conteudo.aviso].filter(Boolean) as string[]
  if (bobina) {
    for (const texto of pe) escrever(texto, { cor: suave })
    return y
  }
  const paginas = doc.getNumberOfPages()
  doc.setFont(modelo.fonte, 'normal').setFontSize(letra * 0.9).setTextColor(suave)
  for (let pagina = primeira; pagina <= paginas; pagina++) {
    doc.setPage(pagina)
    const linhas = doc.splitTextToSize(pe.join('  '), (direita - margem) * 0.75) as string[]
    doc.text(linhas, margem, altura - 8 - (linhas.length - 1) * letra * 0.9 * LINHA)
    const numero = `Página ${pagina - primeira + 1} de ${paginas - primeira + 1}`
    doc.text(numero, direita, altura - 8, { align: 'right' })
  }
  return y
}

/** O logo na altura escolhida, sem passar da largura máxima e sem distorcer. */
function medidaDoLogo(doc: jsPDF, modelo: ModeloDocumento, maxima: number) {
  if (!modelo.logo) return null
  const { width, height } = doc.getImageProperties(modelo.logo)
  const altura = Math.min(modelo.alturaLogo, (maxima * height) / width)
  return { altura, largura: (altura * width) / height }
}

function aDireita(content: string) {
  return { content, styles: { halign: 'right' as const } }
}


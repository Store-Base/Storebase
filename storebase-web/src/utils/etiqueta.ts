import JsBarcode from 'jsbarcode'
import type { ModeloEtiquetaEntrada, NomesLocalizacao, Produto } from '../types'
import { formatarMoeda } from './formatadores'
import { textoLocal } from './localizacao'

/**
 * O desenho da etiqueta, em milímetros. A prévia da tela e o PDF usam o mesmo desenho,
 * para o papel sair como foi visto.
 */
export type Elemento =
  | { tipo: 'texto'; texto: string; y: number; tamanho: number; negrito: boolean }
  | { tipo: 'barra'; x: number; y: number; largura: number; altura: number }

export interface Desenho {
  elementos: Elemento[]
  avisos: string[]
}

/** Largura do texto em milímetros, para o tamanho de letra dado em milímetros. */
export type Medir = (texto: string, tamanho: number, negrito: boolean) => number

export const MM_POR_PONTO = 25.4 / 72
const BORDA = 1.5
/** Espaço em branco de cada lado das barras, em barras finas: sem ele o leitor não acha o código. */
const ZONA_LIVRE = 11
const BARRA_MAXIMA = 0.5
const BARRA_MINIMA = 0.25
const ALTURA_BARRAS = { minima: 5, maxima: 15 }

function codificar(valor: string, formato: string): string | null {
  const saida: { encodings?: { data: string }[] } = {}
  let valido = true
  JsBarcode(saida, valor, {
    format: formato,
    valid: (resultado: boolean) => {
      valido = resultado
    },
  })
  if (!valido || !saida.encodings) return null
  return saida.encodings
    .map(({ data }) => data)
    .join('')
    .replace(/^0+|0+$/g, '')
}

/**
 * As barras do produto: o código de barras do fabricante ou, sem ele, a referência da loja.
 * A venda reconhece os dois na leitura. Nulo quando o código tem letra que não vira barra.
 */
export function barrasDoProduto(produto: Pick<Produto, 'codigoBarras' | 'codigo'>) {
  const valor = produto.codigoBarras?.trim() || produto.codigo.trim()
  const formatos: Record<number, string> = { 13: 'EAN13', 12: 'UPC', 8: 'EAN8' }
  const proprio = /^\d+$/.test(valor) ? formatos[valor.length] : undefined
  const modulos =
    (proprio ? codificar(valor, proprio) : null) ?? codificar(valor, 'CODE128') ?? null
  return modulos ? { valor, modulos } : null
}

/** Quebra o texto em até tantas linhas, cortando com reticências o que não couber. */
function quebrar(
  texto: string,
  maximo: number,
  largura: number,
  tamanho: number,
  negrito: boolean,
  medir: Medir,
): string[] {
  const cabe = (linha: string) => medir(linha, tamanho, negrito) <= largura
  const linhas: string[] = []
  let resto = texto.trim()
  while (resto && linhas.length < maximo) {
    if (cabe(resto)) {
      linhas.push(resto)
      break
    }
    let fim = resto.length
    while (fim > 1 && !cabe(resto.slice(0, fim))) fim--
    const ultima = linhas.length === maximo - 1
    if (ultima) {
      while (fim > 1 && !cabe(`${resto.slice(0, fim).trimEnd()}...`)) fim--
      linhas.push(`${resto.slice(0, fim).trimEnd()}...`)
      break
    }
    const espaco = resto.lastIndexOf(' ', fim)
    const corte = espaco > 0 ? espaco : fim
    linhas.push(resto.slice(0, corte).trimEnd())
    resto = resto.slice(corte).trimStart()
  }
  return linhas
}

export function desenharEtiqueta(
  modelo: ModeloEtiquetaEntrada,
  produto: Produto,
  loja: string,
  medir: Medir,
  nomesLocal?: NomesLocalizacao,
): Desenho {
  const util = modelo.largura - 2 * BORDA
  const base = modelo.fonte * MM_POR_PONTO
  const avisos: string[] = []

  const textos: { texto: string; tamanho: number; negrito: boolean }[] = []
  const juntar = (texto: string, maximo: number, tamanho: number, negrito = false) => {
    for (const linha of quebrar(texto, maximo, util, tamanho, negrito, medir)) {
      textos.push({ texto: linha, tamanho, negrito })
    }
  }
  if (modelo.mostrarLoja && loja) juntar(loja, 1, base * 0.85)
  if (modelo.mostrarNome) juntar(produto.nome, 2, base, true)
  if (modelo.mostrarMarca && produto.marca) juntar(produto.marca, 1, base * 0.85)
  if (modelo.mostrarLocalizacao) juntar(textoLocal(produto, nomesLocal), 1, base * 0.85)
  if (modelo.texto) juntar(modelo.texto, 1, base * 0.85)
  if (modelo.mostrarPreco) juntar(formatarMoeda(produto.precoVigente), 1, base * 1.8, true)

  const barras = modelo.mostrarBarras ? barrasDoProduto(produto) : null
  if (modelo.mostrarBarras && !barras) {
    avisos.push(`${produto.nome}: o código tem caracteres que não viram barras.`)
  }
  const codigo = modelo.mostrarCodigo
    ? (barras?.valor ?? (produto.codigoBarras || produto.codigo))
    : ''

  const alturaLinha = (tamanho: number) => tamanho * 1.15
  const alturaTextos = textos.reduce((soma, { tamanho }) => soma + alturaLinha(tamanho), 0)
  const alturaCodigo = codigo ? alturaLinha(base * 0.85) : 0
  const sobra = modelo.altura - 2 * BORDA - alturaTextos - alturaCodigo
  const alturaBarras = barras
    ? Math.min(ALTURA_BARRAS.maxima, Math.max(ALTURA_BARRAS.minima, sobra - 1))
    : 0
  const total = alturaTextos + alturaCodigo + (barras ? alturaBarras + 1 : 0)
  if (total > modelo.altura - BORDA) {
    avisos.push('Nem tudo cabe na altura. Aumente a etiqueta, diminua a letra ou tire um campo.')
  }

  const elementos: Elemento[] = []
  let y = Math.max((modelo.altura - total) / 2, 0.5)
  const escrever = (texto: string, tamanho: number, negrito: boolean) => {
    elementos.push({ tipo: 'texto', texto, y, tamanho, negrito })
    y += alturaLinha(tamanho)
  }
  for (const { texto, tamanho, negrito } of textos) escrever(texto, tamanho, negrito)

  if (barras) {
    const largura = Math.min(util / (barras.modulos.length + 2 * ZONA_LIVRE), BARRA_MAXIMA)
    if (largura < BARRA_MINIMA) {
      avisos.push(
        'As barras ficaram muito finas e o leitor pode não ler. Aumente a largura da etiqueta.',
      )
    }
    const inicio = (modelo.largura - barras.modulos.length * largura) / 2
    y += 0.5
    for (const trecho of barras.modulos.matchAll(/1+/g)) {
      elementos.push({
        tipo: 'barra',
        x: inicio + trecho.index * largura,
        y,
        largura: trecho[0].length * largura,
        altura: alturaBarras,
      })
    }
    y += alturaBarras + 0.5
  }
  if (codigo) escrever(codigo, base * 0.85, false)

  return { elementos, avisos }
}

/** As mesmas regras do servidor, para a prévia não desenhar um modelo impossível. */
export function errosDoModelo(modelo: ModeloEtiquetaEntrada): string[] {
  const erros: string[] = []
  const conferir = (valor: number, nome: string, minimo: number, maximo: number) => {
    if (!(valor >= minimo && valor <= maximo)) {
      erros.push(`${nome}: use de ${minimo} a ${maximo}.`)
    }
  }
  const emA4 = modelo.folha === 'A4'
  if (!modelo.nome.trim()) erros.push('Informe o nome do modelo.')
  conferir(modelo.largura, 'Largura', 20, 210)
  conferir(modelo.altura, 'Altura', 10, 297)
  conferir(modelo.colunas, 'Colunas', 1, 10)
  if (emA4) conferir(modelo.linhas, 'Linhas', 1, 30)
  conferir(modelo.margemSuperior, 'Margem de cima', 0, 50)
  conferir(modelo.margemEsquerda, 'Margem da esquerda', 0, 50)
  conferir(modelo.espacoHorizontal, 'Espaço entre colunas', 0, 20)
  conferir(modelo.espacoVertical, 'Espaço entre linhas', 0, 20)
  conferir(modelo.fonte, 'Tamanho da letra', 5, 24)
  if (
    !modelo.mostrarNome &&
    !modelo.mostrarPreco &&
    !modelo.mostrarBarras &&
    !modelo.mostrarCodigo
  ) {
    erros.push('Deixe ao menos o nome, o preço, o código ou as barras.')
  }
  const { largura, altura, colunas, linhas } = modelo
  const usado = (tamanho: number, quantos: number, espaco: number, margem: number) =>
    tamanho * quantos + espaco * (quantos - 1) + margem
  if (
    erros.length === 0 &&
    emA4 &&
    (usado(largura, colunas, modelo.espacoHorizontal, modelo.margemEsquerda) > 210.001 ||
      usado(altura, linhas, modelo.espacoVertical, modelo.margemSuperior) > 297.001)
  ) {
    erros.push('As etiquetas não cabem na folha A4 (210 x 297 mm).')
  }
  return erros
}

/** Onde cada etiqueta cai: página e canto de cima à esquerda, em milímetros. */
export function posicionar(modelo: ModeloEtiquetaEntrada, quantas: number, comecarNa: number) {
  const porPagina = modelo.colunas * (modelo.folha === 'A4' ? modelo.linhas : 1)
  // Só a folha A4 se reaproveita pela metade.
  const pular = modelo.folha === 'A4' ? Math.min(Math.max(comecarNa, 1), porPagina) - 1 : 0
  return Array.from({ length: quantas }, (_, i) => {
    const posicao = i + pular
    const naPagina = posicao % porPagina
    return {
      pagina: Math.floor(posicao / porPagina),
      x: modelo.margemEsquerda + (naPagina % modelo.colunas) * (modelo.largura + modelo.espacoHorizontal),
      y:
        modelo.margemSuperior +
        Math.floor(naPagina / modelo.colunas) * (modelo.altura + modelo.espacoVertical),
    }
  })
}

let contexto: CanvasRenderingContext2D | null | undefined

/** Mede com Helvetica, a letra do PDF. */
export const medirTexto: Medir = (texto, tamanho, negrito) => {
  contexto ??= document.createElement('canvas').getContext('2d')
  if (!contexto) return texto.length * tamanho * 0.55
  contexto.font = `${negrito ? 'bold ' : ''}100px Helvetica, Arial, sans-serif`
  return (contexto.measureText(texto).width / 100) * tamanho
}

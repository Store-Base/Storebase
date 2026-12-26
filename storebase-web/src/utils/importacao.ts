import { readSheet } from 'read-excel-file/browser'
import writeXlsxFile from 'write-excel-file/browser'
import { AZUL } from './pdf/comum'

type Coluna = Exclude<keyof LinhaPlanilha, 'linha'>

export type LinhaPlanilha = {
  /** Número da linha na planilha, para achar o erro. */
  linha: number
  referencia: string
  nome: string
  precoVenda: string
  custo: string
  categoria: string
  marca: string
  codigoBarras: string
  estoque: string
  estoqueMinimo: string
  ncm: string
  cest: string
  tamanho: string
  cor: string
}

/** Na ordem da planilha modelo. O primeiro nome é o do modelo; os outros também são aceitos. */
export const COLUNAS: [Coluna, string[]][] = [
  ['referencia', ['Referência', 'Código', 'SKU']],
  ['nome', ['Nome', 'Produto', 'Descrição']],
  ['precoVenda', ['Preço de venda', 'Preço', 'Pedido de venda']],
  ['custo', ['Custo', 'Preço de custo']],
  ['categoria', ['Categoria']],
  ['marca', ['Marca']],
  ['codigoBarras', ['Código de barras', 'EAN', 'GTIN']],
  ['estoque', ['Estoque', 'Quantidade']],
  ['estoqueMinimo', ['Estoque mínimo', 'Mínimo']],
  ['ncm', ['NCM']],
  ['cest', ['CEST']],
  ['tamanho', ['Tamanho']],
  ['cor', ['Cor']],
]

const NUMERICAS: Coluna[] = ['precoVenda', 'custo', 'estoque', 'estoqueMinimo']

export function normalizar(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/\(.*\)|\*/g, '')
    .trim()
    .toLowerCase()
}

/** Lê .xlsx ou .csv. A primeira linha tem os títulos das colunas. */
export async function lerPlanilha(arquivo: File): Promise<LinhaPlanilha[]> {
  const celulas: unknown[][] = /\.csv$/i.test(arquivo.name)
    ? lerCsv(await lerTexto(arquivo))
    : await readSheet(arquivo)
  const [titulos = [], ...linhas] = celulas
  const posicoes = new Map<Coluna, number>()
  titulos.forEach((titulo, i) => {
    const nome = normalizar(String(titulo ?? ''))
    const coluna = COLUNAS.find(([, nomes]) => nomes.some((outro) => normalizar(outro) === nome))
    if (coluna && !posicoes.has(coluna[0])) posicoes.set(coluna[0], i)
  })
  if (!posicoes.has('referencia')) {
    throw new Error('A primeira linha precisa ter a coluna "Referência". Use a planilha modelo.')
  }

  return linhas.flatMap((celulasDaLinha, i) => {
    const linha = { linha: i + 2 } as LinhaPlanilha
    for (const [coluna] of COLUNAS) {
      const posicao = posicoes.get(coluna)
      const celula = posicao === undefined ? '' : celulasDaLinha[posicao]
      linha[coluna] = texto(celula, NUMERICAS.includes(coluna))
    }
    // Linha em branco no meio ou no fim não é um produto.
    return COLUNAS.some(([coluna]) => linha[coluna]) ? [linha] : []
  })
}

/** O número do Excel vai no formato brasileiro, para 1,234 não virar mil duzentos e trinta e quatro. */
function texto(celula: unknown, numerica: boolean): string {
  if (celula === null || celula === undefined) return ''
  if (typeof celula === 'number' && numerica) {
    return String(Math.round(celula * 100) / 100).replace('.', ',')
  }
  return String(celula).trim()
}

/** O Excel em português costuma gravar o CSV em Windows-1252, e não em UTF-8. */
export async function lerTexto(arquivo: File): Promise<string> {
  const bytes = await arquivo.arrayBuffer()
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(bytes)
  } catch {
    return new TextDecoder('windows-1252').decode(bytes)
  }
}

/** Separado por ponto e vírgula ou por vírgula, com aspas em volta do que tiver o separador. */
export function lerCsv(conteudo: string): string[][] {
  const primeira = conteudo.split('\n', 1)[0]
  const separador = primeira.includes(';') ? ';' : primeira.includes('\t') ? '\t' : ','
  const linhas: string[][] = []
  let linha: string[] = []
  let campo = ''
  let aspas = false
  for (let i = 0; i < conteudo.length; i++) {
    const letra = conteudo[i]
    if (aspas) {
      if (letra !== '"') campo += letra
      else if (conteudo[i + 1] === '"') campo += conteudo[++i]
      else aspas = false
    } else if (letra === '"' && campo === '') aspas = true
    else if (letra === separador) {
      linha.push(campo)
      campo = ''
    } else if (letra === '\n') {
      linhas.push([...linha, campo])
      linha = []
      campo = ''
    } else if (letra !== '\r') campo += letra
  }
  if (campo || linha.length > 0) linhas.push([...linha, campo])
  return linhas
}

export async function baixarModelo(): Promise<void> {
  const exemplo: Record<Coluna, string> = {
    referencia: 'CAM-001',
    nome: 'Camiseta básica',
    precoVenda: '39,90',
    custo: '18,00',
    categoria: 'Roupas',
    marca: 'Marca X',
    codigoBarras: '',
    estoque: '10',
    estoqueMinimo: '3',
    ncm: '',
    cest: '',
    tamanho: 'M',
    cor: 'Azul',
  }
  await writeXlsxFile([
    {
      sheet: 'Produtos',
      data: [
        COLUNAS.map(([, [value]]) => ({
          value,
          fontWeight: 'bold' as const,
          textColor: '#ffffff',
          backgroundColor: AZUL,
        })),
        COLUNAS.map(([coluna]) => ({ value: exemplo[coluna] })),
      ],
      columns: COLUNAS.map(() => ({ width: 18 })),
      stickyRowsCount: 1,
    },
  ]).toFile('modelo-de-produtos.xlsx')
}

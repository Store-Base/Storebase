/** Fonte oficial: dados abertos da Série Histórica de Preços de Combustíveis da ANP (CSV separado por ;). */
export const FONTE_ANP = 'https://www.gov.br/anp/pt-br/centrais-de-conteudo/dados-abertos/serie-historica-de-precos-de-combustiveis'
export const LIMITE_CSV = 150 * 1024 * 1024

export interface FiltroAnp {
  uf: string
  cidade: string
  produto: string
  inicio: string
  fim: string
}
export interface PostoAnp {
  cnpj: string
  nome: string
  endereco: string
  bandeira: string
  data: string
  preco: number
  unidade: 'L' | 'm³'
}
export interface ResultadoAnp {
  postos: PostoAnp[]
  coletas: number
  ignoradas: number
  media: number | null
  minimo: number | null
  maximo: number | null
  primeira: string | null
  ultima: string | null
  unidade: 'L' | 'm³'
}

export function normalizarAnp(s: string) {
  return s.normalize('NFKD').replace(/\p{M}/gu, '').replace(/^\uFEFF/, '').trim().replace(/\s+/g, ' ').toUpperCase()
}

/** Parser incremental com aspas, aspas duplas escapadas e CRLF, inclusive entre os blocos de bytes. */
class Csv {
  private campos: string[] = []
  private campo = ''
  private estado: 'normal' | 'aspas' | 'fechada' = 'normal'
  private cr = false
  private receber: (campos: string[]) => void

  constructor(receber: (campos: string[]) => void) { this.receber = receber }

  private adicionar(c: string) {
    this.campo += c
    if (this.campo.length > 16000) throw new Error('Campo muito longo no CSV.')
  }
  private fecharCampo() {
    this.campos.push(this.campo)
    if (this.campos.length > 100) throw new Error('Colunas demais no CSV.')
    this.campo = ''
    this.estado = 'normal'
  }
  private fecharLinha() {
    this.fecharCampo()
    if (this.campos.some((c) => c.trim())) this.receber(this.campos)
    this.campos = []
  }
  alimentar(texto: string) {
    for (const c of texto) {
      if (this.cr) {
        this.cr = false
        if (c === '\n') continue
      }
      if (this.estado === 'aspas') {
        if (c === '"') this.estado = 'fechada'
        else this.adicionar(c)
      } else if (this.estado === 'fechada' && c === '"') {
        this.adicionar('"')
        this.estado = 'aspas'
      } else if (c === ';') {
        this.fecharCampo()
      } else if (c === '\r' || c === '\n') {
        this.fecharLinha()
        this.cr = c === '\r'
      } else if (this.estado === 'fechada') {
        if (c !== ' ' && c !== '\t') throw new Error('Aspas inválidas no CSV.')
      } else if (c === '"' && !this.campo.length) {
        this.estado = 'aspas'
      } else {
        this.adicionar(c)
      }
    }
  }
  finalizar() {
    if (this.estado === 'aspas') throw new Error('CSV incompleto: aspas não fechadas.')
    if (this.campos.length || this.campo.length || this.estado === 'fechada') this.fecharLinha()
  }
}

function isoData(s: string): string | null {
  const br = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(s.trim())
  const iso = br ? br[3] + '-' + br[2] + '-' + br[1] : s.trim()
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) return null
  const d = new Date(iso + 'T00:00:00Z')
  return Number.isFinite(d.getTime()) && d.toISOString().slice(0, 10) === iso ? iso : null
}

function valor(s: string): number | null {
  if (!/^\d+(?:[,.]\d{1,4})?$/.test(s.trim())) return null
  const p = Number(s.trim().replace(',', '.'))
  return p > 0 && p <= 1000 ? p : null
}

function unidade(s: string): 'L' | 'm³' | null {
  const u = normalizarAnp(s).replace(/\s+/g, '')
  if (u.endsWith('/L') || u.includes('LITRO') || u === 'L') return 'L'
  if (u.includes('M3') || u.includes('METROCUBICO')) return 'm³'
  return null
}

const OBRIGATORIAS = ['ESTADO - SIGLA', 'MUNICIPIO', 'REVENDA', 'CNPJ DA REVENDA', 'PRODUTO', 'DATA DA COLETA', 'VALOR DE VENDA', 'UNIDADE DE MEDIDA']

function coletor(filtro: FiltroAnp) {
  const cidade = normalizarAnp(filtro.cidade)
  const uf = normalizarAnp(filtro.uf)
  const produto = normalizarAnp(filtro.produto)
  const un = produto === 'GNV' ? 'm³' : 'L'
  const postos = new Map<string, PostoAnp>()
  let colunas: Map<string, number> | null = null
  let coletas = 0, ignoradas = 0, primeira: string | null = null, ultima: string | null = null
  function receber(campos: string[]) {
    if (!colunas) {
      colunas = new Map(campos.map((c, i) => [normalizarAnp(c), i]))
      if (!OBRIGATORIAS.every((c) => colunas?.has(c))) throw new Error('Cabeçalho incompatível. Use o CSV de preços de revenda da ANP, separado por ponto e vírgula.')
      return
    }
    const ler = (c: string) => (campos[colunas?.get(c) ?? -1] ?? '').trim()
    if (normalizarAnp(ler('ESTADO - SIGLA')) !== uf || normalizarAnp(ler('MUNICIPIO')) !== cidade ||
        normalizarAnp(ler('PRODUTO')) !== produto) return
    const data = isoData(ler('DATA DA COLETA'))
    if (!data) { ignoradas++; return }
    if (data < filtro.inicio || data > filtro.fim) return
    const preco = valor(ler('VALOR DE VENDA'))
    const cnpj = ler('CNPJ DA REVENDA').replace(/\D/g, '')
    const nome = ler('REVENDA')
    if (preco === null || cnpj.length !== 14 || !nome || unidade(ler('UNIDADE DE MEDIDA')) !== un) {
      ignoradas++
      return
    }
    coletas++
    if (!primeira || data < primeira) primeira = data
    if (!ultima || data > ultima) ultima = data
    const anterior = postos.get(cnpj)
    if (anterior && anterior.data > data) return
    postos.set(cnpj, { cnpj, nome, data, preco, unidade: un, bandeira: ler('BANDEIRA'),
      endereco: [ler('NOME DA RUA'), ler('NUMERO RUA'), ler('BAIRRO'), ler('MUNICIPIO'), uf, ler('CEP')].filter(Boolean).join(', ') })
  }
  function resultado(): ResultadoAnp {
    if (!colunas) throw new Error('O arquivo CSV está vazio.')
    const lista = [...postos.values()].sort((a, b) => a.preco - b.preco || a.nome.localeCompare(b.nome))
    const media = lista.length ? lista.reduce((s, p) => s + p.preco, 0) / lista.length : null
    return { postos: lista, coletas, ignoradas, media, minimo: lista[0]?.preco ?? null, maximo: lista.at(-1)?.preco ?? null, primeira, ultima, unidade: un }
  }
  return { receber, resultado }
}

class CodificacaoError extends Error {}

async function lerArquivo(arquivo: Blob, filtro: FiltroAnp, codificacao: string, sinal?: AbortSignal, progresso?: (n: number) => void) {
  const c = coletor(filtro)
  const csv = new Csv(c.receber)
  const dec = new TextDecoder(codificacao, { fatal: codificacao === 'utf-8' })
  const leitor = arquivo.stream().getReader()
  let lidos = 0
  function decodificar(bytes?: Uint8Array, stream = false) {
    try { return dec.decode(bytes, { stream }) } catch { throw new CodificacaoError('Codificação inválida.') }
  }
  try {
    while (true) {
      if (sinal?.aborted) throw new DOMException('Cancelada', 'AbortError')
      const { done, value } = await leitor.read()
      if (done) break
      csv.alimentar(decodificar(value, true))
      lidos += value.byteLength
      progresso?.(Math.min(99, Math.floor(lidos / arquivo.size * 100)))
    }
    csv.alimentar(decodificar())
    csv.finalizar()
    progresso?.(100)
    return c.resultado()
  } finally {
    await leitor.cancel().catch(() => {})
    leitor.releaseLock()
  }
}

/** Não envia o arquivo ao servidor. Lê por blocos e tenta Windows-1252 se não for UTF-8. */
export async function analisarCsvAnp(arquivo: Blob, filtro: FiltroAnp, sinal?: AbortSignal, progresso?: (n: number) => void) {
  if (!arquivo.size || arquivo.size > LIMITE_CSV) throw new Error('Escolha um CSV de até 150 MB.')
  if (!filtro.uf || !filtro.cidade.trim() || !filtro.produto || !isoData(filtro.inicio) || !isoData(filtro.fim) || filtro.inicio > filtro.fim)
    throw new Error('Confira UF, município, combustível e período.')
  try {
    return await lerArquivo(arquivo, filtro, 'utf-8', sinal, progresso)
  } catch (e) {
    if (!(e instanceof CodificacaoError)) throw e
    progresso?.(0)
    return lerArquivo(arquivo, filtro, 'windows-1252', sinal, progresso)
  }
}

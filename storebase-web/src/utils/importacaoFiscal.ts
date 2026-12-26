import { readSheet } from 'read-excel-file/browser'
import writeXlsxFile from 'write-excel-file/browser'
import type { LinhaFiscal, TipoPlanilhaFiscal } from '../types/impostos'
import { lerCsv, lerTexto, normalizar } from './importacao'
import { AZUL } from './pdf/comum'

/** Campo que o servidor espera, título no modelo e exemplo. */
type Coluna = [campo: string, titulo: string, exemplo: string]

export const PLANILHAS_FISCAIS: Record<TipoPlanilhaFiscal, { nome: string; colunas: Coluna[] }> = {
  MATRIZ: {
    nome: 'Matriz tributária',
    colunas: [
      ['ncm', 'NCM', '22021000'],
      ['uf', 'UF', 'PR'],
      ['ibge', 'Código IBGE', ''],
      ['inicio', 'Início', '01/01/2027'],
      ['fim', 'Fim', ''],
      ['cst', 'CST IBS CBS', '000'],
      ['cclasstrib', 'cClassTrib', '000001'],
      ['cbs', 'CBS', '0'],
      ['ibsuf', 'IBS UF', '0'],
      ['ibsmun', 'IBS município', '0'],
      ['reducao', 'Redução', '0'],
      ['is', 'IS', '0'],
      ['isunidade', 'IS por unidade', '0'],
      ['csticms', 'CST ICMS', '00'],
      ['icms', 'ICMS', '18'],
      ['cstipi', 'CST IPI', ''],
      ['ipi', 'IPI', '0'],
      ['reducaoicms', 'Redução ICMS', '0'],
      ['mva', 'MVA', '0'],
      ['icmsst', 'ICMS ST', '0'],
    ],
  },
  DIFAL: {
    nome: 'Alíquotas internas por UF',
    colunas: [
      ['uf', 'UF', 'PR'],
      ['ncm', 'NCM', '2202'],
      ['interna', 'Alíquota interna', '19,5'],
      ['fcp', 'FCP', '0'],
      ['fonte', 'Fonte', 'Exemplo: confira na SEFAZ'],
      ['conferido', 'Conferido em', ''],
    ],
  },
  BENEFICIO: {
    nome: 'Benefícios fiscais',
    colunas: [
      ['uf', 'UF', 'PR'],
      ['ncm', 'NCM', ''],
      ['codigo', 'Código', ''],
      ['descricao', 'Descrição', 'Exemplo de redução'],
      ['tipo', 'Tipo', 'REDUCAO_BASE'],
      ['percentual', 'Percentual', '10'],
      ['baselegal', 'Base legal', 'Exemplo: informe a lei'],
      ['inicio', 'Início', '01/01/2027'],
      ['fim', 'Fim', ''],
    ],
  },
}

export async function lerPlanilhaFiscal(
  arquivo: File,
  tipo: TipoPlanilhaFiscal,
): Promise<LinhaFiscal[]> {
  const celulas: unknown[][] = /\.csv$/i.test(arquivo.name)
    ? lerCsv(await lerTexto(arquivo))
    : await readSheet(arquivo)
  const [titulos = [], ...linhas] = celulas
  const colunas = PLANILHAS_FISCAIS[tipo].colunas
  const posicoes = titulos.map((titulo) => {
    const nome = normalizar(String(titulo ?? ''))
    return colunas.find(([, outro]) => normalizar(outro) === nome)?.[0]
  })
  if (!posicoes.includes('uf')) {
    throw new Error('A primeira linha precisa ter a coluna "UF". Use a planilha modelo.')
  }
  return linhas.flatMap((celulasDaLinha, i) => {
    const campos: Record<string, string> = {}
    posicoes.forEach((campo, posicao) => {
      if (campo) campos[campo] = texto(celulasDaLinha[posicao])
    })
    return Object.values(campos).some(Boolean) ? [{ linha: i + 2, campos }] : []
  })
}

function texto(celula: unknown): string {
  if (celula === null || celula === undefined) return ''
  // A data do Excel vem em UTC; o servidor aceita aaaa-mm-dd.
  if (celula instanceof Date) return celula.toISOString().slice(0, 10)
  if (typeof celula === 'number') return String(celula).replace('.', ',')
  return String(celula).trim()
}

export async function baixarModeloFiscal(tipo: TipoPlanilhaFiscal): Promise<void> {
  const { nome, colunas } = PLANILHAS_FISCAIS[tipo]
  await writeXlsxFile([
    {
      sheet: 'Modelo',
      data: [
        colunas.map(([, value]) => ({
          value,
          fontWeight: 'bold' as const,
          textColor: '#ffffff',
          backgroundColor: AZUL,
        })),
        colunas.map(([, , value]) => ({ value })),
      ],
      columns: colunas.map(() => ({ width: 18 })),
      stickyRowsCount: 1,
    },
  ]).toFile(`modelo-${nome.toLowerCase().replace(/\s+/g, '-')}.xlsx`)
}

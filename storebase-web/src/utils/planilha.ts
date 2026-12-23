import writeXlsxFile, { type CellObject, type Row } from 'write-excel-file/browser'
import type { Emissao, RelatorioPdf, SecaoPdf } from './pdf/relatorio'
import { formatarDocumento } from './documento'
import { formatarDataHora } from './formatadores'
import { AZUL } from './pdf/comum'

const CLARO = '#f1f4f8'
const LARGURA_MINIMA = 10
const LARGURA_MAXIMA = 60

/** Uma aba com o resumo e uma por seção, com os números e as datas como valores do Excel. */
export async function baixarPlanilha(
  arquivo: string,
  { titulo, recorte, indicadores, grafico, secoes, observacao }: RelatorioPdf,
  { emitente, emissor }: Emissao,
): Promise<void> {
  const resumo: Row[] = [
    [{ value: titulo, fontWeight: 'bold', fontSize: 14, textColor: AZUL }],
    [recorte],
    [emitente ? `${emitente.razaoSocial}, CNPJ ${formatarDocumento(emitente.cnpj)}` : 'StoreBase'],
    [`Emitido em ${formatarDataHora(new Date().toISOString())} por ${emissor}`],
    [],
    ...indicadores.map(({ nome, valor, detalhe }) => [nome, comoNumero(valor), detalhe]),
    ...(observacao ? [[], [observacao]] : []),
  ]
  const abas: SecaoPdf[] = grafico
    ? [
        {
          titulo: grafico.titulo,
          colunas: [{ titulo: 'Período' }, { titulo: 'Valor', numerica: true }],
          linhas: grafico.pontos.map(({ nome, valor }) => [nome, `R$ ${valor.toFixed(2).replace('.', ',')}`]),
        },
        ...secoes,
      ]
    : secoes

  await writeXlsxFile([
    { sheet: 'Resumo', data: resumo, columns: [{ width: 34 }, { width: 20 }, { width: 44 }] },
    ...abas.map(montarAba),
  ]).toFile(`${arquivo}.xlsx`)
}

function montarAba({ titulo, colunas, linhas, detalhes, total, vazio }: SecaoPdf) {
  const sheet = nomeDaAba(titulo)
  if (linhas.length === 0) {
    return { sheet, data: [[vazio ?? 'Nenhum registro no período.']], columns: [{ width: 44 }] }
  }
  // O que o PDF escreve embaixo do valor, na mesma célula, vai para uma coluna própria.
  const notas = [...linhas, ...(total ? [total] : [])].map((linha) =>
    linha
      .flatMap((texto, i) => (colunas[i].numerica ? texto.split('\n').slice(1) : []))
      .join(' '),
  )
  const comNotas = notas.some(Boolean)
  const titulos = [
    ...colunas.map((coluna) => coluna.titulo),
    ...(comNotas ? ['Observação'] : []),
    ...(detalhes ? ['Detalhes'] : []),
  ]
  const textos = linhas.map((linha, i) => [
    ...linha,
    ...(comNotas ? [notas[i]] : []),
    ...(detalhes ? [detalhes[i]] : []),
  ])
  const montarLinha = (textosDaLinha: string[]): CellObject[] =>
    textosDaLinha.map((texto, i) =>
      colunas[i]?.numerica ? comoNumero(texto.split('\n')[0]) : comoTexto(texto),
    )

  return {
    sheet,
    data: [
      titulos.map((value, i) => ({
        value,
        fontWeight: 'bold' as const,
        textColor: '#ffffff',
        backgroundColor: AZUL,
        align: colunas[i]?.numerica ? ('right' as const) : ('left' as const),
      })),
      ...textos.map(montarLinha),
      ...(total
        ? [
            montarLinha([...total, ...(comNotas ? [notas[linhas.length]] : [])]).map((celula) => ({
              ...celula,
              fontWeight: 'bold' as const,
              backgroundColor: CLARO,
            })),
          ]
        : []),
    ],
    columns: titulos.map((nome, i) => ({
      width: larguraPara([nome, ...textos.map((linha) => linha[i]), total?.[i] ?? '']),
    })),
    stickyRowsCount: 1,
    // Sem a linha do total, para ela não ser filtrada nem ordenada junto.
    autoFilter: {
      from: { row: 1, column: 1 },
      to: { row: linhas.length + 1, column: titulos.length },
    },
  }
}

/** Lê "R$ 1.234,56", "- R$ 5,00", "12,5%" ou "30". O que não for número fica como texto. */
function comoNumero(texto: string): CellObject {
  const limpo = texto.replace(/\s/g, '')
  const partes = /^([+-]?)(R\$)?([+-]?)(\d{1,3}(?:\.\d{3})+|\d+)(,\d+)?(%?)$/.exec(limpo)
  if (!partes) return { value: texto === '-' ? '' : texto, align: 'right' }
  const [, sinal, moeda, sinalInterno, inteiro, decimal = '', percentual] = partes
  const absoluto = Number(inteiro.replaceAll('.', '') + decimal.replace(',', '.'))
  const valor = sinal === '-' || sinalInterno === '-' ? -absoluto : absoluto
  if (moeda) return { value: valor, format: '"R$" #,##0.00' }
  // Arredondado para 12,34% não virar 0,12340000000000001.
  if (percentual) return { value: Number((valor / 100).toFixed(6)), format: '0.00%' }
  return { value: valor, format: decimal ? '#,##0.00' : '#,##0' }
}

/** A data vira data, para o Excel ordenar; o resto é texto, para o código não perder os zeros. */
function comoTexto(texto: string): CellObject {
  const partes = /^(\d{2})\/(\d{2})\/(\d{4})(?:,? (\d{2}):(\d{2}))?$/.exec(texto)
  if (!partes) return { value: texto, wrap: texto.includes('\n') }
  const [dia, mes, ano, hora = 0, minuto = 0] = partes.slice(1).map((parte) => Number(parte ?? 0))
  return {
    // A biblioteca lê a data em UTC.
    value: new Date(Date.UTC(ano, mes - 1, dia, hora, minuto)),
    format: partes[4] ? 'dd/mm/yyyy hh:mm' : 'dd/mm/yyyy',
    align: 'left',
  }
}

function larguraPara(textos: string[]): number {
  const maior = textos.reduce(
    (atual, texto) => texto.split('\n').reduce((n, linha) => Math.max(n, linha.length), atual),
    LARGURA_MINIMA,
  )
  // A folga é da seta do filtro.
  return Math.min(maior + 4, LARGURA_MAXIMA)
}

/** O Excel aceita até 31 letras e recusa alguns símbolos. */
function nomeDaAba(titulo: string): string {
  return titulo.replace(/[\\/?*[\]:]/g, ' ').slice(0, 31).trim()
}

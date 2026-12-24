import type { ContaPlano, TipoEscolhido } from '../types/plano'

export function nomeConta({ codigo, nome }: ContaPlano): string {
  return `${codigo} ${nome}`
}

/** A árvore em ordem de leitura, cada conta com o seu nível. */
export function emArvore(contas: ContaPlano[]): { conta: ContaPlano; nivel: number }[] {
  const descer = (paiId: number | null, nivel: number): { conta: ContaPlano; nivel: number }[] =>
    contas
      .filter((conta) => conta.paiId === paiId)
      .sort((a, b) => a.codigo - b.codigo)
      .flatMap((conta) => [{ conta, nivel }, ...descer(conta.id, nivel + 1)])
  return descer(null, 0)
}

/** Os tipos que podem ser escolhidos, agrupados pelo número; o já gravado aparece mesmo inativo. */
export function opcoesDeTipo(contas: ContaPlano[], atual?: number | null) {
  return emArvore(contas)
    .filter(({ conta }) => !conta.grupo && (conta.ativo || conta.id === atual))
    .map(({ conta }) => ({ valor: String(conta.id), texto: nomeConta(conta) }))
}

/** "2026-12" vira "dez/2026". */
export function formatarMes(mes: string): string {
  const [ano, numero] = mes.split('-')
  const nomes = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez']
  return `${nomes[Number(numero) - 1]}/${ano}`
}

export function mesAtual(mesesAtras = 0): string {
  const hoje = new Date()
  const data = new Date(hoje.getFullYear(), hoje.getMonth() - mesesAtras, 1)
  return `${data.getFullYear()}-${String(data.getMonth() + 1).padStart(2, '0')}`
}

/** Quantos meses antes do atual fica um AAAA-MM; negativo para os que vêm. */
export function mesesAtras(mes: string): number {
  const [ano, numero] = mes.split('-').map(Number)
  const hoje = new Date()
  return (hoje.getFullYear() - ano) * 12 + hoje.getMonth() + 1 - numero
}

export const SEM_TIPO: TipoEscolhido = { planoContaId: null, competencia: '' }

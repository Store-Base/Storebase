import type { Localizacao, NomesLocalizacao } from '../types'

export const NOMES_PADRAO: NomesLocalizacao = {
  corredor: 'Corredor',
  prateleira: 'Prateleira',
  gaveta: 'Gaveta',
}

/** "Corredor 3 · Prateleira B". Vazio quando nada foi informado. */
export function textoLocal(local: Localizacao | null | undefined, nomes: NomesLocalizacao = NOMES_PADRAO): string {
  return (['corredor', 'prateleira', 'gaveta'] as const)
    .filter((campo) => local?.[campo])
    .map((campo) => `${nomes[campo]} ${local?.[campo]}`)
    .join(' · ')
}

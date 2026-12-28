import type { TomEtiqueta } from '../components/ui/Etiqueta'
import type { EtapaOrdem, OrdemServico, Prioridade, StatusOrdem } from '../types'

export const SITUACOES_ORDEM: Record<StatusOrdem, { texto: string; tom: TomEtiqueta }> = {
  ABERTA: { texto: 'Aberta', tom: 'info' },
  EM_ANDAMENTO: { texto: 'Em andamento', tom: 'roxo' },
  AGUARDANDO: { texto: 'Aguardando', tom: 'aviso' },
  PRONTA: { texto: 'Pronta', tom: 'sucesso' },
  ENTREGUE: { texto: 'Entregue', tom: 'neutro' },
  CANCELADA: { texto: 'Cancelada', tom: 'erro' },
}

export const PRIORIDADES: Record<Prioridade, string> = {
  BAIXA: 'Baixa',
  NORMAL: 'Normal',
  ALTA: 'Alta',
  URGENTE: 'Urgente',
}

/** A garantia vale até o fim do dia informado (AAAA-MM-DD). */
export function garantiaVale(ate: string | null): boolean {
  if (!ate) return false
  const hoje = new Date()
  const doisDigitos = (n: number) => String(n).padStart(2, '0')
  return ate >= `${hoje.getFullYear()}-${doisDigitos(hoje.getMonth() + 1)}-${doisDigitos(hoje.getDate())}`
}

/** A etapa em que a ordem aparece: a escolhida, se for da situação dela, ou a primeira da situação. */
export function etapaDa(ordem: OrdemServico, etapas: EtapaOrdem[]): EtapaOrdem | undefined {
  return (
    etapas.find((e) => e.id === ordem.etapaId && e.situacao === ordem.status) ??
    etapas.find((e) => e.situacao === ordem.status)
  )
}

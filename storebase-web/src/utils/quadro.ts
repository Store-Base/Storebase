import type { CartaoTarefa, Prioridade } from '../types/quadro'
import type { TomEtiqueta } from '../components/ui'
import { dataIso } from './datas'

export const PRIORIDADES: Record<Prioridade, { nome: string; tom: TomEtiqueta }> = {
  BAIXA: { nome: 'Baixa', tom: 'neutro' },
  NORMAL: { nome: 'Normal', tom: 'info' },
  ALTA: { nome: 'Alta', tom: 'aviso' },
  URGENTE: { nome: 'Urgente', tom: 'erro' },
}

/** Os concluídos há mais tempo ficam escondidos até pedir. */
const DIAS_VISIVEIS = 30

export interface FiltroQuadro {
  busca: string
  pessoa: number | null
  etiqueta: number | null
  prioridade: Prioridade | ''
  prazo: '' | 'atrasados' | 'hoje' | 'semana' | 'sem'
  antigos: boolean
}

export const SEM_FILTRO: FiltroQuadro = {
  busca: '',
  pessoa: null,
  etiqueta: null,
  prioridade: '',
  prazo: '',
  antigos: false,
}

export const hojeIso = () => dataIso(new Date())

export function atrasado(c: Pick<CartaoTarefa, 'data' | 'concluida'>, hoje: string): boolean {
  return !c.concluida && c.data !== null && c.data < hoje
}

const simples = (texto: string) => texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase()

export function filtrar(cartoes: CartaoTarefa[], f: FiltroQuadro, agora = new Date()): CartaoTarefa[] {
  const hoje = dataIso(agora)
  const semana = dataIso(new Date(agora.getFullYear(), agora.getMonth(), agora.getDate() + 7))
  const limite = new Date(agora.getFullYear(), agora.getMonth(), agora.getDate() - DIAS_VISIVEIS)
  const busca = simples(f.busca.trim())
  return cartoes.filter(
    (c) =>
      (!busca || simples(`${c.titulo} ${c.descricao ?? ''} ${c.vinculo ?? ''}`).includes(busca)) &&
      (f.pessoa === null || c.responsavelId === f.pessoa || c.pessoas.includes(f.pessoa)) &&
      (f.etiqueta === null || c.etiquetas.includes(f.etiqueta)) &&
      (!f.prioridade || c.prioridade === f.prioridade) &&
      (f.antigos || !c.concluidaEm || new Date(c.concluidaEm) >= limite) &&
      (!f.prazo ||
        (f.prazo === 'sem' && c.data === null) ||
        (f.prazo === 'atrasados' && atrasado(c, hoje)) ||
        (f.prazo === 'hoje' && c.data === hoje) ||
        (f.prazo === 'semana' && c.data !== null && c.data >= hoje && c.data <= semana)),
  )
}

/** O conteúdo do arquivo em Base64, sem o prefixo "data:". */
export function emBase64(arquivo: File): Promise<string> {
  return new Promise((resolver, falhar) => {
    const leitor = new FileReader()
    leitor.onload = () => resolver(String(leitor.result).split(',', 2)[1] ?? '')
    leitor.onerror = () => falhar(leitor.error)
    leitor.readAsDataURL(arquivo)
  })
}

export function quandoFoi(data: string): string {
  return new Date(data).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })
}

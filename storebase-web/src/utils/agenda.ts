import type { Tarefa, TipoVinculo } from '../types/agenda'
import type { CodigoTela } from '../types'
import { dataIso } from './datas'
import { formatarData } from './formatadores'

export const VINCULOS: Record<TipoVinculo, { nome: string; tela: CodigoTela; caminho: string }> = {
  CLIENTE: { nome: 'Cliente', tela: 'CLIENTES', caminho: '/clientes' },
  FORNECEDOR: { nome: 'Fornecedor', tela: 'FORNECEDORES', caminho: '/fornecedores' },
  ORDEM_SERVICO: { nome: 'Ordem de serviço', tela: 'ORDENS_SERVICO', caminho: '/ordens-servico' },
  CONTA_PAGAR: { nome: 'Conta a pagar', tela: 'CONTAS_PAGAR', caminho: '/pagar' },
  CONTA_RECEBER: { nome: 'Conta a receber', tela: 'CONTAS_RECEBER', caminho: '/receber' },
  VENDA: { nome: 'Pedido de venda', tela: 'VENDAS', caminho: '/vendas' },
  PEDIDO_COMPRA: { nome: 'Pedido de compra', tela: 'PEDIDOS_COMPRA', caminho: '/pedidos-compra' },
  ASSINATURA: { nome: 'Assinatura', tela: 'ASSINATURAS', caminho: '/assinaturas' },
}

export const AVISOS = [
  { valor: '', texto: 'Sem aviso' },
  { valor: '0', texto: 'Na hora' },
  { valor: '15', texto: '15 minutos antes' },
  { valor: '60', texto: '1 hora antes' },
  { valor: '1440', texto: '1 dia antes' },
  { valor: '2880', texto: '2 dias antes' },
  { valor: '10080', texto: '1 semana antes' },
]

export function quando({ data, hora }: Pick<Tarefa, 'data' | 'hora'>): string {
  return formatarData(data) + (hora ? ` às ${hora.slice(0, 5)}` : '')
}

/**
 * Abre o Google Agenda com a tarefa preenchida, para a pessoa salvar lá. É só um endereço: nada é sincronizado.
 * Sem o "Z" no fim, o Google entende a hora no fuso da agenda de quem abre. Com hora, dura 1 hora.
 */
export function linkGoogleAgenda(tarefa: Pick<Tarefa, 'titulo' | 'descricao' | 'vinculo' | 'data' | 'hora'>): string {
  const [ano, mes, dia] = tarefa.data.split('-').map(Number)
  const [hora, minuto] = (tarefa.hora ?? '00:00').split(':').map(Number)
  const inicio = new Date(ano, mes - 1, dia, hora, minuto)
  const fim = tarefa.hora
    ? new Date(ano, mes - 1, dia, hora + 1, minuto)
    : new Date(ano, mes - 1, dia + 1)
  const escrever = (momento: Date) => {
    const data = dataIso(momento).replaceAll('-', '')
    if (!tarefa.hora) return data
    const dois = (n: number) => String(n).padStart(2, '0')
    return `${data}T${dois(momento.getHours())}${dois(momento.getMinutes())}00`
  }
  const parametros = new URLSearchParams({
    action: 'TEMPLATE',
    text: tarefa.titulo,
    dates: `${escrever(inicio)}/${escrever(fim)}`,
  })
  const detalhes = [tarefa.descricao, tarefa.vinculo].filter(Boolean).join('\n')
  if (detalhes) parametros.set('details', detalhes)
  return `https://calendar.google.com/calendar/render?${parametros}`
}

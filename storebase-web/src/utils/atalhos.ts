import type { AcaoAtalho } from '../types'

/** Nome e tecla de fábrica de cada ação, iguais aos do servidor (model/Atalho.java). */
export const ACOES_ATALHO: { acao: AcaoAtalho; nome: string; padrao: string; onde: string }[] = [
  { acao: 'CONSULTA_PRECO', nome: 'Consultar preço', padrao: 'F4', onde: 'Qualquer tela' },
  { acao: 'BUSCA_GERAL', nome: 'Buscar em tudo', padrao: 'Ctrl+K', onde: 'Qualquer tela' },
  { acao: 'CALCULADORA', nome: 'Abrir a calculadora', padrao: 'Alt+K', onde: 'Qualquer tela' },
  { acao: 'VENDA_FINALIZAR', nome: 'Finalizar venda', padrao: 'F2', onde: 'Nova Venda e PDV' },
  { acao: 'VENDA_ESPERA', nome: 'Deixar venda em espera', padrao: 'F8', onde: 'Nova Venda e PDV' },
  { acao: 'PDV_BUSCAR', nome: 'Buscar produto', padrao: 'F3', onde: 'PDV' },
  { acao: 'PDV_QUANTIDADE', nome: 'Mudar a quantidade', padrao: 'F7', onde: 'PDV' },
  { acao: 'PDV_DESCONTO', nome: 'Dar desconto', padrao: 'F9', onde: 'PDV' },
  { acao: 'PDV_CLIENTE', nome: 'Escolher o cliente', padrao: 'F10', onde: 'PDV' },
  { acao: 'PDV_REMOVER_ITEM', nome: 'Cancelar item', padrao: 'Alt+R', onde: 'PDV' },
  { acao: 'PDV_CANCELAR_VENDA', nome: 'Cancelar a venda aberta', padrao: 'Alt+C', onde: 'PDV' },
  { acao: 'PDV_RETOMAR', nome: 'Retomar venda em espera', padrao: 'Alt+G', onde: 'PDV' },
]

/** As que o navegador ou o sistema não entregam à página, ou que fariam falta. Iguais às do servidor. */
const RESERVADAS = new Set([
  ...'ACFLNPRTVWXYZ'.split('').map((letra) => `Ctrl+${letra}`),
  'Alt+D',
  'Alt+E',
  'Alt+F',
])

const PERMITIDA = /^(F([1-46-9]|10)|(Ctrl|Alt)\+[A-Z0-9])$/

export function teclaPermitida(tecla: string): boolean {
  return PERMITIDA.test(tecla) && !RESERVADAS.has(tecla)
}

/** A tecla apertada, escrita como é gravada. Nulo para Shift, Ctrl ou Alt sozinhos. */
export function teclaDoEvento(evento: KeyboardEvent): string | null {
  if (['Control', 'Alt', 'Shift', 'Meta', 'AltGraph'].includes(evento.key)) return null
  // Pelo código físico: com Alt, alguns sistemas trocam a letra digitada.
  const letra = /^(Key|Digit)([A-Z0-9])$/.exec(evento.code)?.[2]
  const nome = letra ?? (evento.key.length === 1 ? evento.key.toUpperCase() : evento.key)
  const ctrl = evento.ctrlKey || evento.metaKey
  // Ctrl com Alt é o AltGr do teclado brasileiro: não é atalho.
  if (ctrl && evento.altKey) return null
  return `${ctrl ? 'Ctrl+' : ''}${evento.altKey ? 'Alt+' : ''}${evento.shiftKey ? 'Shift+' : ''}${nome}`
}

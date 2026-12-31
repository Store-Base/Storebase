import { http } from './http'

export type Tipo = 'MESA' | 'BALCAO' | 'RETIRADA'
export type Setor = 'COZINHA' | 'BAR' | 'BALCAO'
export type Preparo = 'PENDENTE' | 'PREPARANDO' | 'PRONTO' | 'ENTREGUE' | 'CANCELADO'
export interface Mesa { id: number; nome: string; lugares: number; ativo: boolean; revisao: number; comandaId: number | null }
export interface Produto { id: number; nome: string; codigo: string; preco: number; estoque: number }
export interface Cardapio extends Omit<Produto, 'id'> { produtoId: number; categoria: string; setor: Setor; ativo: boolean; produtoAtivo: boolean }
export interface Comanda {
  id: number; tipo: Tipo; mesaId: number | null; local: string; identificacao: string | null; status: 'ABERTA' | 'FECHADA' | 'CANCELADA';
  abertaEm: string; encerradaEm: string | null; vendaId: number | null; totalVenda: number | null; revisao: number; subtotal: number; motivo: string | null; vendaCancelada: boolean
}
export interface Fila { id: number; comandaId: number; local: string; nome: string; setor: Setor; quantidade: number; observacao: string | null; status: Preparo; pedidoEm: string }
export interface Item extends Omit<Fila, 'local'> { produtoId: number; preco: number; atualizadoEm: string; motivo: string | null }
export interface Detalhe { comanda: Comanda; itens: Item[] }
export interface Conferencia { revisao: number; subtotal: number; impostos: number; total: number }
const rota = '/restaurante'
export const mesas = async () => (await http.get<Mesa[]>(rota + '/mesas')).data
export const produtos = async () => (await http.get<Produto[]>(rota + '/produtos')).data
export const cardapio = async () => (await http.get<Cardapio[]>(rota + '/cardapio')).data
export const comandas = async (inicio: string, fim: string) => (await http.get<Comanda[]>(rota + '/comandas', { params: { inicio, fim } })).data
export const detalhe = async (id: number) => (await http.get<Detalhe>(rota + '/comandas/' + id)).data
export const salvarMesa = async (id: number | null, e: Omit<Mesa, 'id' | 'comandaId'>) => (id ? http.put(rota + '/mesas/' + id, e) : http.post(rota + '/mesas', e))
export const salvarCardapio = async (id: number, e: Pick<Cardapio, 'categoria' | 'setor' | 'ativo'>) => http.put(rota + '/cardapio/' + id, e)
export const abrir = async (e: { tipo: Tipo; mesaId: number | null; identificacao: string }) => (await http.post<Detalhe>(rota + '/comandas', e)).data
export const adicionar = async (id: number, e: { produtoId: number; quantidade: number; observacao: string; revisao: number }) => (await http.post<Detalhe>(rota + '/comandas/' + id + '/itens', e)).data
export const mudar = async (id: number, anterior: Preparo, destino: Preparo, motivo?: string) => http.put(rota + '/itens/' + id, { anterior, destino, motivo })
export const fila = async () => (await http.get<Fila[]>(rota + '/cozinha')).data
export const preparar = async (id: number, anterior: Preparo, destino: Preparo) => http.put(rota + '/cozinha/' + id, { anterior, destino })
export const cancelar = async (id: number, revisao: number, motivo: string) => (await http.post<Detalhe>(rota + '/comandas/' + id + '/cancelar', { revisao, motivo })).data
export const pagamentos = async () => (await http.get<{ codigo: string; nome: string }[]>(rota + '/pagamentos')).data
export const conferencia = async (id: number) => (await http.get<Conferencia>(rota + '/comandas/' + id + '/conferencia')).data
export const fechar = async (id: number, e: { revisao: number; formaPagamento: string; impostos: number; valorRecebido: number | null }) => (await http.post<Detalhe>(rota + '/comandas/' + id + '/fechar', e)).data

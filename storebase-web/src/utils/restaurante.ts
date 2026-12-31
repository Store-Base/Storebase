import type { Preparo } from '../services/restaurante'

export const SETORES = { COZINHA: 'Cozinha', BAR: 'Bar', BALCAO: 'Balcão' }
export const PREPAROS = { PENDENTE: 'Pendente', PREPARANDO: 'Em preparo', PRONTO: 'Pronto', ENTREGUE: 'Entregue', CANCELADO: 'Cancelado' }
export const PROXIMO: Partial<Record<Preparo, Preparo>> = { PENDENTE: 'PREPARANDO', PREPARANDO: 'PRONTO', PRONTO: 'ENTREGUE' }

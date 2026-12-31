import { http } from './http'
import type { Simulacao } from '../types/v45'

export type EstadoFornada = 'PROGRAMADA' | 'EM_PRODUCAO' | 'PRODUZIDA' | 'CANCELADA'
export type EstadoEncomenda = 'SOLICITADA' | 'CONFIRMADA' | 'EM_PRODUCAO' | 'PRONTA' | 'ENTREGUE' | 'CANCELADA'
export interface Fornada {
  id: number; receitaId: number | null; produtoId: number; produto: string; previstaEm: string; lotes: number; rendimentoPrevisto: number;
  observacao: string | null; status: EstadoFornada; producaoId: number | null; rendimentoReal: number | null; produzidaEm: string | null;
  validade: string | null; conferidaEm: string | null; conferencia: string | null; motivo: string | null; revisao: number
}
export interface Encomenda {
  id: number; orcamentoId: number; retiradaEm: string; descricao: string; personalizacao: string | null; status: EstadoEncomenda;
  entregueEm: string | null; motivo: string | null; revisao: number; comprador: string; statusOrcamento: string; versaoOrcamento: number;
  valorOrcamento: number; venceEm: string; vendaId: number | null; valorVenda: number | null; vendaCancelada: boolean
}
const f='/padaria/fornadas', e='/padaria/encomendas'
export const fornadas = async (inicio: string, fim: string) => (await http.get<Fornada[]>(f,{params:{inicio,fim}})).data
export const validades = async (ate:string) => (await http.get<Fornada[]>(f+'/validades',{params:{ate}})).data
export const simular = async (receitaId:number,lotes:number) => (await http.get<Simulacao>(f+'/simulacao',{params:{receitaId,lotes}})).data
export const programar = async (entrada:{receitaId:number;previstaEm:string;lotes:number;observacao:string}) => (await http.post<Fornada>(f,entrada)).data
export const moverFornada = async (id:number,revisao:number,destino:EstadoFornada,motivo?:string) => (await http.put<Fornada>(f+'/'+id+'/status',{revisao,destino,motivo})).data
export const produzir = async (id:number,revisao:number,rendimentoReal:number,validade:string) => (await http.post<Fornada>(f+'/'+id+'/produzir',{revisao,rendimentoReal,validade})).data
export const conferir = async (id:number,revisao:number,observacao:string) => (await http.post<Fornada>(f+'/'+id+'/conferencia',{revisao,observacao})).data
export const encomendas = async (inicio:string,fim:string) => (await http.get<Encomenda[]>(e,{params:{inicio,fim}})).data
export const reservar = async (entrada:{orcamentoId:number;retiradaEm:string;descricao:string;personalizacao:string}) => (await http.post<Encomenda>(e,entrada)).data
export const remarcar = async (id:number,revisao:number,entrada:{retiradaEm:string;descricao:string;personalizacao:string}) => (await http.put<Encomenda>(e+'/'+id,{revisao,...entrada})).data
export const moverEncomenda = async (id:number,revisao:number,destino:EstadoEncomenda,motivo?:string) => (await http.put<Encomenda>(e+'/'+id+'/status',{revisao,destino,motivo})).data

import { http } from './http'

export type Estado = 'MARCADO'|'CONFIRMADO'|'CHEGOU'|'INICIADO'|'FALTOU'|'CANCELADO'|'CONCLUIDO'
export type Pessoa = {id:number;nome:string}
export type Servico = Pessoa & {preco:number;minutos:number|null}
export type Item = {servicoId:number;nome:string;preco:number;minutos:number}
export interface Agendamento {
  id:number;clienteId:number;cliente:string;profissionalId:number;profissional:string;inicio:string;fim:string;observacao:string|null;
  status:Estado;ordemId:number|null;statusOrdem:string|null;valorOrdem:number|null;motivo:string|null;retorno:string|null;
  retornoResolvido:boolean;revisao:number
}
export type Registro={agenda:Agendamento;servicos:Item[]}
export type Bloqueio={id:number;profissionalId:number;profissional:string;inicio:string;fim:string;motivo:string;ativo:boolean}
export type Escolha={servicoId:number;minutos:number}
export type Entrada={clienteId:number;profissionalId:number;inicio:string;servicos:Escolha[];observacao:string}
export const opcoes=async()=> (await http.get<{profissionais:Pessoa[];servicos:Servico[];clientes:Pessoa[]}>('/salao/opcoes')).data
export const agenda=async(inicio:string,fim:string)=> (await http.get<{agendamentos:Registro[];bloqueios:Bloqueio[]}>('/salao/agenda',{params:{inicio,fim}})).data
export const agendar=async(entrada:Entrada)=> (await http.post<Registro>('/salao/agenda',entrada)).data
export const remarcar=async(a:Agendamento,e:{profissionalId:number;inicio:string;observacao:string})=> (await http.put<Registro>('/salao/agenda/'+a.id,{revisao:a.revisao,...e})).data
export const mover=async(a:Agendamento,destino:Estado,motivo?:string)=> (await http.put<Registro>('/salao/agenda/'+a.id+'/status',{revisao:a.revisao,destino,motivo})).data
export const bloquear=async(e:{profissionalId:number;inicio:string;fim:string;motivo:string})=> (await http.post<Bloqueio>('/salao/bloqueios',e)).data
export const liberar=async(id:number)=> {await http.delete('/salao/bloqueios/'+id)}
export const historico=async(inicio:string,fim:string,clienteId?:number)=> (await http.get<Registro[]>('/salao/historico',{params:{inicio,fim,clienteId}})).data
export const retornos=async(ate:string)=> (await http.get<Registro[]>('/salao/retornos',{params:{ate}})).data
export const retorno=async(a:Agendamento,data:string|null,resolvido:boolean)=> (await http.put<Registro>('/salao/historico/'+a.id+'/retorno',{revisao:a.revisao,data,resolvido})).data
export const ESTADOS:Record<Estado,string>={MARCADO:'Marcado',CONFIRMADO:'Confirmado',CHEGOU:'Chegou',INICIADO:'Em atendimento',FALTOU:'Faltou',CANCELADO:'Cancelado',CONCLUIDO:'Concluído'}
export const antes=(a:Agendamento)=>['MARCADO','CONFIRMADO','CHEGOU'].includes(a.status)
export const total=(r:Registro)=>r.servicos.reduce((s,i)=>s+Number(i.preco),0)
export const pessoaOpcoes=(p:Pessoa[])=>p.map(i=>({valor:String(i.id),texto:i.nome}))

import { http } from './http'

export const TIPOS={IMPRESSAO:'Impressão',ADESIVO:'Adesivo',BRINDE:'Brinde personalizado',COMUNICACAO_VISUAL:'Comunicação visual',OUTRO:'Outro'} as const
export const CORES={PB:'Preto e branco',COLORIDO:'Colorido',MISTO:'Misto',NAO_APLICAVEL:'Não se aplica'} as const
export const FACES={FRENTE:'Frente',FRENTE_VERSO:'Frente e verso',NAO_APLICAVEL:'Não se aplica'} as const
export const ESTADOS={AGUARDANDO_ARTE:'Aguardando arte',ARTE_EM_APROVACAO:'Arte em aprovação',ARTE_APROVADA:'Arte aprovada',EM_PRODUCAO:'Em produção',PRONTA:'Pronta para retirada',ENTREGUE:'Entregue',CANCELADA:'Cancelada'} as const
export const ARTES={PENDENTE:'Pendente',APROVADA:'Aprovada',REPROVADA:'Reprovada',SUBSTITUIDA:'Substituída'} as const
export type Estado=keyof typeof ESTADOS
export type Especificacoes={titulo:string;tipo:keyof typeof TIPOS;material:string;formato:string;acabamento:string|null;cores:keyof typeof CORES;faces:keyof typeof FACES;tiragem:number;prazo:string;observacao:string|null}
export type Entrada=Especificacoes&{orcamentoId:number;revisao:number}
export type Pedido=Entrada&{id:number;cliente:string;total:number;statusOrcamento:string;vendaId:number|null;vendaCancelada:boolean;status:Estado;conferencia:string|null;motivo:string|null;criadoEm:string}
export type Arte={id:number;numero:number;referencia:string;observacao:string|null;status:keyof typeof ARTES;criadaEm:string;decididaEm:string|null;decididaPor:number|null;aprovador:string|null;motivo:string|null}
export type Detalhe={pedido:Pedido;artes:Arte[];arteCompativel:boolean}
export type Opcao={id:number;cliente:string;total:number;venceEm:string}
export type Fila=Especificacoes&{id:number;status:Estado;numeroArte:number;referencia:string;conferencia:string|null;revisao:number}
export const opcoes=async()=> (await http.get<Opcao[]>('/grafica/opcoes')).data
export const pedidos=async()=> (await http.get<Pedido[]>('/grafica/pedidos')).data
export const detalhe=async(id:number)=> (await http.get<Detalhe>('/grafica/pedidos/'+id)).data
export const salvar=async(e:Entrada,id?:number)=>id?(await http.put<Detalhe>('/grafica/pedidos/'+id,e)).data:(await http.post<Detalhe>('/grafica/pedidos',e)).data
export const prazo=async(p:Pedido,prazo:string)=> (await http.put<Detalhe>('/grafica/pedidos/'+p.id+'/prazo',{prazo,revisao:p.revisao})).data
export const arte=async(p:Pedido,referencia:string,observacao:string)=> (await http.post<Detalhe>('/grafica/pedidos/'+p.id+'/artes',{referencia,observacao,revisao:p.revisao})).data
export const decidir=async(p:Pedido,a:Arte,decisao:'APROVADA'|'REPROVADA',aprovador:string,motivo:string)=> (await http.put<Detalhe>('/grafica/pedidos/'+p.id+'/artes/'+a.id+'/decisao',{decisao,aprovador,motivo,revisao:p.revisao})).data
export const cancelar=async(p:Pedido,motivo:string)=> (await http.post<Detalhe>('/grafica/pedidos/'+p.id+'/cancelar',{motivo,revisao:p.revisao})).data
export const entregar=async(p:Pedido)=> (await http.post<Detalhe>('/grafica/pedidos/'+p.id+'/entregar',{revisao:p.revisao})).data
export const fila=async()=> (await http.get<Fila[]>('/grafica/fila')).data
export const produzir=async(p:Fila,destino:'EM_PRODUCAO'|'PRONTA',conferencia='')=> (await http.put<Fila>('/grafica/fila/'+p.id+'/status',{destino,conferencia,revisao:p.revisao})).data
export const terminal=(estado:Estado)=>estado==='CANCELADA'||estado==='ENTREGUE'
export const preProducao=(estado:Estado)=>['AGUARDANDO_ARTE','ARTE_EM_APROVACAO','ARTE_APROVADA'].includes(estado)
export const atrasado=(p:Especificacoes&{status:Estado})=>!terminal(p.status)&&new Date(p.prazo).getTime()<Date.now()
export const op=(mapa:Record<string,string>)=>Object.entries(mapa).map(([valor,texto])=>({valor,texto}))

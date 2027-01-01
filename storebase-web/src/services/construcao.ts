import { http } from './http'

export type Unidade='UNIDADE'|'METRO'|'METRO_QUADRADO'|'METRO_CUBICO'
export const UNIDADES:Record<Unidade,string>={UNIDADE:'Unidades',METRO:'m',METRO_QUADRADO:'m²',METRO_CUBICO:'m³'}
export const NOMES_UNIDADES:Record<Unidade,string>={UNIDADE:'Unidades',METRO:'Metro linear (m)',METRO_QUADRADO:'Metro quadrado (m²)',METRO_CUBICO:'Metro cúbico (m³)'}
export type Material={produtoId:number;unidade:Unidade;rendimento:number;ativo:boolean;revisao:number}
export type Produto={id:number;nome:string;codigo:string;estoque:number;preco:number;casasQuantidade:number;material:Material|null}
export type EntradaItem={produtoId:number;ambiente:string|null;medida:number;repeticoes:number;sobraPercentual:number}
export type Item=EntradaItem&{produto:string;unidade:Unidade;rendimento:number;medidaTotal:number;quantidade:number;precoUnitario:number;subtotal:number}
export type Calculo=Item&{estoque:number;estoqueSuficiente:boolean}
export type Estado='ESTIMATIVA'|'ORCADA'|'CANCELADA'
export const ESTADOS:Record<Estado,string>={ESTIMATIVA:'Estimativa',ORCADA:'Orçada',CANCELADA:'Cancelada'}
export type Obra={id:number;clienteId:number;cliente:string;nome:string;endereco:string|null;observacao:string|null;status:Estado;orcamentoId:number|null;statusOrcamento:string|null;motivo:string|null;criadoEm:string;total:number;revisao:number}
export type Detalhe={obra:Obra;itens:Item[]}
export type EntradaObra={clienteId:number;nome:string;endereco:string;observacao:string;itens:EntradaItem[];revisao:number}
export type Opcoes={clientes:{id:number;nome:string}[];materiais:Produto[];pagamentos:{codigo:string;nome:string}[]}
export const materiais=async()=> (await http.get<Produto[]>('/construcao/materiais')).data
export const configurar=async(p:Produto,e:Omit<Material,'produtoId'|'revisao'>)=> (await http.put<Produto>('/construcao/materiais/'+p.id,{...e,revisao:p.material?.revisao??0})).data
export const opcoes=async()=> (await http.get<Opcoes>('/construcao/opcoes')).data
export const obras=async()=> (await http.get<Obra[]>('/construcao/obras')).data
export const detalhe=async(id:number)=> (await http.get<Detalhe>('/construcao/obras/'+id)).data
export const simular=async(e:EntradaItem)=> (await http.post<Calculo>('/construcao/simular',e)).data
export const salvar=async(e:EntradaObra,id?:number)=> id?(await http.put<Detalhe>('/construcao/obras/'+id,e)).data:(await http.post<Detalhe>('/construcao/obras',e)).data
export const orcar=async(o:Obra,formaPagamento:string,validadeDias:number)=> (await http.post<Detalhe>('/construcao/obras/'+o.id+'/orcamento',{revisao:o.revisao,formaPagamento,validadeDias})).data
export const cancelar=async(o:Obra,motivo:string)=> (await http.post<Detalhe>('/construcao/obras/'+o.id+'/cancelar',{revisao:o.revisao,motivo})).data
export const numero=(n:number)=>new Intl.NumberFormat('pt-BR',{maximumFractionDigits:7}).format(n)

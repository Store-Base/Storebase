import { http } from './http'

export type Acesso='LIBERADO'|'MATRICULA_INATIVA'|'CLIENTE_INATIVO'|'ASSINATURA_INATIVA'|'INICIO_FUTURO'|'ATRASO'|'LIMITE_ATINGIDO'
export type AssinaturaOpcao={id:number;clienteId:number;cliente:string;plano:string;situacao:string;inicio:string}
export type Aluno={id:number;clienteId:number;cliente:string;assinaturaId:number;plano:string;situacao:string;inicio:string;ativo:boolean;observacao:string|null;clienteAtivo:boolean;diasAtraso:number;diasTolerancia:number;limiteUsos:number|null;usosNoCiclo:number;ultimaPresenca:string|null;presenteHoje:boolean;revisao:number;acesso:Acesso}
export type Presenca={id:number;alunoId:number;aluno:string;assinaturaId:number;usoId:number;dia:string;entradaEm:string;funcionario:string|null;estornadaEm:string|null;motivoEstorno:string|null}
export type EstadoAula='AGENDADA'|'ENCERRADA'|'CANCELADA'
export type EstadoReserva='RESERVADA'|'PRESENTE'|'FALTOU'|'CANCELADA'
export type EntradaAula={nome:string;instrutorId:number;sala:string;inicio:string;fim:string;vagas:number}
export type Aula=EntradaAula&{id:number;instrutor:string;status:EstadoAula;ocupadas:number;presentes:number;motivo:string|null;revisao:number}
export type Reserva={id:number;aulaId:number;alunoId:number;aluno:string;status:EstadoReserva;presencaId:number|null;motivo:string|null;revisao:number}
export type Turma={aula:Aula;reservas:Reserva[]}
export const ACESSOS:Record<Acesso,string>={LIBERADO:'Liberado',MATRICULA_INATIVA:'Matrícula inativa',CLIENTE_INATIVO:'Cliente inativo',ASSINATURA_INATIVA:'Assinatura inativa',INICIO_FUTURO:'Início futuro',ATRASO:'Pagamento em atraso',LIMITE_ATINGIDO:'Limite atingido'}
export const AULAS:Record<EstadoAula,string>={AGENDADA:'Agendada',ENCERRADA:'Encerrada',CANCELADA:'Cancelada'}
export const RESERVAS:Record<EstadoReserva,string>={RESERVADA:'Reservada',PRESENTE:'Presente',FALTOU:'Faltou',CANCELADA:'Cancelada'}
export const alunos=async()=> (await http.get<Aluno[]>('/academia/alunos')).data
export const assinaturas=async()=> (await http.get<AssinaturaOpcao[]>('/academia/assinaturas')).data
export const matricular=async(assinaturaId:number,observacao:string)=> (await http.post<Aluno>('/academia/alunos',{assinaturaId,observacao})).data
export const editar=async(a:Aluno,assinaturaId:number,ativo:boolean,observacao:string)=> (await http.put<Aluno>('/academia/alunos/'+a.id,{revisao:a.revisao,assinaturaId,ativo,observacao})).data
export const entrar=async(id:number)=> (await http.post<Presenca>('/academia/alunos/'+id+'/entrada')).data
export const frequencia=async(inicio:string,fim:string,alunoId?:number)=> (await http.get<Presenca[]>('/academia/frequencia',{params:{inicio,fim,alunoId}})).data
export const estornar=async(id:number,motivo:string)=> (await http.post<Presenca>('/academia/frequencia/'+id+'/estorno',{motivo})).data
export const opcoesAulas=async()=> (await http.get<{instrutores:{id:number;nome:string}[];alunos:Aluno[]}>('/academia/aulas/opcoes')).data
export const aulas=async(inicio:string,fim:string)=> (await http.get<Turma[]>('/academia/aulas',{params:{inicio,fim}})).data
export const criarAula=async(e:EntradaAula)=> (await http.post<Turma>('/academia/aulas',e)).data
export const editarAula=async(a:Aula,e:EntradaAula)=> (await http.put<Turma>('/academia/aulas/'+a.id,{revisao:a.revisao,...e})).data
export const moverAula=async(a:Aula,destino:EstadoAula,motivo?:string)=> (await http.put<Turma>('/academia/aulas/'+a.id+'/status',{revisao:a.revisao,destino,motivo})).data
export const reservar=async(a:Aula,alunoId:number)=> (await http.post<Turma>('/academia/aulas/'+a.id+'/reservas',{alunoId})).data
export const moverReserva=async(r:Reserva,destino:EstadoReserva,motivo?:string)=> (await http.put<Turma>('/academia/aulas/'+r.aulaId+'/reservas/'+r.id,{revisao:r.revisao,destino,motivo})).data

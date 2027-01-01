import { useCallback,useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { Users,UserCheck,UserX,LogIn,RefreshCw,Plus } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto,Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { ultimosDias } from '../utils/datas'
import { formatarData,formatarDataHora } from '../utils/formatadores'
import * as api from '../services/academia'

export default function AcademiaAlunos(){
  const {t}=useIdioma(),{pode}=useAcesso()
  const [busca,setBusca]=useState(''),[filtro,setFiltro]=useState(''),[aluno,setAluno]=useState('')
  const [periodo,setPeriodo]=useState(()=>ultimosDias(30))
  const [form,setForm]=useState<api.Aluno|'novo'|null>(null)
  const [estorno,setEstorno]=useState<api.Presenca|null>(null),[ocupado,setOcupado]=useState(false)
  const a=useConsulta(api.alunos),s=useConsulta(api.assinaturas)
  const consultar=useCallback(()=>api.frequencia(periodo.dataInicio,periodo.dataFim,aluno?Number(aluno):undefined),[periodo,aluno])
  const f=useConsulta(consultar)
  const lista=a.dados??[]
  const mostrados=lista.filter(i=>(i.cliente+' '+i.plano).toLocaleLowerCase().includes(busca.toLocaleLowerCase())&&(!filtro||i.acesso===filtro))
  const bloqueado=ocupado||a.atualizando||s.atualizando||f.atualizando||a.falhou||s.falhou||f.falhou
  const editar=form&&form!=='novo'?form:null
  const opcoes=(s.dados??[]).filter(i=>editar?i.id===editar.assinaturaId||(i.clienteId===editar.clienteId&&i.situacao!=='CANCELADA'):i.situacao!=='CANCELADA'&&!lista.some(x=>x.clienteId===i.clienteId))
  if(editar&&!opcoes.some(i=>i.id===editar.assinaturaId))opcoes.push({id:editar.assinaturaId,clienteId:editar.clienteId,cliente:editar.cliente,plano:editar.plano,situacao:editar.situacao,inicio:editar.inicio})
  function atualizar(){a.recarregar();s.recarregar();f.recarregar()}
  async function executar(fn:()=>Promise<unknown>){
    if(bloqueado)return
    setOcupado(true)
    try{await fn();toast.success(t('Salvo com sucesso.'));setForm(null);setEstorno(null)}catch{/* aviso pela API */}finally{setOcupado(false);atualizar()}
  }
  function salvar(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const d=new FormData(e.currentTarget),id=Number(d.get('assinatura')),obs=String(d.get('observacao')??'')
    if(editar)void executar(()=>api.editar(editar,id,d.has('ativo'),obs))
    else void executar(()=>api.matricular(id,obs))
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Controle matrículas, mensalidades vinculadas e entradas dos alunos.')}</p>
      <div className="flex flex-wrap gap-2">
        {pode('/assinaturas')&&<Link to="/assinaturas" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Assinaturas')}</Link>}
        {pode('/academia/aulas')&&<Link to="/academia/aulas" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Aulas coletivas')}</Link>}
        <Botao variante="secundario" disabled={ocupado} onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao>
        <Botao disabled={bloqueado} onClick={()=>setForm('novo')}><Plus size={16}/>{t('Nova matrícula')}</Botao>
      </div>
    </div>
    <Indicadores itens={[{nome:'Alunos matriculados',valor:lista.length,icone:Users},{nome:'Acesso liberado',valor:lista.filter(i=>i.acesso==='LIBERADO').length,icone:UserCheck,tom:'sucesso'},{nome:'Acesso bloqueado',valor:lista.filter(i=>i.acesso!=='LIBERADO').length,icone:UserX,tom:'aviso'},{nome:'Entradas hoje',valor:lista.filter(i=>i.presenteHoje).length,icone:LogIn}]}/>
    {(a.falhou||s.falhou||f.falhou)&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    <Cartao titulo="Matrículas">
      <div className="mb-4 grid gap-3 sm:grid-cols-2"><Campo rotulo="Buscar aluno ou plano" value={busca} onChange={e=>setBusca(e.target.value)}/><Selecao rotulo="Situação do acesso" textoVazio="Todas" value={filtro} onChange={e=>setFiltro(e.target.value)} opcoes={Object.entries(api.ACESSOS).map(([valor,texto])=>({valor,texto}))}/></div>
      <div className="grid gap-3 lg:grid-cols-2">{mostrados.map(i=><article key={i.id} className="min-w-0 space-y-3 rounded-lg border border-borda p-4">
        <div className="flex flex-wrap items-start justify-between gap-2"><div className="min-w-0"><h3 className="break-words font-semibold">{i.cliente}</h3><p className="break-words text-sm text-texto-suave">{i.plano} · #{i.assinaturaId}</p></div><Etiqueta tom={i.acesso==='LIBERADO'?'sucesso':'erro'}>{t(api.ACESSOS[i.acesso])}</Etiqueta></div>
        <div className="grid gap-2 text-sm sm:grid-cols-2"><div>{t('Usos no mês')}: <strong>{i.usosNoCiclo} / {i.limiteUsos??t('Ilimitado')}</strong></div><div>{t('Última entrada')}: <strong>{i.ultimaPresenca?formatarData(i.ultimaPresenca):'—'}</strong></div></div>
        {i.diasAtraso>0&&<p className="text-sm text-perigo">{t('Dias em atraso')}: {i.diasAtraso}</p>}
        {i.observacao&&<p className="break-words whitespace-pre-wrap text-sm text-texto-suave">{i.observacao}</p>}
        <div className="flex flex-wrap gap-2">{i.presenteHoje?<Etiqueta tom="sucesso">{t('Entrada registrada hoje')}</Etiqueta>:<Botao disabled={bloqueado||i.acesso!=='LIBERADO'} onClick={()=>void executar(()=>api.entrar(i.id))}><LogIn size={16}/>{t('Registrar entrada')}</Botao>}<Botao variante="secundario" disabled={bloqueado} onClick={()=>setForm(i)}>{t('Editar matrícula')}</Botao></div>
      </article>)}</div>
      {!mostrados.length&&<Vazio icone={Users} titulo={a.carregando?'Carregando...':'Nenhum aluno encontrado'}/>}
    </Cartao>
    <Cartao titulo="Histórico de frequência">
      <div className="mb-4 grid gap-3 sm:grid-cols-3"><Campo rotulo="Data inicial" type="date" max={periodo.dataFim} value={periodo.dataInicio} onChange={e=>e.target.value&&e.target.value<=periodo.dataFim&&setPeriodo(p=>({...p,dataInicio:e.target.value}))}/><Campo rotulo="Data final" type="date" min={periodo.dataInicio} value={periodo.dataFim} onChange={e=>e.target.value&&e.target.value>=periodo.dataInicio&&setPeriodo(p=>({...p,dataFim:e.target.value}))}/><Selecao rotulo="Aluno" textoVazio="Todos" value={aluno} onChange={e=>setAluno(e.target.value)} opcoes={lista.map(i=>({valor:String(i.id),texto:i.cliente}))}/></div>
      <div className="space-y-2">{(f.dados??[]).map(i=><article key={i.id} className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-borda p-3"><div className="min-w-0"><strong className="break-words">{i.aluno}</strong><p className="text-sm text-texto-suave">{formatarDataHora(i.entradaEm)} · {i.funcionario??'—'}</p>{i.motivoEstorno&&<p className="break-words text-sm">{i.motivoEstorno}</p>}</div>{i.estornadaEm?<Etiqueta tom="neutro">{t('Estornada')}</Etiqueta>:<Botao variante="secundario" disabled={bloqueado} onClick={()=>setEstorno(i)}>{t('Estornar entrada')}</Botao>}</article>)}</div>
      {!f.dados?.length&&<Vazio icone={LogIn} titulo={f.carregando?'Carregando...':'Nenhuma entrada neste período'}/>}
    </Cartao>
    {form&&<Modal aberto titulo={editar?'Editar matrícula':'Nova matrícula'} aoFechar={()=>!ocupado&&setForm(null)}>
      <form className="space-y-4" onSubmit={salvar}>
        <p className="text-sm text-texto-suave">{t('Selecione uma assinatura já cadastrada. A matrícula não gera nova cobrança.')}</p>
        <Selecao required rotulo="Assinatura do aluno" name="assinatura" defaultValue={editar?String(editar.assinaturaId):''} textoVazio="Selecione" opcoes={opcoes.map(i=>({valor:String(i.id),texto:i.cliente+' · '+i.plano+' · #'+i.id}))}/>
        {!opcoes.length&&<p className="text-sm text-texto-suave">{t('Cadastre uma assinatura para o cliente antes de matriculá-lo.')}</p>}
        <AreaTexto rotulo="Observação" name="observacao" maxLength={500} defaultValue={editar?.observacao??''}/>
        {editar&&<label className="flex items-center gap-2 text-sm"><input type="checkbox" name="ativo" defaultChecked={editar.ativo}/>{t('Matrícula ativa')}</label>}
        <Botao type="submit" carregando={ocupado} disabled={bloqueado||!opcoes.length}>{t('Salvar')}</Botao>
      </form>
    </Modal>}
    {estorno&&<Modal aberto titulo="Estornar entrada" aoFechar={()=>!ocupado&&setEstorno(null)}>
      <form className="space-y-4" onSubmit={e=>{e.preventDefault();const motivo=String(new FormData(e.currentTarget).get('motivo'));void executar(()=>api.estornar(estorno.id,motivo))}}>
        <p>{estorno.aluno} · {formatarDataHora(estorno.entradaEm)}</p><p className="text-sm text-texto-suave">{t('O estorno devolve o uso à assinatura. Corrija antes as presenças vinculadas em aulas.')}</p><AreaTexto rotulo="Motivo" name="motivo" required maxLength={300}/><Botao type="submit" carregando={ocupado} disabled={bloqueado}>{t('Confirmar estorno')}</Botao>
      </form>
    </Modal>}
  </div>
}

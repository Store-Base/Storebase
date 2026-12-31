import { useCallback,useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { CalendarDays, CheckCircle, Clock, LockKeyhole, Plus, RefreshCw, Scissors, Users, X } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto,Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { dataIso } from '../utils/datas'
import { formatarData,formatarMoeda } from '../utils/formatadores'
import * as api from '../services/salao'

const txt=(f:FormData,k:string)=>String(f.get(k)??'').trim()
const horario=(v:string)=>v.slice(11,16)
const diasDepois=(dia:string,n:number)=>{const d=new Date(dia+'T12:00');d.setDate(d.getDate()+n);return dataIso(d)}
type Dialogo={tipo:'novo'|'bloquear'}|{tipo:'remarcar'|'cancelar'|'falta';r:api.Registro}|{tipo:'liberar';b:api.Bloqueio}

export default function SalaoAgenda(){
  const {t}=useIdioma()
  const {pode}=useAcesso()
  const [hoje]=useState(()=>dataIso(new Date()))
  const [dia,setDia]=useState(hoje)
  const [semana,setSemana]=useState(false)
  const [profissional,setProfissional]=useState('')
  const [busca,setBusca]=useState('')
  const [dialogo,setDialogo]=useState<Dialogo|null>(null)
  const [ocupado,setOcupado]=useState(false)
  const [servico,setServico]=useState('')
  const [escolhas,setEscolhas]=useState<api.Escolha[]>([])
  const fim=semana?diasDepois(dia,6):dia
  const consultar=useCallback(()=>api.agenda(dia,fim),[dia,fim])
  const q=useConsulta(consultar), o=useConsulta(api.opcoes)
  const bloqueado=ocupado||q.atualizando||o.atualizando
  const profissionais=o.dados?.profissionais??[], servicos=o.dados?.servicos??[]
  const todos=q.dados?.agendamentos??[]
  const lista=todos.filter(({agenda:a,servicos:s})=>(!profissional||String(a.profissionalId)===profissional)&&[a.cliente,a.profissional,...s.map(i=>i.nome)].some(v=>v.toLowerCase().includes(busca.toLowerCase())))
  const bloqueios=(q.dados?.bloqueios??[]).filter(b=>!profissional||String(b.profissionalId)===profissional)
  const linhas=[...lista.map(r=>({inicio:r.agenda.inicio,r})),...bloqueios.map(b=>({inicio:b.inicio,b}))].sort((a,b)=>a.inicio.localeCompare(b.inicio))
  const soma=escolhas.reduce((s,i)=>s+(servicos.find(v=>v.id===i.servicoId)?.preco??0),0)
  const minutos=escolhas.reduce((s,i)=>s+i.minutos,0)
  function abrir(d:Dialogo){setEscolhas([]);setServico('');setDialogo(d)}
  function adicionar(){
    const s=servicos.find(v=>v.id===Number(servico))
    if(s&&!escolhas.some(i=>i.servicoId===s.id)){setEscolhas(a=>[...a,{servicoId:s.id,minutos:Math.min(720,Math.max(5,s.minutos??30))}]);setServico('')}
  }
  function atualizar(){q.recarregar();o.recarregar()}
  async function acao(fn:()=>Promise<unknown>){
    if(bloqueado)return
    setOcupado(true)
    try{await fn();toast.success(t('Salvo com sucesso.'));setDialogo(null)}catch{/* aviso da API */}
    finally{setOcupado(false);atualizar()}
  }
  function salvar(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(!dialogo)return
    const f=new FormData(e.currentTarget)
    if(dialogo.tipo==='novo')void acao(()=>api.agendar({clienteId:Number(txt(f,'cliente')),profissionalId:Number(txt(f,'profissional')),inicio:txt(f,'inicio'),servicos:escolhas,observacao:txt(f,'observacao')}))
    else if(dialogo.tipo==='bloquear')void acao(()=>api.bloquear({profissionalId:Number(txt(f,'profissional')),inicio:txt(f,'inicio'),fim:txt(f,'fim'),motivo:txt(f,'motivo')}))
    else if(dialogo.tipo==='liberar')void acao(()=>api.liberar(dialogo.b.id))
    else if(dialogo.tipo==='remarcar')void acao(()=>api.remarcar(dialogo.r.agenda,{profissionalId:Number(txt(f,'profissional')),inicio:txt(f,'inicio'),observacao:txt(f,'observacao')}))
    else if('r' in dialogo)void acao(()=>api.mover(dialogo.r.agenda,dialogo.tipo==='cancelar'?'CANCELADO':'FALTOU',txt(f,'motivo')))
  }
  const dataModal=dialogo?.tipo==='remarcar'?dialogo.r.agenda.inicio.slice(0,16):(dia<hoje?hoje:dia)+'T09:00'
  const titulos={novo:'Novo agendamento',bloquear:'Bloquear horário',remarcar:'Remarcar atendimento',cancelar:'Cancelar agendamento',falta:'Registrar falta',liberar:'Liberar horário'}
  return <div className="space-y-5">
    <div className="flex flex-wrap justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Organize os atendimentos de beleza por profissional, horário e serviços.')}</p>
      <div className="flex flex-wrap gap-2">
        {pode('/salao/historico')&&<Link className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce" to="/salao/historico">{t('Histórico e retornos')}</Link>}
        <Botao variante="secundario" onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao>
        <Botao variante="secundario" disabled={bloqueado} onClick={()=>abrir({tipo:'bloquear'})}><LockKeyhole size={16}/>{t('Bloquear horário')}</Botao>
        <Botao disabled={bloqueado} onClick={()=>abrir({tipo:'novo'})}><Plus size={16}/>{t('Novo agendamento')}</Botao>
      </div>
    </div>
    <Indicadores itens={[{nome:'Agendamentos no período',valor:todos.length,icone:CalendarDays},{nome:'Aguardando atendimento',valor:todos.filter(r=>api.antes(r.agenda)).length,icone:Users},{nome:'Em atendimento',valor:todos.filter(r=>r.agenda.status==='INICIADO').length,icone:Clock},{nome:'Concluídos',valor:todos.filter(r=>r.agenda.status==='CONCLUIDO').length,icone:CheckCircle,tom:'sucesso'}]}/>
    <Cartao titulo="Agenda por profissional">
      <div className="mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Campo type="date" rotulo="Data inicial" value={dia} onChange={e=>e.target.value&&setDia(e.target.value)}/>
        <Selecao rotulo="Período" value={semana?'7':'1'} onChange={e=>setSemana(e.target.value==='7')} opcoes={[{valor:'1',texto:'Dia'},{valor:'7',texto:'7 dias'}]}/>
        <Selecao rotulo="Profissional" textoVazio="Todos" value={profissional} onChange={e=>setProfissional(e.target.value)} opcoes={api.pessoaOpcoes(profissionais)}/>
        <Campo rotulo="Buscar atendimento" value={busca} onChange={e=>setBusca(e.target.value)}/>
      </div>
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Botao variante="secundario" onClick={()=>setDia(diasDepois(dia,semana?-7:-1))}>{t('Anterior')}</Botao>
        <Botao variante="secundario" onClick={()=>setDia(hoje)}>{t('Hoje')}</Botao>
        <Botao variante="secundario" onClick={()=>setDia(diasDepois(dia,semana?7:1))}>{t('Próximo')}</Botao>
        <span className="text-sm font-medium">{formatarData(dia)}{semana?' — '+formatarData(fim):''}</span>
      </div>
      {q.falhou&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
      <div className="grid gap-3 lg:grid-cols-2 xl:grid-cols-3">{linhas.map(l=>{
        if('b' in l){const b=l.b;return <div key={'b'+b.id} className="space-y-3 rounded-lg border border-dashed border-borda bg-rebaixado p-4"><div className="flex flex-wrap justify-between gap-2"><strong>{formatarData(b.inicio.slice(0,10))} · {horario(b.inicio)}–{horario(b.fim)}</strong><Etiqueta tom="neutro"><LockKeyhole size={14}/>{t('Bloqueado')}</Etiqueta></div><p className="font-medium">{b.profissional}</p><p className="break-words text-sm text-texto-suave">{b.motivo}</p><Botao variante="secundario" disabled={bloqueado} onClick={()=>abrir({tipo:'liberar',b})}>{t('Liberar horário')}</Botao></div>}
        const r=l.r,a=r.agenda
        return <article key={a.id} className="space-y-3 rounded-lg border border-borda p-4">
          <div className="flex flex-wrap items-center justify-between gap-2"><strong>{formatarData(a.inicio.slice(0,10))} · {horario(a.inicio)}–{horario(a.fim)}</strong><Etiqueta tom={a.status==='CONCLUIDO'?'sucesso':a.status==='CANCELADO'||a.status==='FALTOU'?'neutro':'info'}>{t(api.ESTADOS[a.status])}</Etiqueta></div>
          <div><h3 className="break-words text-base font-semibold">{a.cliente}</h3><p className="text-sm text-texto-suave">{a.profissional}</p></div>
          <ul className="space-y-1 rounded-md bg-fundo p-3 text-sm">{r.servicos.map(s=><li key={s.servicoId} className="flex justify-between gap-2"><span className="break-words">{s.nome} · {s.minutos} min</span><span className="shrink-0">{formatarMoeda(s.preco)}</span></li>)}</ul>
          <div className="flex flex-wrap justify-between gap-2 text-sm"><span>{t(a.valorOrdem===null?'Valor agendado':'Total da ordem')}</span><strong>{formatarMoeda(a.valorOrdem??api.total(r))}</strong></div>
          {a.observacao&&<p className="whitespace-pre-wrap break-words text-sm text-texto-suave">{a.observacao}</p>}
          {a.motivo&&<p className="break-words text-sm text-perigo">{a.motivo}</p>}
          <div className="flex flex-wrap gap-2">
            {a.status==='MARCADO'&&<Botao variante="secundario" disabled={bloqueado} onClick={()=>void acao(()=>api.mover(a,'CONFIRMADO'))}>{t('Confirmar horário')}</Botao>}
            {(a.status==='MARCADO'||a.status==='CONFIRMADO')&&<Botao disabled={bloqueado} onClick={()=>void acao(()=>api.mover(a,'CHEGOU'))}>{t('Registrar chegada')}</Botao>}
            {a.status==='CHEGOU'&&<Botao disabled={bloqueado} onClick={()=>void acao(()=>api.mover(a,'INICIADO'))}>{t('Iniciar atendimento')}</Botao>}
            {api.antes(a)&&<><Botao variante="secundario" disabled={bloqueado} onClick={()=>abrir({tipo:'remarcar',r})}>{t('Remarcar')}</Botao><Botao variante="discreto" disabled={bloqueado} onClick={()=>abrir({tipo:'cancelar',r})}>{t('Cancelar')}</Botao></>}
            {(a.status==='MARCADO'||a.status==='CONFIRMADO')&&new Date(a.inicio)<=new Date()&&<Botao variante="discreto" disabled={bloqueado} onClick={()=>abrir({tipo:'falta',r})}>{t('Registrar falta')}</Botao>}
            {a.ordemId&&<Link to={'/ordens-servico?abrir='+a.ordemId} className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium text-primaria hover:bg-realce">{t('Abrir ordem de serviço')} #{a.ordemId}</Link>}
          </div>
          {a.status==='INICIADO'&&<p className="text-xs text-texto-suave">{t('Finalize e cobre o serviço na ordem vinculada.')}</p>}
        </article>
      })}</div>
      {!linhas.length&&<Vazio icone={Scissors} titulo={q.carregando?'Carregando...':'Nenhum atendimento neste período'}/>}
    </Cartao>
    {dialogo&&<Modal aberto titulo={titulos[dialogo.tipo]} aoFechar={()=>setDialogo(null)} largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        {dialogo.tipo==='liberar'?<p>{t('Liberar o horário bloqueado?')} {dialogo.b.profissional} · {horario(dialogo.b.inicio)}–{horario(dialogo.b.fim)}</p>:
         dialogo.tipo==='cancelar'||dialogo.tipo==='falta'?<><strong>{dialogo.r.agenda.cliente}</strong><AreaTexto name="motivo" rotulo="Motivo" required maxLength={500}/></>:<>
          {dialogo.tipo==='novo'&&<Selecao name="cliente" rotulo="Cliente" required textoVazio="Escolha o cliente" opcoes={api.pessoaOpcoes(o.dados?.clientes??[])}/>}
          <Selecao name="profissional" rotulo="Profissional" required textoVazio="Escolha o profissional" defaultValue={dialogo.tipo==='remarcar'?String(dialogo.r.agenda.profissionalId):profissional} opcoes={api.pessoaOpcoes(profissionais)}/>
          <Campo type="datetime-local" name="inicio" rotulo="Data e horário" min={hoje+'T00:00'} defaultValue={dataModal} required/>
          {dialogo.tipo==='bloquear'?<><Campo type="datetime-local" name="fim" rotulo="Fim do bloqueio" min={hoje+'T00:00'} defaultValue={(dia<hoje?hoje:dia)+'T10:00'} required/><AreaTexto name="motivo" rotulo="Motivo do bloqueio" maxLength={200} required/></>:<>
          {dialogo.tipo==='novo'&&<div className="space-y-3 rounded-lg border border-borda p-3">
            <div className="flex flex-wrap items-end gap-2"><div className="min-w-0 flex-1"><Selecao rotulo="Serviço" value={servico} onChange={e=>setServico(e.target.value)} textoVazio="Escolha um serviço" opcoes={servicos.filter(s=>!escolhas.some(i=>i.servicoId===s.id)).map(s=>({valor:String(s.id),texto:s.nome+' · '+formatarMoeda(s.preco)}))}/></div><Botao type="button" variante="secundario" disabled={!servico||escolhas.length>=20} onClick={adicionar}><Plus size={16}/>{t('Adicionar serviço')}</Botao></div>
            {!servicos.length&&<p className="text-sm text-texto-suave">{t('Cadastre serviços na tabela de Serviços para começar.')}</p>}
            {escolhas.map(i=><div key={i.servicoId} className="flex flex-wrap items-center gap-2"><span className="min-w-0 flex-1 break-words font-medium">{servicos.find(s=>s.id===i.servicoId)?.nome}</span><div className="w-28"><Campo type="number" rotulo="Minutos" min={5} max={720} required value={i.minutos||''} onChange={e=>setEscolhas(old=>old.map(v=>v.servicoId===i.servicoId?{...v,minutos:Number(e.target.value)}:v))}/></div><Botao type="button" variante="discreto" aria-label={t('Remover serviço')} onClick={()=>setEscolhas(old=>old.filter(v=>v.servicoId!==i.servicoId))}><X size={16}/></Botao></div>)}
            <div className="flex justify-between gap-2 text-sm font-medium"><span>{minutos} min</span><span>{formatarMoeda(soma)}</span></div>
          </div>}
          {dialogo.tipo==='remarcar'&&<p className="text-sm text-texto-suave">{t('Os serviços, preços e duração acordados serão preservados. A confirmação volta a ficar pendente.')}</p>}
          <AreaTexto name="observacao" rotulo="Observações do atendimento" maxLength={500} defaultValue={dialogo.tipo==='remarcar'?dialogo.r.agenda.observacao??'':''}/>
          </>}
        </>}
        <Botao type="submit" carregando={ocupado} disabled={bloqueado||(dialogo.tipo==='novo'&&(!escolhas.length||minutos>720))}>{t('Salvar')}</Botao>
      </form>
    </Modal>}
  </div>
}

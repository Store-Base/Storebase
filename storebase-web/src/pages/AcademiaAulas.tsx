import { useCallback,useEffect,useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { CalendarDays,Users,CheckCircle,Plus,RefreshCw } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto,Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { dataIso } from '../utils/datas'
import { formatarData,formatarDataHora } from '../utils/formatadores'
import * as api from '../services/academia'

type Acao={titulo:string;executar:(motivo:string)=>Promise<unknown>}
export default function AcademiaAulas(){
  const {t}=useIdioma(),{pode}=useAcesso()
  const [agora,setAgora]=useState(()=>Date.now())
  useEffect(()=>{const timer=setInterval(()=>setAgora(Date.now()),30000);return ()=>clearInterval(timer)},[])
  const hoje=dataIso(new Date(agora))
  const [inicio,setInicio]=useState(hoje),[fim,setFim]=useState(()=>{const d=new Date();d.setDate(d.getDate()+7);return dataIso(d)})
  const [form,setForm]=useState<api.Aula|'novo'|null>(null),[inscrever,setInscrever]=useState<api.Turma|null>(null),[acao,setAcao]=useState<Acao|null>(null)
  const [ocupado,setOcupado]=useState(false)
  const consultar=useCallback(()=>api.aulas(inicio,fim),[inicio,fim])
  const q=useConsulta(consultar),o=useConsulta(api.opcoesAulas)
  const lista=q.dados??[],bloqueado=ocupado||q.atualizando||o.atualizando||q.falhou||o.falhou
  const edit=form&&form!=='novo'?form:null,fixo=!!edit&&edit.ocupadas>0
  const opcoes=(o.dados?.alunos??[]).filter(i=>(i.acesso==='LIBERADO'||i.presenteHoje&&i.acesso==='LIMITE_ATINGIDO')&&!inscrever?.reservas.some(r=>r.alunoId===i.id&&['RESERVADA','PRESENTE'].includes(r.status)))
  function atualizar(){q.recarregar();o.recarregar()}
  async function executar(fn:()=>Promise<unknown>){
    if(bloqueado)return
    setOcupado(true)
    try{await fn();toast.success(t('Salvo com sucesso.'));setForm(null);setInscrever(null);setAcao(null)}catch{/* aviso pela API */}finally{setOcupado(false);atualizar()}
  }
  function salvar(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const d=new FormData(e.currentTarget)
    const entrada:api.EntradaAula={nome:fixo?edit!.nome:String(d.get('nome')),instrutorId:fixo?edit!.instrutorId:Number(d.get('instrutor')),sala:fixo?edit!.sala:String(d.get('sala')),inicio:fixo?edit!.inicio:String(d.get('inicio')),fim:fixo?edit!.fim:String(d.get('fim')),vagas:Number(d.get('vagas'))}
    void executar(()=>edit?api.editarAula(edit,entrada):api.criarAula(entrada))
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Organize turmas, reservas e presenças. Cada aluno utiliza uma entrada por dia.')}</p>
      <div className="flex flex-wrap gap-2">{pode('/academia/alunos')&&<Link to="/academia/alunos" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Alunos e frequência')}</Link>}<Botao variante="secundario" disabled={ocupado} onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao><Botao disabled={bloqueado} onClick={()=>setForm('novo')}><Plus size={16}/>{t('Nova aula')}</Botao></div>
    </div>
    <Indicadores itens={[{nome:'Aulas no período',valor:lista.length,icone:CalendarDays},{nome:'Vagas disponíveis',valor:lista.filter(i=>i.aula.status==='AGENDADA').reduce((s,i)=>s+i.aula.vagas-i.aula.ocupadas,0),icone:Users},{nome:'Presenças em aulas',valor:lista.reduce((s,i)=>s+i.aula.presentes,0),icone:CheckCircle,tom:'sucesso'}]}/>
    {(q.falhou||o.falhou)&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    <Cartao titulo="Agenda de aulas">
      <div className="mb-4 grid gap-3 sm:grid-cols-2"><Campo rotulo="Data inicial" type="date" max={fim} value={inicio} onChange={e=>e.target.value&&e.target.value<=fim&&setInicio(e.target.value)}/><Campo rotulo="Data final" type="date" min={inicio} value={fim} onChange={e=>e.target.value&&e.target.value>=inicio&&setFim(e.target.value)}/></div>
      <div className="space-y-4">{lista.map(turma=>{
        const a=turma.aula,aberta=a.status==='AGENDADA',terminou=new Date(a.fim).getTime()<=agora,podePresenca=a.inicio.slice(0,10)===hoje&&new Date(a.inicio).getTime()-30*60000<=agora
        return <article key={a.id} className="space-y-4 rounded-lg border border-borda p-4">
          <div className="flex flex-wrap items-start justify-between gap-3"><div className="min-w-0"><h3 className="break-words text-lg font-semibold">{a.nome}</h3><p className="break-words text-sm text-texto-suave">{a.instrutor} · {a.sala}</p><p className="text-sm">{formatarData(a.inicio.slice(0,10))} · {a.inicio.slice(11,16)}–{a.fim.slice(11,16)}</p></div><Etiqueta tom={a.status==='AGENDADA'?'info':a.status==='ENCERRADA'?'sucesso':'neutro'}>{t(api.AULAS[a.status])}</Etiqueta></div>
          <div className="space-y-1"><div className="flex justify-between text-sm"><span>{t('Vagas ocupadas')}: {a.ocupadas}/{a.vagas}</span><span>{t('Presentes')}: {a.presentes}</span></div><progress className="h-2 w-full accent-emerald-600" value={a.ocupadas} max={a.vagas} aria-label={t('Vagas ocupadas')}/></div>
          {a.motivo&&<p className="break-words text-sm text-texto-suave">{a.motivo}</p>}
          {aberta&&<div className="flex flex-wrap gap-2">
            <Botao disabled={bloqueado||terminou||a.ocupadas>=a.vagas} onClick={()=>setInscrever(turma)}>{t('Reservar vaga')}</Botao>
            <Botao variante="secundario" disabled={bloqueado||a.presentes>0||a.inicio.slice(0,10)<hoje} onClick={()=>setForm(a)}>{t('Editar aula')}</Botao>
            <Botao variante="secundario" disabled={bloqueado||!terminou} onClick={()=>void executar(()=>api.moverAula(a,'ENCERRADA'))}>{t('Encerrar aula')}</Botao>
            <Botao variante="discreto" disabled={bloqueado||a.presentes>0} onClick={()=>setAcao({titulo:'Cancelar aula',executar:m=>api.moverAula(a,'CANCELADA',m)})}>{t('Cancelar aula')}</Botao>
          </div>}
          <div className="space-y-2">{turma.reservas.map(r=><div key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-borda p-3"><div className="min-w-0"><p className="break-words font-medium">{r.aluno}</p><Etiqueta tom={r.status==='PRESENTE'?'sucesso':r.status==='RESERVADA'?'info':'neutro'}>{t(api.RESERVAS[r.status])}</Etiqueta>{r.motivo&&<p className="break-words text-sm text-texto-suave">{r.motivo}</p>}</div>
            {aberta&&<div className="flex flex-wrap gap-2">{r.status==='RESERVADA'&&<><Botao variante="secundario" disabled={bloqueado||!podePresenca} onClick={()=>void executar(()=>api.moverReserva(r,'PRESENTE'))}>{t('Registrar presença')}</Botao><Botao variante="discreto" disabled={bloqueado||!terminou} onClick={()=>setAcao({titulo:'Registrar falta',executar:m=>api.moverReserva(r,'FALTOU',m)})}>{t('Registrar falta')}</Botao><Botao variante="discreto" disabled={bloqueado} onClick={()=>setAcao({titulo:'Cancelar reserva',executar:m=>api.moverReserva(r,'CANCELADA',m)})}>{t('Cancelar reserva')}</Botao></>}{r.status==='PRESENTE'&&<Botao variante="secundario" disabled={bloqueado} onClick={()=>setAcao({titulo:'Corrigir presença',executar:m=>api.moverReserva(r,'RESERVADA',m)})}>{t('Corrigir presença')}</Botao>}</div>}
          </div>)}</div>
          {!turma.reservas.length&&<p className="text-sm text-texto-suave">{t('Nenhuma reserva nesta aula')}</p>}
        </article>
      })}</div>
      {!lista.length&&<Vazio icone={CalendarDays} titulo={q.carregando?'Carregando...':'Nenhuma aula neste período'}/>}
    </Cartao>
    {form&&<Modal aberto titulo={edit?'Editar aula':'Nova aula'} aoFechar={()=>!ocupado&&setForm(null)}>
      <form className="space-y-4" onSubmit={salvar}>
        {fixo&&<p className="text-sm text-texto-suave">{t('Com reservas, apenas a capacidade pode ser alterada.')}</p>}
        <Campo required rotulo="Nome da aula" name="nome" maxLength={120} defaultValue={edit?.nome??''} disabled={fixo}/>
        <Selecao required rotulo="Instrutor" name="instrutor" defaultValue={edit?String(edit.instrutorId):''} textoVazio="Selecione" disabled={fixo} opcoes={(o.dados?.instrutores??[]).map(i=>({valor:String(i.id),texto:i.nome}))}/>
        <Campo required rotulo="Sala" name="sala" maxLength={80} defaultValue={edit?.sala??''} disabled={fixo}/>
        <Campo required rotulo="Início" name="inicio" type="datetime-local" min={hoje+'T00:00'} defaultValue={edit?.inicio.slice(0,16)??(inicio>=hoje?inicio:hoje)+'T08:00'} disabled={fixo}/>
        <Campo required rotulo="Fim" name="fim" type="datetime-local" min={hoje+'T00:05'} defaultValue={edit?.fim.slice(0,16)??(inicio>=hoje?inicio:hoje)+'T09:00'} disabled={fixo}/>
        <Campo required rotulo="Capacidade" name="vagas" type="number" min={Math.max(1,edit?.ocupadas??0)} max={500} defaultValue={edit?.vagas??10}/>
        <Botao type="submit" carregando={ocupado} disabled={bloqueado}>{t('Salvar')}</Botao>
      </form>
    </Modal>}
    {inscrever&&<Modal aberto titulo="Reservar vaga" aoFechar={()=>!ocupado&&setInscrever(null)}>
      <form className="space-y-4" onSubmit={e=>{e.preventDefault();const id=Number(new FormData(e.currentTarget).get('aluno'));void executar(()=>api.reservar(inscrever.aula,id))}}>
        <p>{inscrever.aula.nome} · {formatarDataHora(inscrever.aula.inicio)}</p>
        <Selecao required rotulo="Aluno" name="aluno" textoVazio="Selecione" opcoes={opcoes.map(i=>({valor:String(i.id),texto:i.cliente+' · '+i.plano}))}/>
        {!opcoes.length&&<p className="text-sm text-texto-suave">{t('Nenhum aluno elegível disponível.')}</p>}
        <p className="text-sm text-texto-suave">{t('A reserva não consome uso; a elegibilidade é conferida novamente na presença.')}</p><Botao type="submit" carregando={ocupado} disabled={bloqueado||!opcoes.length}>{t('Salvar')}</Botao>
      </form>
    </Modal>}
    {acao&&<Modal aberto titulo={acao.titulo} aoFechar={()=>!ocupado&&setAcao(null)}>
      <form className="space-y-4" onSubmit={e=>{e.preventDefault();const motivo=String(new FormData(e.currentTarget).get('motivo'));void executar(()=>acao.executar(motivo))}}><AreaTexto rotulo="Motivo" name="motivo" required maxLength={300}/><Botao type="submit" carregando={ocupado} disabled={bloqueado}>{t('Confirmar')}</Botao></form>
    </Modal>}
  </div>
}

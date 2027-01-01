import { useCallback,useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { CalendarClock, CheckCircle, RefreshCw, Scissors, Users, Wallet } from 'lucide-react'
import { toast } from 'sonner'
import { Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { dataIso,ultimosDias } from '../utils/datas'
import { formatarData,formatarDataHora,formatarMoeda } from '../utils/formatadores'
import * as api from '../services/salao'

export default function SalaoHistorico(){
  const {t}=useIdioma(),{pode}=useAcesso()
  const [hoje]=useState(()=>dataIso(new Date()))
  const [periodo,setPeriodo]=useState(()=>ultimosDias(30))
  const [cliente,setCliente]=useState('')
  const [status,setStatus]=useState('')
  const [ate,setAte]=useState(()=>{const d=new Date();d.setDate(d.getDate()+7);return dataIso(d)})
  const [editar,setEditar]=useState<api.Agendamento|null>(null)
  const [ocupado,setOcupado]=useState(false)
  const consultar=useCallback(()=>api.historico(periodo.dataInicio,periodo.dataFim,cliente?Number(cliente):undefined),[periodo,cliente])
  const consultarRetornos=useCallback(()=>api.retornos(ate),[ate])
  const h=useConsulta(consultar),r=useConsulta(consultarRetornos),o=useConsulta(api.opcoes)
  const bloqueado=ocupado||h.atualizando||r.atualizando||o.atualizando
  const lista=(h.dados??[]).filter(a=>!status||a.agenda.status===status)
  const concluidos=lista.filter(a=>a.agenda.status==='CONCLUIDO')
  const pendentes=(r.dados??[]).filter(a=>!cliente||String(a.agenda.clienteId)===cliente)
  function atualizar(){h.recarregar();r.recarregar();o.recarregar()}
  async function gravar(a:api.Agendamento,data:string|null,resolvido:boolean){
    if(bloqueado)return
    setOcupado(true)
    try{await api.retorno(a,data,resolvido);toast.success(t('Salvo com sucesso.'));setEditar(null)}catch{/* aviso pela API */}
    finally{setOcupado(false);atualizar()}
  }
  function salvar(e:FormEvent<HTMLFormElement>){
    e.preventDefault()
    if(editar)void gravar(editar,String(new FormData(e.currentTarget).get('retorno')??'')||null,false)
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Consulte os serviços realizados, valores das ordens e lembretes manuais de retorno dos clientes.')}</p>
      <div className="flex flex-wrap gap-2">{pode('/salao/agenda')&&<Link to="/salao/agenda" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Agenda de beleza')}</Link>}<Botao variante="secundario" onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao></div>
    </div>
    <Indicadores itens={[{nome:'Atendimentos no período',valor:lista.length,icone:Users},{nome:'Concluídos',valor:concluidos.length,icone:CheckCircle,tom:'sucesso'},{nome:'Total das ordens concluídas',valor:formatarMoeda(concluidos.reduce((s,i)=>s+Number(i.agenda.valorOrdem??0),0)),icone:Wallet,detalhe:'Não representa recebimentos.'},{nome:'Retornos pendentes',valor:pendentes.length,icone:CalendarClock,tom:'aviso'}]}/>
    <Cartao titulo="Retornos pendentes">
      <div className="mb-3 max-w-xs"><Campo rotulo="Retornos até" type="date" value={ate} onChange={e=>e.target.value&&setAte(e.target.value)}/></div>
      <p className="mb-3 text-sm text-texto-suave">{t('Lembretes para contato manual. Resolver um lembrete não cria um agendamento nem envia mensagens.')}</p>
      {r.falhou&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
      <div className="grid gap-3 lg:grid-cols-2 xl:grid-cols-3">{pendentes.map(({agenda:a,servicos})=><div key={a.id} className="space-y-2 rounded-lg border border-borda p-4">
        <div className="flex flex-wrap justify-between gap-2"><strong>{a.cliente}</strong><Etiqueta tom={a.retorno!<hoje?'erro':'info'}>{formatarData(a.retorno!)}</Etiqueta></div>
        <p className="text-sm text-texto-suave">{a.profissional} · {servicos.map(s=>s.nome).join(', ')}</p>
        <Botao variante="secundario" disabled={bloqueado} onClick={()=>void gravar(a,a.retorno,true)}>{t('Resolver lembrete')}</Botao>
        <Botao variante="discreto" disabled={bloqueado} onClick={()=>setEditar(a)}>{t('Editar retorno')}</Botao>
      </div>)}</div>
      {!pendentes.length&&<Vazio icone={CalendarClock} titulo={r.carregando?'Carregando...':'Nenhum retorno pendente'}/>}
    </Cartao>
    <Cartao titulo="Histórico de atendimentos">
      <div className="mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Campo rotulo="Data inicial" type="date" max={periodo.dataFim} value={periodo.dataInicio} onChange={e=>e.target.value&&e.target.value<=periodo.dataFim&&setPeriodo(p=>({...p,dataInicio:e.target.value}))}/>
        <Campo rotulo="Data final" type="date" min={periodo.dataInicio} value={periodo.dataFim} onChange={e=>e.target.value&&e.target.value>=periodo.dataInicio&&setPeriodo(p=>({...p,dataFim:e.target.value}))}/>
        <Selecao rotulo="Cliente" textoVazio="Todos" value={cliente} onChange={e=>setCliente(e.target.value)} opcoes={api.pessoaOpcoes(o.dados?.clientes??[])}/>
        <Selecao rotulo="Situação" textoVazio="Todas" value={status} onChange={e=>setStatus(e.target.value)} opcoes={Object.entries(api.ESTADOS).map(([valor,texto])=>({valor,texto}))}/>
      </div>
      {h.falhou&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
      <div className="space-y-3">{[...lista].reverse().map(reg=>{
        const a=reg.agenda
        return <article key={a.id} className="grid gap-3 rounded-lg border border-borda p-4 md:grid-cols-[1fr_1fr_auto]">
          <div className="min-w-0 space-y-1"><span className="text-xs text-texto-suave">{formatarDataHora(a.inicio)}</span><h3 className="break-words font-semibold">{a.cliente}</h3><p className="text-sm text-texto-suave">{a.profissional}</p><Etiqueta tom={a.status==='CONCLUIDO'?'sucesso':'neutro'}>{t(api.ESTADOS[a.status])}</Etiqueta></div>
          <div className="min-w-0 space-y-1"><p className="break-words text-sm">{reg.servicos.map(s=>s.nome).join(' · ')}</p><p className="font-medium">{formatarMoeda(a.valorOrdem??api.total(reg))}</p>{a.observacao&&<p className="whitespace-pre-wrap break-words text-sm text-texto-suave">{a.observacao}</p>}{a.retorno&&<p className="text-sm">{t('Retorno')}: {formatarData(a.retorno)} · {t(a.retornoResolvido?'Resolvido':'Pendente')}</p>}</div>
          <div className="flex flex-wrap items-start gap-2">
            {a.ordemId&&<Link className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium text-primaria hover:bg-realce" to={'/ordens-servico?abrir='+a.ordemId}>{t('Ordem')} #{a.ordemId}</Link>}
            {a.status==='CONCLUIDO'&&<Botao variante="secundario" disabled={bloqueado} onClick={()=>setEditar(a)}>{t(a.retorno?'Editar retorno':'Planejar retorno')}</Botao>}
          </div>
        </article>
      })}</div>
      {!lista.length&&<Vazio icone={Scissors} titulo={h.carregando?'Carregando...':'Nenhum atendimento neste período'}/>}
    </Cartao>
    {editar&&<Modal aberto titulo="Planejar retorno" aoFechar={()=>setEditar(null)}>
      <form onSubmit={salvar} className="space-y-4">
        <p className="font-medium">{editar.cliente}</p>
        <Campo type="date" name="retorno" rotulo="Data de retorno" min={editar.retorno&&editar.retorno<hoje?editar.retorno:hoje} defaultValue={editar.retorno??''}/>
        <p className="text-sm text-texto-suave">{t('Deixe a data em branco para remover o lembrete. Cadastre o novo horário na agenda quando o cliente confirmar.')}</p>
        <Botao type="submit" carregando={ocupado} disabled={bloqueado}>{t('Salvar')}</Botao>
      </form>
    </Modal>}
  </div>
}

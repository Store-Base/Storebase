import { useCallback, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { CalendarDays, CheckCircle, Clock, Croissant, RefreshCw, AlertTriangle, Plus } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto, Botao, Campo, Cartao, Etiqueta, Indicadores, Modal, Selecao, Vazio } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import * as api from '../services/padaria'
import { listarReceitas } from '../services/v45'
import type { Receita, Simulacao } from '../types/v45'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarData, formatarDataHora, formatarMoeda } from '../utils/formatadores'

const ESTADOS: Record<api.EstadoFornada,string> = { PROGRAMADA:'Programada',EM_PRODUCAO:'Em produção',PRODUZIDA:'Produzida',CANCELADA:'Cancelada' }
const txt=(f:FormData,k:string)=>String(f.get(k)??'').trim()
const maisDias=(dias:number)=>{const d=new Date();d.setDate(d.getDate()+dias);return dataIso(d)}
const aberta=(f:api.Fornada)=>f.status==='PROGRAMADA'||f.status==='EM_PRODUCAO'
const tom=(f:api.Fornada)=>f.status==='PRODUZIDA'?'sucesso':f.status==='CANCELADA'?'neutro':f.status==='EM_PRODUCAO'?'aviso':'info'
const num=(n:number)=>n.toLocaleString('pt-BR',{maximumFractionDigits:3})
type Dialogo={tipo:'programar'}|{tipo:'produzir'|'cancelar'|'conferir';f:api.Fornada}

export default function PadariaProducao() {
  const {t}=useIdioma()
  const {pode}=useAcesso()
  const [hoje]=useState(()=>dataIso(new Date()))
  const [ate,setAte]=useState(()=>maisDias(7))
  const [periodo,setPeriodo]=useState(()=>({...ultimosDias(7),dataFim:maisDias(7)}))
  const [aba,setAba]=useState<'agenda'|'validade'>('agenda')
  const [busca,setBusca]=useState('')
  const [estado,setEstado]=useState('')
  const [situacao,setSituacao]=useState('')
  const [dialogo,setDialogo]=useState<Dialogo|null>(null)
  const [ocupado,setOcupado]=useState(false)
  const consultar=useCallback(()=>api.fornadas(periodo.dataInicio,periodo.dataFim),[periodo.dataInicio,periodo.dataFim])
  const consultaValidade=useCallback(()=>api.validades(ate),[ate])
  const agenda=useConsulta(consultar), validades=useConsulta(consultaValidade), receitas=useConsulta(listarReceitas)
  const atualizar=()=>{agenda.recarregar();validades.recarregar();receitas.recarregar()}
  const registros=agenda.dados??[]
  const validade=validades.dados??[]
  const filtrar=(f:api.Fornada)=>[f.id,f.produto,f.observacao,f.producaoId].some(v=>String(v??'').toLowerCase().includes(busca.toLowerCase()))
  async function acao(fn:()=>Promise<unknown>) {
    if(ocupado)return
    setOcupado(true)
    try{await fn();toast.success(t('Salvo com sucesso.'));setDialogo(null)}catch{/* aviso pela API */}
    finally{setOcupado(false);atualizar()}
  }
  const aExibir=registros.filter(f=>filtrar(f)&&(!estado||f.status===estado))
  const aConferir=validade.filter(f=>filtrar(f)&&(!situacao||(situacao==='CONFERIDA'?!!f.conferidaEm:situacao==='PENDENTE'?!f.conferidaEm:situacao==='VENCIDA'?!!f.validade&&f.validade<hoje:!!f.validade&&f.validade===hoje)))
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Planeje fornadas a partir das receitas cadastradas e acompanhe a validade declarada.')}</p>
      <div className="flex flex-wrap gap-2">
        <Link to="/producao" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Receitas e produção')}</Link>
        <Botao variante="secundario" onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao>
        <Botao onClick={()=>setDialogo({tipo:'programar'})}><Plus size={16}/>{t('Nova fornada')}</Botao>
      </div>
    </div>
    <Indicadores itens={[
      {nome:'Fornadas programadas',valor:registros.filter(f=>f.status==='PROGRAMADA').length,icone:CalendarDays},
      {nome:'Em produção',valor:registros.filter(f=>f.status==='EM_PRODUCAO').length,icone:Clock},
      {nome:'Produzidas no período',valor:registros.filter(f=>f.status==='PRODUZIDA').length,icone:CheckCircle},
      {nome:'Validades vencidas sem conferência',valor:validade.filter(f=>f.validade&&f.validade<hoje&&!f.conferidaEm).length,icone:AlertTriangle,tom:'aviso'}
    ]}/>
    <nav aria-label={t('Seção da padaria')} className="flex flex-wrap gap-2 border-b border-borda pb-2">
      <Botao variante={aba==='agenda'?'primario':'discreto'} aria-pressed={aba==='agenda'} onClick={()=>setAba('agenda')}>{t('Agenda de fornadas')}</Botao>
      <Botao variante={aba==='validade'?'primario':'discreto'} aria-pressed={aba==='validade'} onClick={()=>setAba('validade')}>{t('Validades e conferências')}</Botao>
    </nav>
    {(agenda.falhou||validades.falhou||receitas.falhou)&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    {aba==='agenda'&&<Cartao titulo="Agenda de fornadas">
      <div className="mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Campo rotulo="Data inicial" type="date" max={periodo.dataFim} value={periodo.dataInicio} onChange={e=>e.target.value&&e.target.value<=periodo.dataFim&&setPeriodo(p=>({...p,dataInicio:e.target.value}))}/>
        <Campo rotulo="Data final" type="date" min={periodo.dataInicio} value={periodo.dataFim} onChange={e=>e.target.value&&e.target.value>=periodo.dataInicio&&setPeriodo(p=>({...p,dataFim:e.target.value}))}/>
        <Selecao rotulo="Situação" value={estado} onChange={e=>setEstado(e.target.value)} textoVazio="Todas" opcoes={Object.entries(ESTADOS).map(([valor,texto])=>({valor,texto}))}/>
        <Campo rotulo="Buscar fornada" value={busca} onChange={e=>setBusca(e.target.value)}/>
      </div>
      <p className="mb-3 text-sm text-texto-suave">{t('Fornadas em aberto aparecem mesmo fora do período selecionado.')}</p>
      <div className="grid gap-3 lg:grid-cols-2 xl:grid-cols-3">
        {aExibir.map(f=><div key={f.id} className="space-y-3 rounded-lg border border-borda p-4">
          <div className="flex flex-wrap items-center justify-between gap-2"><span className="text-xs text-texto-suave">#{f.id} · {formatarDataHora(f.previstaEm)}</span><Etiqueta tom={tom(f)}>{t(ESTADOS[f.status])}</Etiqueta></div>
          <h3 className="font-semibold">{f.produto}</h3>
          <div className="grid grid-cols-2 gap-2 text-sm"><div><span className="text-texto-suave">{t('Lotes')}</span><p className="font-semibold">{f.lotes}</p></div><div><span className="text-texto-suave">{t('Rendimento previsto')}</span><p className="font-semibold">{num(f.rendimentoPrevisto)}</p></div></div>
          {f.rendimentoReal!==null&&<div className="grid grid-cols-2 gap-2 text-sm"><div><span className="text-texto-suave">{t('Rendimento real')}</span><p className="font-semibold">{num(f.rendimentoReal)}</p></div><div><span className="text-texto-suave">{t('Validade declarada')}</span><p className="font-semibold">{f.validade&&formatarData(f.validade)}</p></div></div>}
          {f.observacao&&<p className="break-words text-sm text-texto-suave">{f.observacao}</p>}
          {f.producaoId&&<p className="text-xs">{t('Produção registrada')} #{f.producaoId}</p>}
          {f.motivo&&<p className="text-sm text-perigo">{t('Motivo')}: {f.motivo}</p>}
          {!f.receitaId&&aberta(f)&&<p className="text-sm text-perigo">{t('Receita excluída. Cancele a fornada.')}</p>}
          <div className="flex flex-wrap gap-2">
            {f.status==='PROGRAMADA'&&<Botao disabled={ocupado||!f.receitaId} onClick={()=>void acao(()=>api.moverFornada(f.id,f.revisao,'EM_PRODUCAO'))}>{t('Iniciar fornada')}</Botao>}
            {f.status==='EM_PRODUCAO'&&<Botao disabled={ocupado||!f.receitaId} onClick={()=>setDialogo({tipo:'produzir',f})}>{t('Registrar produção')}</Botao>}
            {aberta(f)&&<Botao variante="secundario" disabled={ocupado} onClick={()=>setDialogo({tipo:'cancelar',f})}>{t('Cancelar fornada')}</Botao>}
          </div>
        </div>)}
      </div>
      {!aExibir.length&&<Vazio icone={Croissant} titulo={agenda.carregando?'Carregando...':'Nenhuma fornada'}/>}
    </Cartao>}
    {aba==='validade'&&<Cartao titulo="Validades e conferências" acoes={pode('/perdas')?<Link className="text-sm font-medium text-primaria hover:underline" to="/perdas">{t('Perdas e quebras')}</Link>:undefined}>
      <p className="mb-3 text-sm text-texto-suave">{t('As validades são informadas na produção. A conferência não representa saldo por lote, baixa de estoque ou liberação sanitária.')}</p>
      <div className="mb-4 grid gap-3 sm:grid-cols-3">
        <Campo rotulo="Validades até" type="date" value={ate} onChange={e=>e.target.value&&setAte(e.target.value)}/>
        <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={e=>setSituacao(e.target.value)} opcoes={[{valor:'VENCIDA',texto:'Vencidas'},{valor:'HOJE',texto:'Vencem hoje'},{valor:'PENDENTE',texto:'Sem conferência'},{valor:'CONFERIDA',texto:'Conferidas'}]}/>
        <Campo rotulo="Buscar fornada" value={busca} onChange={e=>setBusca(e.target.value)}/>
      </div>
      <div className="divide-y divide-borda">{aConferir.map(f=><div key={f.id} className="flex flex-wrap items-center justify-between gap-3 py-4">
        <div className="min-w-0 flex-1"><strong>#{f.id} · {f.produto}</strong><p className="text-xs text-texto-suave">{t('Produzida')}: {f.produzidaEm&&formatarDataHora(f.produzidaEm)} · {t('Rendimento real')}: {num(f.rendimentoReal??0)}</p>
          {f.conferidaEm&&<p className="break-words text-sm">{t('Última conferência')}: {formatarDataHora(f.conferidaEm)} · {f.conferencia}</p>}</div>
        <div className="flex flex-wrap items-center gap-2"><span>{f.validade&&formatarData(f.validade)}</span><Etiqueta tom={f.validade&&f.validade<hoje?'erro':f.validade===hoje?'aviso':'info'}>{t(f.validade&&f.validade<hoje?'Vencida':f.validade===hoje?'Vence hoje':'Validade futura')}</Etiqueta><Botao variante="secundario" disabled={ocupado} onClick={()=>setDialogo({tipo:'conferir',f})}>{t('Registrar conferência')}</Botao></div>
      </div>)}</div>
      {!aConferir.length&&<Vazio icone={CheckCircle} titulo={validades.carregando?'Carregando...':'Nenhuma fornada no filtro'}/>}
    </Cartao>}
    {dialogo&&<Modal aberto titulo={t(dialogo.tipo==='programar'?'Nova fornada':dialogo.tipo==='produzir'?'Registrar produção':dialogo.tipo==='cancelar'?'Cancelar fornada':'Conferir validade')} aoFechar={()=>setDialogo(null)} largura="grande">
      {dialogo.tipo==='programar'?<FormularioFornada receitas={receitas.dados??[]} hoje={hoje} ocupado={ocupado} salvar={entrada=>acao(()=>api.programar(entrada))}/>:dialogo.tipo==='produzir'?<FormularioProducao f={dialogo.f} hoje={hoje} ocupado={ocupado} salvar={(quantidade,validade)=>acao(()=>api.produzir(dialogo.f.id,dialogo.f.revisao,quantidade,validade))}/>:<form className="space-y-4" onSubmit={e=>{e.preventDefault();const nota=txt(new FormData(e.currentTarget),'nota');void acao(()=>dialogo.tipo==='cancelar'?api.moverFornada(dialogo.f.id,dialogo.f.revisao,'CANCELADA',nota):api.conferir(dialogo.f.id,dialogo.f.revisao,nota))}}>
        <p className="font-semibold">{dialogo.f.produto} · #{dialogo.f.id}</p>
        <AreaTexto rotulo={dialogo.tipo==='cancelar'?'Motivo do cancelamento':'Observação da conferência'} name="nota" maxLength={500} required rows={3}/>
        {dialogo.tipo==='conferir'&&<p className="text-sm text-texto-suave">{t('Registre a conferência física e a ação tomada. Para perdas de estoque, use Perdas e quebras.')}</p>}
        <Botao type="submit" carregando={ocupado} variante={dialogo.tipo==='cancelar'?'perigo':'primario'}>{t('Confirmar')}</Botao>
      </form>}
    </Modal>}
  </div>
}

function Materiais({sim}:{sim:Simulacao}) {
  const {t}=useIdioma()
  return <div className="space-y-2 rounded-md border border-borda p-3">
    <div className="flex flex-wrap justify-between gap-2"><strong>{t('Rendimento previsto')}: {num(sim.quantidadePrevista)}</strong><span>{t('Custo estimado')}: {formatarMoeda(sim.custoMateriais+sim.outrosCustos)}</span></div>
    {sim.materiais.map(m=><div key={m.produtoId} className="flex flex-wrap items-center justify-between gap-2 text-sm"><span>{m.nome} · {num(m.necessario)} {m.unidade}</span><Etiqueta tom={m.falta>0?'erro':'sucesso'}>{m.falta>0?t('Falta')+': '+num(m.falta):t('Estoque suficiente')}</Etiqueta></div>)}
  </div>
}
function FormularioFornada({receitas,hoje,ocupado,salvar}:{receitas:Receita[];hoje:string;ocupado:boolean;salvar:(e:{receitaId:number;previstaEm:string;lotes:number;observacao:string})=>Promise<unknown>}) {
  const {t}=useIdioma()
  const [receita,setReceita]=useState('')
  const [lotes,setLotes]=useState('1')
  const [sim,setSim]=useState<Simulacao|null>(null)
  const [calculando,setCalculando]=useState(false)
  async function ver() {
    setCalculando(true)
    try{setSim(await api.simular(Number(receita),Number(lotes)))}catch{/* aviso pela API */}
    finally{setCalculando(false)}
  }
  function enviar(e:FormEvent<HTMLFormElement>){e.preventDefault();const f=new FormData(e.currentTarget);void salvar({receitaId:Number(receita),previstaEm:txt(f,'prevista'),lotes:Number(lotes),observacao:txt(f,'observacao')})}
  return <form className="space-y-4" onSubmit={enviar}>
    {!receitas.length&&<p className="text-sm text-texto-suave">{t('Cadastre uma receita em Produção antes de programar uma fornada.')}</p>}
    <Selecao rotulo="Receita" required textoVazio="Escolha uma receita" value={receita} disabled={calculando} onChange={e=>{setReceita(e.target.value);setSim(null)}} opcoes={receitas.map(r=>({valor:String(r.id),texto:r.produto}))}/>
    <div className="grid gap-3 sm:grid-cols-2"><Campo rotulo="Data e hora previstas" name="prevista" type="datetime-local" min={hoje+'T00:00'} defaultValue={hoje+'T08:00'} required/><Campo rotulo="Lotes" type="number" min={1} max={10000} value={lotes} disabled={calculando} required onChange={e=>{setLotes(e.target.value);setSim(null)}}/></div>
    <AreaTexto rotulo="Observação" name="observacao" maxLength={500} rows={2}/>
    <Botao variante="secundario" disabled={!receita||!lotes||Number(lotes)<1||Number(lotes)>10000} carregando={calculando} onClick={()=>void ver()}>{t('Simular ingredientes e rendimento')}</Botao>
    {sim&&<Materiais sim={sim}/>}
    <p className="text-sm text-texto-suave">{t('Programar não movimenta o estoque. A produção registrada usa a receita vigente.')}</p>
    <Botao type="submit" disabled={!receita||calculando} carregando={ocupado}>{t('Programar fornada')}</Botao>
  </form>
}
function FormularioProducao({f,hoje,ocupado,salvar}:{f:api.Fornada;hoje:string;ocupado:boolean;salvar:(q:number,v:string)=>Promise<unknown>}) {
  const {t}=useIdioma()
  const consultar=useCallback(()=>f.receitaId?api.simular(f.receitaId,f.lotes):Promise.resolve(null),[f.receitaId,f.lotes])
  const q=useConsulta(consultar)
  return <form className="space-y-4" onSubmit={e=>{e.preventDefault();const dados=new FormData(e.currentTarget);void salvar(Number(txt(dados,'rendimento')),txt(dados,'validade'))}}>
    <h3 className="font-semibold">{f.produto} · {f.lotes} {t('lotes')}</h3>
    {q.dados?<Materiais sim={q.dados}/>:<p className="text-sm text-texto-suave">{t(q.falhou?'Não foi possível simular a receita.':'Carregando...')}</p>}
    <div className="grid gap-3 sm:grid-cols-2"><Campo rotulo="Rendimento real" name="rendimento" type="number" step="0.001" min="0.001" max="999999999" defaultValue={f.rendimentoPrevisto} required/><Campo rotulo="Validade declarada" name="validade" type="date" min={hoje} required/></div>
    <p className="text-sm text-texto-suave">{t('A validade deve ser determinada pelo responsável. Ao registrar, os ingredientes serão baixados e o produto entrará no estoque comum.')}</p>
    <Botao type="submit" carregando={ocupado} disabled={!q.dados||q.dados.materiais.some(m=>m.falta>0)}>{t('Confirmar produção')}</Botao>
  </form>
}

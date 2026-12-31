import { useCallback, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { CalendarDays, Cake, CheckCircle, Clock, Plus, RefreshCw, AlertTriangle } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto, Botao, Campo, Cartao, Etiqueta, Indicadores, Modal, Selecao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import * as api from '../services/padaria'
import { listarOrcamentos } from '../services/orcamentos'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarData, formatarDataHora, formatarMoeda } from '../utils/formatadores'
const ESTADOS:Record<api.EstadoEncomenda,string>={SOLICITADA:'Solicitada',CONFIRMADA:'Confirmada',EM_PRODUCAO:'Em produção',PRONTA:'Pronta',ENTREGUE:'Entregue',CANCELADA:'Cancelada'}
const PROXIMO:Partial<Record<api.EstadoEncomenda,[api.EstadoEncomenda,string]>>={SOLICITADA:['CONFIRMADA','Confirmar encomenda'],CONFIRMADA:['EM_PRODUCAO','Iniciar encomenda'],EM_PRODUCAO:['PRONTA','Marcar pronta'],PRONTA:['ENTREGUE','Registrar retirada']}
const txt=(f:FormData,k:string)=>String(f.get(k)??'').trim()
const aberta=(c:api.Encomenda)=>c.status!=='ENTREGUE'&&c.status!=='CANCELADA'
const buscarOrcamentos=()=>listarOrcamentos('ABERTO')
const maisDias=(n:number)=>{const d=new Date();d.setDate(d.getDate()+n);return dataIso(d)}
type Dialogo={tipo:'novo'}|{tipo:'editar'|'cancelar';c:api.Encomenda}

export default function EncomendasPadaria() {
  const {t}=useIdioma()
  const [hoje]=useState(()=>dataIso(new Date()))
  const [periodo,setPeriodo]=useState(()=>({...ultimosDias(7),dataFim:maisDias(14)}))
  const [busca,setBusca]=useState('')
  const [estado,setEstado]=useState('')
  const [dialogo,setDialogo]=useState<Dialogo|null>(null)
  const [ocupado,setOcupado]=useState(false)
  const consultar=useCallback(()=>api.encomendas(periodo.dataInicio,periodo.dataFim),[periodo.dataInicio,periodo.dataFim])
  const q=useConsulta(consultar), orcamentos=useConsulta(buscarOrcamentos)
  const atualizar=()=>{q.recarregar();orcamentos.recarregar()}
  const registros=q.dados??[]
  const lista=registros.filter(c=>(!estado||estado===c.status)&&[c.id,c.comprador,c.descricao,c.orcamentoId,c.personalizacao].some(v=>String(v??'').toLowerCase().includes(busca.toLowerCase())))
  const atrasada=(c:api.Encomenda)=>aberta(c)&&c.retiradaEm.slice(0,10)<hoje
  async function acao(fn:()=>Promise<unknown>) {
    if(ocupado)return
    setOcupado(true)
    try{await fn();toast.success(t('Salvo com sucesso.'));setDialogo(null)}catch{/* aviso pela API */}
    finally{setOcupado(false);atualizar()}
  }
  function salvar(e:FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if(!dialogo)return
    const f=new FormData(e.currentTarget)
    if(dialogo.tipo==='cancelar'){void acao(()=>api.moverEncomenda(dialogo.c.id,dialogo.c.revisao,'CANCELADA',txt(f,'motivo')));return}
    const entrada={retiradaEm:txt(f,'retirada'),descricao:txt(f,'descricao'),personalizacao:txt(f,'personalizacao')}
    void acao(()=>dialogo.tipo==='novo'?api.reservar({...entrada,orcamentoId:Number(txt(f,'orcamento'))}):api.remarcar(dialogo.c.id,dialogo.c.revisao,entrada))
  }
  const emUso=new Set(registros.map(c=>c.orcamentoId))
  const disponiveis=(orcamentos.dados??[]).filter(o=>o.status==='ABERTO'&&!o.vencido&&!emUso.has(o.id)&&o.itens?.length!==0)
  return <div className="space-y-5">
    <div className="flex flex-wrap justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Organize pedidos personalizados e retiradas a partir de orçamentos existentes.')}</p>
      <div className="flex flex-wrap gap-2"><Link to="/orcamentos" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Orçamentos')}</Link><Botao variante="secundario" onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao><Botao onClick={()=>setDialogo({tipo:'novo'})}><Plus size={16}/>{t('Nova encomenda')}</Botao></div>
    </div>
    <Indicadores itens={[{nome:'Encomendas abertas',valor:registros.filter(aberta).length,icone:CalendarDays},{nome:'Em produção',valor:registros.filter(c=>c.status==='EM_PRODUCAO').length,icone:Clock},{nome:'Prontas para retirada',valor:registros.filter(c=>c.status==='PRONTA').length,icone:CheckCircle},{nome:'Retiradas atrasadas',valor:registros.filter(atrasada).length,icone:AlertTriangle,tom:'aviso'}]}/>
    <Cartao titulo="Agenda de encomendas">
      <div className="mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Campo rotulo="Data inicial" type="date" max={periodo.dataFim} value={periodo.dataInicio} onChange={e=>e.target.value&&e.target.value<=periodo.dataFim&&setPeriodo(p=>({...p,dataInicio:e.target.value}))}/>
        <Campo rotulo="Data final" type="date" min={periodo.dataInicio} value={periodo.dataFim} onChange={e=>e.target.value&&e.target.value>=periodo.dataInicio&&setPeriodo(p=>({...p,dataFim:e.target.value}))}/>
        <Selecao rotulo="Situação" textoVazio="Todas" value={estado} onChange={e=>setEstado(e.target.value)} opcoes={Object.entries(ESTADOS).map(([valor,texto])=>({valor,texto}))}/>
        <Campo rotulo="Buscar encomenda" value={busca} onChange={e=>setBusca(e.target.value)}/>
      </div>
      <p className="mb-3 text-sm text-texto-suave">{t('A entrega exige que o orçamento vinculado tenha sido convertido em uma venda válida. Encomendas não reservam estoque.')}</p>
      {(q.falhou||orcamentos.falhou)&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
      <div className="grid gap-4 lg:grid-cols-2 xl:grid-cols-3">{lista.map(c=>{
        const proximo=PROXIMO[c.status]
        const impedida=c.statusOrcamento==='perdido'||c.vendaCancelada||(proximo?.[0]==='CONFIRMADA'&&c.statusOrcamento!=='convertido'&&c.venceEm<hoje)
        return <div key={c.id} className="space-y-3 rounded-lg border border-borda p-4">
          <div className="flex flex-wrap items-center justify-between gap-2"><span className="text-xs text-texto-suave">#{c.id} · {formatarDataHora(c.retiradaEm)}</span><Etiqueta tom={c.status==='CANCELADA'?'neutro':c.status==='ENTREGUE'||c.status==='PRONTA'?'sucesso':atrasada(c)?'erro':'info'}>{t(ESTADOS[c.status])}</Etiqueta></div>
          <div><h3 className="break-words font-semibold">{c.descricao}</h3><p className="text-sm text-texto-suave">{c.comprador}</p></div>
          {c.personalizacao&&<p className="whitespace-pre-wrap break-words rounded-md bg-fundo p-2 text-sm">{c.personalizacao}</p>}
          <div className="flex flex-wrap items-center justify-between gap-2"><Link to={'/orcamentos?busca='+c.orcamentoId} className="font-medium text-primaria hover:underline">{t('Orçamento')} #{c.orcamentoId} · {t('Versão')} {c.versaoOrcamento}</Link><strong>{formatarMoeda(c.valorVenda??c.valorOrcamento)}</strong></div>
          {c.vendaId?<Etiqueta tom={c.vendaCancelada?'erro':'sucesso'}>{t(c.vendaCancelada?'Venda cancelada':'Venda registrada')} #{c.vendaId}</Etiqueta>:<p className="text-xs text-texto-suave">{t('Validade do orçamento')}: {formatarData(c.venceEm)}</p>}
          {atrasada(c)&&<p className="text-sm text-perigo">{t('Retirada atrasada')}</p>}
          {c.statusOrcamento==='perdido'&&<p className="text-sm text-perigo">{t('Orçamento marcado como não fechado.')}</p>}
          {c.status==='PRONTA'&&!c.vendaId&&<p className="text-sm text-texto-suave">{t('Converta o orçamento em Vendas antes de registrar a retirada.')}</p>}
          {c.motivo&&<p className="break-words text-sm text-perigo">{t('Motivo')}: {c.motivo}</p>}
          {aberta(c)&&<div className="flex flex-wrap gap-2">
            {proximo&&<Botao disabled={ocupado||impedida||(proximo[0]==='ENTREGUE'&&!c.vendaId)} onClick={()=>void acao(()=>api.moverEncomenda(c.id,c.revisao,proximo[0]))}>{t(proximo[1])}</Botao>}
            <Botao variante="secundario" disabled={ocupado} onClick={()=>setDialogo({tipo:'editar',c})}>{t('Editar retirada')}</Botao>
            <Botao variante="discreto" disabled={ocupado|| (!!c.vendaId&&!c.vendaCancelada)} onClick={()=>setDialogo({tipo:'cancelar',c})}>{t('Cancelar encomenda')}</Botao>
          </div>}
        </div>
      })}</div>
      {!lista.length&&<Vazio icone={Cake} titulo={q.carregando?'Carregando...':'Nenhuma encomenda'}/>}
    </Cartao>
    {dialogo&&<Modal aberto titulo={t(dialogo.tipo==='novo'?'Nova encomenda':dialogo.tipo==='editar'?'Editar retirada':'Cancelar encomenda')} aoFechar={()=>setDialogo(null)} largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        {dialogo.tipo==='cancelar'?<><strong>{dialogo.c.descricao} · #{dialogo.c.id}</strong><AreaTexto name="motivo" rotulo="Motivo do cancelamento" required maxLength={500}/></>:<>
          {dialogo.tipo==='novo'&&<><Selecao rotulo="Orçamento" name="orcamento" required textoVazio="Escolha um orçamento vigente" opcoes={disponiveis.map(o=>({valor:String(o.id),texto:'#'+o.id+' · '+o.clienteNome+' · '+formatarMoeda(o.valorTotal)}))}/>{!disponiveis.length&&<p className="text-sm text-texto-suave">{t('Crie um orçamento aberto e vigente antes de cadastrar a encomenda.')}</p>}</>}
          <Campo rotulo="Descrição da encomenda" name="descricao" defaultValue={dialogo.tipo==='editar'?dialogo.c.descricao:''} maxLength={200} required/>
          <Campo rotulo="Data e hora da retirada" type="datetime-local" name="retirada" min={hoje+'T00:00'} defaultValue={dialogo.tipo==='editar'?dialogo.c.retiradaEm.slice(0,16):hoje+'T14:00'} required/>
          <AreaTexto name="personalizacao" rotulo="Personalização e observações" rows={4} maxLength={1000} defaultValue={dialogo.tipo==='editar'?dialogo.c.personalizacao??'':''}/>
        </>}
        <Botao type="submit" carregando={ocupado} disabled={dialogo.tipo==='novo'&&!disponiveis.length} variante={dialogo.tipo==='cancelar'?'perigo':'primario'}>{t(dialogo.tipo==='cancelar'?'Confirmar cancelamento':'Salvar')}</Botao>
      </form>
    </Modal>}
  </div>
}

import { useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ClipboardList,Clock,FileCheck,Plus,Printer,RefreshCw } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto,Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { formatarDataHora,formatarMoeda } from '../utils/formatadores'
import * as api from '../services/grafica'
import { Especificacao } from '../components/grafica/Especificacao'

function Campos({p}:{p?:api.Pedido}){
  return <div className="space-y-3">
    <div className="grid gap-3 sm:grid-cols-2">
      <Campo rotulo="Título do pedido" name="titulo" maxLength={120} required defaultValue={p?.titulo}/>
      <Selecao rotulo="Tipo de trabalho" name="tipo" required defaultValue={p?.tipo??'IMPRESSAO'} opcoes={api.op(api.TIPOS)}/>
      <Campo rotulo="Material" name="material" maxLength={120} required defaultValue={p?.material}/>
      <Campo rotulo="Formato e dimensões" name="formato" maxLength={80} required defaultValue={p?.formato}/>
      <Campo rotulo="Acabamento" name="acabamento" maxLength={120} defaultValue={p?.acabamento??''}/>
      <Campo rotulo="Tiragem" name="tiragem" min={1} max={1000000} type="number" required defaultValue={p?.tiragem??1}/>
      <Selecao rotulo="Cores" name="cores" required defaultValue={p?.cores??'COLORIDO'} opcoes={api.op(api.CORES)}/>
      <Selecao rotulo="Faces" name="faces" required defaultValue={p?.faces??'FRENTE'} opcoes={api.op(api.FACES)}/>
      <Campo rotulo="Prazo de entrega" name="prazo" type="datetime-local" required defaultValue={p?.prazo.slice(0,16)}/>
    </div>
    <AreaTexto rotulo="Observações de produção" name="observacao" rows={2} maxLength={500} defaultValue={p?.observacao??''}/>
  </div>
}
function entrada(d:FormData,p?:api.Pedido):api.Entrada{
  return {orcamentoId:p?.orcamentoId??Number(d.get('orcamentoId')),revisao:p?.revisao??0,titulo:String(d.get('titulo')),tipo:String(d.get('tipo')) as api.Entrada['tipo'],material:String(d.get('material')),formato:String(d.get('formato')),acabamento:String(d.get('acabamento')),cores:String(d.get('cores')) as api.Entrada['cores'],faces:String(d.get('faces')) as api.Entrada['faces'],tiragem:Number(d.get('tiragem')),prazo:String(d.get('prazo')),observacao:String(d.get('observacao'))}
}
function Estado({p}:{p:api.Pedido}){
  const {t}=useIdioma()
  return <Etiqueta tom={api.atrasado(p)?'aviso':p.status==='ENTREGUE'||p.status==='PRONTA'?'sucesso':p.status==='CANCELADA'?'neutro':'info'}>{t(api.ESTADOS[p.status])}{api.atrasado(p)?' · '+t('Atrasado'):''}</Etiqueta>
}
type Acao='editar'|'prazo'|'arte'|'aprovar'|'reprovar'|'entregar'|'cancelar'
function Detalhe({d,ocupado,acao,setAcao,executar,fechar}:{d:api.Detalhe;ocupado:boolean;acao:Acao|null;setAcao:(a:Acao|null)=>void;executar:(f:()=>Promise<api.Detalhe>)=>Promise<void>;fechar:()=>void}){
  const {t}=useIdioma(),p=d.pedido,a=d.artes[0]
  const livre=api.preProducao(p.status),aberto=!api.terminal(p.status),vendaValida=p.statusOrcamento==='convertido'&&!!p.vendaId&&!p.vendaCancelada
  function salvar(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(ocupado)return
    const f=new FormData(e.currentTarget)
    const valor=(nome:string)=>String(f.get(nome)??'')
    switch(acao){
      case 'editar':void executar(()=>api.salvar(entrada(f,p),p.id));break
      case 'prazo':void executar(()=>api.prazo(p,valor('prazo')));break
      case 'arte':void executar(()=>api.arte(p,valor('referencia'),valor('observacao')));break
      case 'aprovar':case 'reprovar':void executar(()=>api.decidir(p,a,acao==='aprovar'?'APROVADA':'REPROVADA',valor('aprovador'),valor('motivo')));break
      case 'entregar':void executar(()=>api.entregar(p));break
      case 'cancelar':void executar(()=>api.cancelar(p,valor('motivo')));break
    }
  }
  return <Modal aberto titulo={t('Pedido gráfico')+' #'+p.id} largura="grande" aoFechar={()=>!ocupado&&fechar()}>
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2"><div className="min-w-0"><h3 className="font-semibold break-words">{p.titulo}</h3><p className="text-sm text-texto-suave break-words">{p.cliente} · {t('Orçamento')} #{p.orcamentoId} · {formatarMoeda(p.total)}</p></div><Estado p={p}/></div>
      <Especificacao p={p}/>
      <div className="rounded-lg bg-realce p-3 text-sm space-y-1">
        <p>{t('Faturamento')}: {p.vendaCancelada?t('Venda cancelada'):vendaValida?t('Venda')+' #'+p.vendaId:p.statusOrcamento==='perdido'?t('Não fechado'):t('Orçamento aberto')}</p>
        <Link className="font-medium underline" to="/orcamentos">{t('Abrir Orçamentos')}</Link>
        {p.status==='ARTE_APROVADA'&&!d.arteCompativel&&<p role="alert" className="text-perigo">{t('A arte não corresponde mais ao orçamento. Envie uma nova versão.')}</p>}
        {p.conferencia&&<p className="break-words">{t('Conferência')}: {p.conferencia}</p>}
        {p.motivo&&<p className="break-words">{t('Motivo')}: {p.motivo}</p>}
      </div>
      {aberto&&!acao&&<div className="flex flex-wrap gap-2">
        {livre&&<><Botao variante="secundario" disabled={ocupado} onClick={()=>setAcao('editar')}>{t('Editar especificações')}</Botao><Botao disabled={ocupado} onClick={()=>setAcao('arte')}>{t('Registrar versão da arte')}</Botao></>}
        {p.status==='ARTE_EM_APROVACAO'&&a?.status==='PENDENTE'&&<><Botao disabled={ocupado} onClick={()=>setAcao('aprovar')}>{t('Registrar aprovação')}</Botao><Botao variante="secundario" disabled={ocupado} onClick={()=>setAcao('reprovar')}>{t('Reprovar arte')}</Botao></>}
        <Botao variante="secundario" disabled={ocupado} onClick={()=>setAcao('prazo')}>{t('Reagendar prazo')}</Botao>
        {p.status==='PRONTA'&&<Botao disabled={ocupado||!vendaValida} onClick={()=>setAcao('entregar')}>{t('Confirmar entrega')}</Botao>}
        {!vendaValida&&<Botao variante="secundario" disabled={ocupado} onClick={()=>setAcao('cancelar')}>{t('Cancelar pedido')}</Botao>}
      </div>}
      {p.status==='PRONTA'&&!vendaValida&&<p className="text-sm text-texto-suave">{t('Converta o orçamento em venda válida antes de confirmar a entrega.')}</p>}
      {acao&&<form key={acao} onSubmit={salvar} className="rounded-lg border border-borda p-4 space-y-3">
        {acao==='editar'&&<><p className="text-sm text-texto-suave">{t('Editar especificações exige nova aprovação da arte.')}</p><Campos p={p}/></>}
        {acao==='prazo'&&<Campo rotulo="Prazo de entrega" name="prazo" type="datetime-local" required defaultValue={p.prazo.slice(0,16)}/>}
        {acao==='arte'&&<><Campo rotulo="Referência da arte" name="referencia" maxLength={300} required placeholder={t('Ex.: folder-v2.pdf')}/><AreaTexto rotulo="Observação" name="observacao" maxLength={500} rows={2}/><p className="text-sm text-texto-suave">{t('Informe a referência do arquivo externo. O sistema não envia nem armazena a imagem.')}</p></>}
        {acao==='aprovar'&&<><Campo rotulo="Nome de quem aprovou" name="aprovador" maxLength={120} required/><AreaTexto rotulo="Observação da decisão" name="motivo" maxLength={300} rows={2}/><p className="text-sm text-texto-suave">{t('Registro manual da aprovação recebida; não é assinatura digital.')}</p></>}
        {(acao==='reprovar'||acao==='cancelar')&&<AreaTexto rotulo="Motivo" name="motivo" rows={3} maxLength={300} required/>}
        {acao==='entregar'&&<p>{t('Confirme que o pedido foi entregue ao cliente.')}</p>}
        <div className="flex gap-2 flex-wrap"><Botao type="submit" carregando={ocupado}>{t('Confirmar')}</Botao><Botao variante="secundario" disabled={ocupado} onClick={()=>setAcao(null)}>{t('Voltar')}</Botao></div>
      </form>}
      <section className="space-y-2"><h3 className="font-semibold">{t('Histórico de artes')}</h3>
        {!d.artes.length&&<p className="text-sm text-texto-suave">{t('Nenhuma arte registrada.')}</p>}
        {d.artes.map(arte=><article key={arte.id} className="rounded-md border border-borda p-3 space-y-1 min-w-0">
          <div className="flex flex-wrap items-center justify-between gap-2"><strong>{t('Versão')} {arte.numero}</strong><Etiqueta tom={arte.status==='APROVADA'?'sucesso':arte.status==='REPROVADA'?'erro':'neutro'}>{t(api.ARTES[arte.status])}</Etiqueta></div>
          <p className="text-sm break-all">{arte.referencia}</p><p className="text-xs text-texto-suave">{formatarDataHora(arte.criadaEm)}</p>
          {arte.observacao&&<p className="text-sm break-words">{arte.observacao}</p>}
          {arte.decididaEm&&<p className="text-xs text-texto-suave">{t('Decisão')}: {formatarDataHora(arte.decididaEm)} · {t('Funcionário')} #{arte.decididaPor}</p>}
          {arte.aprovador&&<p className="text-sm break-words">{t('Aprovador')}: {arte.aprovador}</p>}
          {arte.motivo&&<p className="text-sm break-words">{arte.motivo}</p>}
        </article>)}
      </section>
    </div>
  </Modal>
}
export default function GraficaPedidos(){
  const {t}=useIdioma(),{pode}=useAcesso(),q=useConsulta(api.pedidos)
  const [busca,setBusca]=useState(''),[filtro,setFiltro]=useState(''),[ocupado,setOcupado]=useState(false)
  const [novo,setNovo]=useState<api.Opcao[]|null>(null),[detalhe,setDetalhe]=useState<api.Detalhe|null>(null),[acao,setAcao]=useState<Acao|null>(null)
  const lista=q.dados??[],bloqueado=ocupado||q.falhou||q.atualizando
  const filtrados=lista.filter(p=>(p.titulo+' '+p.cliente+' '+p.orcamentoId+' '+p.id).toLowerCase().includes(busca.toLowerCase())&&(!filtro||p.status===filtro))
  async function abrirNovo(){
    setOcupado(true);try{setNovo(await api.opcoes())}catch{/* aviso pela API */}finally{setOcupado(false)}
  }
  async function abrir(id:number){
    setOcupado(true);try{setDetalhe(await api.detalhe(id));setAcao(null)}catch{/* aviso pela API */}finally{setOcupado(false)}
  }
  async function executar(f:()=>Promise<api.Detalhe>){
    setOcupado(true);try{setDetalhe(await f());setNovo(null);setAcao(null);toast.success(t('Salvo com sucesso.'))}catch{/* aviso pela API */}finally{setOcupado(false);q.recarregar()}
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap justify-between gap-3 items-center"><p className="text-sm text-texto-suave">{t('Acompanhe especificações, aprovação da arte, produção e entrega.')}</p><div className="flex flex-wrap gap-2">
      {pode('/grafica/fila')&&<Link to="/grafica/fila" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Fila de produção gráfica')}</Link>}
      <Botao variante="secundario" disabled={ocupado} onClick={q.recarregar}><RefreshCw size={16}/>{t('Atualizar')}</Botao><Botao disabled={bloqueado} onClick={abrirNovo}><Plus size={16}/>{t('Novo pedido gráfico')}</Botao></div></div>
    <Indicadores itens={[{nome:'Pedidos ativos',valor:lista.filter(p=>!api.terminal(p.status)).length,icone:ClipboardList},{nome:'Aguardando aprovação',valor:lista.filter(p=>p.status==='ARTE_EM_APROVACAO').length,icone:FileCheck},{nome:'Atrasados',valor:lista.filter(api.atrasado).length,icone:Clock,tom:'aviso'},{nome:'Prontos',valor:lista.filter(p=>p.status==='PRONTA').length,icone:Printer,tom:'sucesso'}]}/>
    {q.falhou&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    <Cartao titulo="Pedidos gráficos"><div className="mb-4 grid gap-3 sm:grid-cols-2"><Campo rotulo="Buscar pedido ou cliente" value={busca} onChange={e=>setBusca(e.target.value)}/><Selecao rotulo="Situação" textoVazio="Todas" value={filtro} onChange={e=>setFiltro(e.target.value)} opcoes={api.op(api.ESTADOS)}/></div>
      <div className="grid gap-3 lg:grid-cols-2">{filtrados.map(p=><article key={p.id} className="min-w-0 rounded-lg border border-borda p-4 space-y-3">
        <div className="flex flex-wrap justify-between gap-2"><div className="min-w-0"><h3 className="font-semibold break-words">{p.titulo}</h3><p className="text-sm text-texto-suave break-words">{p.cliente} · {t('Orçamento')} #{p.orcamentoId}</p></div><Estado p={p}/></div>
        <p className="text-sm break-words">{t(api.TIPOS[p.tipo])} · {p.tiragem.toLocaleString('pt-BR')} · {p.formato}</p><p className="text-sm">{t('Prazo de entrega')}: <strong>{formatarDataHora(p.prazo)}</strong></p>
        <div className="flex flex-wrap items-center justify-between gap-2"><strong>{formatarMoeda(p.total)}</strong><Botao variante="secundario" disabled={bloqueado} onClick={()=>abrir(p.id)}>{t('Ver pedido')}</Botao></div>
      </article>)}</div>{!filtrados.length&&<Vazio icone={Printer} titulo={q.carregando?'Carregando...':'Nenhum pedido gráfico encontrado'}/>}</Cartao>
    {novo&&<Modal aberto titulo="Novo pedido gráfico" largura="grande" aoFechar={()=>!ocupado&&setNovo(null)}>
      {novo.length? <form className="space-y-4" onSubmit={e=>{e.preventDefault();if(!ocupado){const f=new FormData(e.currentTarget);void executar(()=>api.salvar(entrada(f)))}}}>
        <Selecao rotulo="Orçamento vinculado" name="orcamentoId" required textoVazio="Selecione" opcoes={novo.map(o=>({valor:String(o.id),texto:'#'+o.id+' · '+o.cliente+' · '+formatarMoeda(o.total)}))}/>
        <Campos/><p className="text-sm text-texto-suave">{t('As especificações são informativas. Quantidades, preço e faturamento seguem o orçamento vinculado.')}</p><Botao type="submit" carregando={ocupado}>{t('Salvar')}</Botao>
      </form>:<div className="space-y-3"><p>{t('Crie um orçamento aberto e vigente com cliente e itens antes de cadastrar o pedido gráfico.')}</p><Link className="underline" to="/orcamentos">{t('Abrir Orçamentos')}</Link></div>}
    </Modal>}
    {detalhe&&<Detalhe key={detalhe.pedido.id} d={detalhe} ocupado={ocupado} acao={acao} setAcao={setAcao} executar={executar} fechar={()=>setDetalhe(null)}/>}
  </div>
}

import { useCallback, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { Plus, RefreshCw, Utensils, Clock, CheckCircle, ReceiptText } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto, Botao, Campo, Cartao, Etiqueta, Indicadores, Modal, Selecao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAuth } from '../hooks/useAuth'
import * as api from '../services/restaurante'
import { SETORES, PREPAROS, PROXIMO } from '../utils/restaurante'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarMoeda, formatarDataHora } from '../utils/formatadores'

const TIPOS = { MESA: 'Mesa', BALCAO: 'Balcão', RETIRADA: 'Retirada' }
const SITUACOES = { ABERTA: 'Aberta', FECHADA: 'Fechada', CANCELADA: 'Cancelada' }
const txt = (f: FormData, k: string) => String(f.get(k) ?? '').trim()
const opcoes = (obj: Record<string,string>) => Object.entries(obj).map(([valor,texto]) => ({ valor,texto }))
type Dialogo = { tipo: 'mesa'; mesa?: api.Mesa } | { tipo: 'cardapio'; item?: api.Cardapio } |
  { tipo: 'abrir'; mesa?: api.Mesa } | { tipo: 'detalhe'; id: number }

export default function Restaurante() {
  const { t } = useIdioma()
  const { sessao } = useAuth()
  const podeVender = sessao?.cargo === 'ADMINISTRADOR' || !!sessao?.telas.some(tela => tela === 'VENDAS' || tela === 'PDV')
  const podeCozinha = sessao?.cargo === 'ADMINISTRADOR' || !!sessao?.telas.includes('COZINHA_RESTAURANTE')
  const [aba,setAba] = useState<'atendimento' | 'cardapio' | 'historico'>('atendimento')
  const [dialogo,setDialogo] = useState<Dialogo | null>(null)
  const [periodo,setPeriodo] = useState(() => ultimosDias(30))
  const [hoje] = useState(() => dataIso(new Date()))
  const [busca,setBusca] = useState('')
  const [ocupado,setOcupado] = useState(false)
  const mesas = useConsulta(api.mesas)
  const cardapio = useConsulta(api.cardapio)
  const produtos = useConsulta(api.produtos)
  const consulta = useCallback(() => api.comandas(periodo.dataInicio,periodo.dataFim),[periodo.dataInicio,periodo.dataFim])
  const comandas = useConsulta(consulta)
  const list = comandas.dados ?? []
  const ativas = list.filter(c => c.status === 'ABERTA')
  const historico = list.filter(c => c.status !== 'ABERTA')
  const livres = (mesas.dados ?? []).filter(m => m.ativo && m.comandaId === null)
  const atualizar = () => { mesas.recarregar(); cardapio.recarregar(); produtos.recarregar(); comandas.recarregar() }
  const fecharDialogo = () => { setDialogo(null); atualizar() }
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (ocupado || !dialogo) return
    const f = new FormData(e.currentTarget)
    setOcupado(true)
    try {
      if (dialogo.tipo === 'mesa') await api.salvarMesa(dialogo.mesa?.id ?? null,{ nome:txt(f,'nome'),lugares:Number(txt(f,'lugares')),ativo:f.get('ativo') === 'on',revisao:dialogo.mesa?.revisao ?? 0 })
      if (dialogo.tipo === 'cardapio') await api.salvarCardapio(Number(txt(f,'produto')),{ categoria:txt(f,'categoria'),setor:txt(f,'setor') as api.Setor,ativo:f.get('ativo') === 'on' })
      if (dialogo.tipo === 'abrir') {
        const tipo = txt(f,'tipo') as api.Tipo
        const d = await api.abrir({ tipo,mesaId:tipo === 'MESA' ? Number(txt(f,'mesa')) : null,identificacao:txt(f,'identificacao') })
        setDialogo({tipo:'detalhe',id:d.comanda.id}); atualizar(); return
      }
      toast.success(t('Salvo com sucesso.')); fecharDialogo()
    } catch { /* aviso pela API */ } finally { setOcupado(false) }
  }
  const filtrar = (c: api.Comanda) => [c.id,c.local,c.identificacao,c.vendaId].some(v => String(v ?? '').toLowerCase().includes(busca.toLowerCase()))
  const listaComandas = (dados: api.Comanda[]) => <div className="divide-y divide-borda">
    {dados.filter(filtrar).map(c => <button key={c.id} type="button" className="flex w-full flex-wrap items-center justify-between gap-3 px-2 py-4 text-left hover:bg-realce" onClick={() => setDialogo({tipo:'detalhe',id:c.id})}>
      <div><div className="font-semibold">#{c.id} · {c.local} {c.identificacao && ' · ' + c.identificacao}</div><div className="text-xs text-texto-suave">{formatarDataHora(c.abertaEm)} {c.vendaId && ' · ' + t('Venda') + ' #' + c.vendaId}</div></div>
      <div className="flex items-center gap-3"><Etiqueta tom={c.status === 'CANCELADA' || c.vendaCancelada ? 'erro' : c.status === 'FECHADA' ? 'sucesso' : 'aviso'}>{t(c.vendaCancelada ? 'Venda cancelada' : SITUACOES[c.status])}</Etiqueta><strong>{formatarMoeda(c.totalVenda ?? c.subtotal)}</strong></div>
    </button>)}
    {!dados.filter(filtrar).length && <Vazio icone={ReceiptText} titulo="Nenhuma comanda"/>}
  </div>
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Gerencie mesas, pedidos e atendimento no balcão.')}</p>
      <div className="flex flex-wrap gap-2">
        {podeCozinha && <Link className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce" to="/restaurante/cozinha">{t('Fila de preparo')}</Link>}
        <Botao variante="secundario" onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao>
        <Botao onClick={() => setDialogo({tipo:'abrir'})}><Plus size={16}/>{t('Nova comanda')}</Botao>
      </div>
    </div>
    <Indicadores itens={[{nome:'Mesas livres',valor:livres.length,icone:Utensils},{nome:'Comandas abertas',valor:ativas.length,icone:Clock},{nome:'Consumo em aberto',valor:formatarMoeda(ativas.reduce((n,c) => n+c.subtotal,0)),icone:ReceiptText},{nome:'Comandas fechadas no período',valor:historico.filter(c=>c.status==='FECHADA'&&!c.vendaCancelada).length,icone:CheckCircle}]}/>
    <nav aria-label={t('Seção do restaurante')} className="flex flex-wrap gap-2 border-b border-borda pb-2">
      {([['atendimento','Mesas e comandas'],['cardapio','Cardápio'],['historico','Histórico']] as const).map(([valor,texto]) => <Botao key={valor} variante={valor===aba?'primario':'discreto'} aria-pressed={aba===valor} onClick={()=>setAba(valor)}>{t(texto)}</Botao>)}
    </nav>
    {(mesas.falhou || comandas.falhou || cardapio.falhou) && <p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    {aba === 'atendimento' && <>
      <Cartao titulo="Mesas" acoes={<Botao variante="secundario" onClick={()=>setDialogo({tipo:'mesa'})}><Plus size={16}/>{t('Nova mesa')}</Botao>}>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {(mesas.dados ?? []).map(m => <div key={m.id} className="space-y-3 rounded-lg border border-borda p-3">
            <div className="flex items-center justify-between gap-2"><strong>{m.nome}</strong><Etiqueta tom={!m.ativo?'neutro':m.comandaId?'aviso':'sucesso'}>{t(!m.ativo?'Inativa':m.comandaId?'Ocupada':'Livre')}</Etiqueta></div>
            <p className="text-sm text-texto-suave">{m.lugares} {t('lugares')}</p>
            <div className="flex flex-wrap gap-2">
              {m.ativo && <Botao className="flex-1" variante={m.comandaId?'secundario':'primario'} onClick={()=>setDialogo(m.comandaId?{tipo:'detalhe',id:m.comandaId}:{tipo:'abrir',mesa:m})}>{t(m.comandaId?'Ver comanda':'Abrir comanda')}</Botao>}
              <Botao variante="discreto" onClick={()=>setDialogo({tipo:'mesa',mesa:m})}>{t('Editar')}</Botao>
            </div>
          </div>)}
        </div>
        {!mesas.dados?.length && <Vazio icone={Utensils} titulo="Nenhuma mesa cadastrada"/>}
      </Cartao>
      <Cartao titulo="Comandas abertas"><Campo rotulo="Buscar comanda" value={busca} onChange={e=>setBusca(e.target.value)}/>{listaComandas(ativas)}</Cartao>
    </>}
    {aba === 'cardapio' && <Cartao titulo="Cardápio" acoes={<Botao onClick={()=>setDialogo({tipo:'cardapio'})}><Plus size={16}/>{t('Adicionar ao cardápio')}</Botao>}>
      <p className="mb-3 text-sm text-texto-suave">{t('Preços e estoque vêm do cadastro de produtos. O preço combinado é mantido na comanda.')}</p>
      <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">{(cardapio.dados ?? []).map(i=><div key={i.produtoId} className="space-y-2 rounded-lg border border-borda p-4">
        <div className="flex items-center justify-between gap-2"><span className="text-xs text-texto-suave">{i.categoria} · {t(SETORES[i.setor])}</span><Etiqueta tom={i.ativo&&i.produtoAtivo?'sucesso':'neutro'}>{t(i.ativo&&i.produtoAtivo?'Ativo':'Inativo')}</Etiqueta></div>
        <strong>{i.nome}</strong><div className="flex items-center justify-between gap-2"><span>{formatarMoeda(i.preco)} · {t('Estoque')}: {i.estoque}</span><Botao variante="secundario" onClick={()=>setDialogo({tipo:'cardapio',item:i})}>{t('Editar')}</Botao></div>
      </div>)}</div>
      {!cardapio.dados?.length && <Vazio icone={Utensils} titulo="Cardápio vazio"/>}
    </Cartao>}
    {aba === 'historico' && <Cartao titulo="Histórico de comandas">
      <div className="grid gap-3 sm:grid-cols-3"><Campo rotulo="Data inicial" type="date" value={periodo.dataInicio} max={periodo.dataFim} onChange={e=>e.target.value&&e.target.value<=periodo.dataFim&&setPeriodo(p=>({...p,dataInicio:e.target.value}))}/><Campo rotulo="Data final" type="date" value={periodo.dataFim} min={periodo.dataInicio} max={hoje} onChange={e=>e.target.value&&e.target.value>=periodo.dataInicio&&setPeriodo(p=>({...p,dataFim:e.target.value}))}/><Campo rotulo="Buscar comanda" value={busca} onChange={e=>setBusca(e.target.value)}/></div>
      {listaComandas(historico)}
    </Cartao>}
    {dialogo?.tipo==='detalhe' && <Detalhe id={dialogo.id} podeVender={podeVender} cardapio={cardapio.dados??[]} aoFechar={fecharDialogo} aoMudar={atualizar}/>}
    {dialogo && dialogo.tipo!=='detalhe' && <Modal aberto titulo={t(dialogo.tipo==='mesa'?(dialogo.mesa?'Editar mesa':'Nova mesa'):dialogo.tipo==='cardapio'?'Configurar cardápio':'Nova comanda')} aoFechar={fecharDialogo}>
      <form onSubmit={salvar} className="space-y-4">
        {dialogo.tipo==='mesa' && <><Campo rotulo="Nome da mesa" name="nome" defaultValue={dialogo.mesa?.nome} maxLength={60} required/><Campo rotulo="Lugares" name="lugares" type="number" min={1} max={100} defaultValue={dialogo.mesa?.lugares??4} required/><label className="flex items-center gap-2"><input type="checkbox" name="ativo" defaultChecked={dialogo.mesa?.ativo??true}/>{t('Ativa')}</label></>}
        {dialogo.tipo==='cardapio' && <><Selecao rotulo="Produto" name="produto" required defaultValue={String(dialogo.item?.produtoId??'')} textoVazio="Escolha um produto" opcoes={dialogo.item?[{valor:String(dialogo.item.produtoId),texto:dialogo.item.nome}]:(produtos.dados??[]).filter(p=>!cardapio.dados?.some(i=>i.produtoId===p.id)).map(p=>({valor:String(p.id),texto:p.nome+' · '+p.codigo}))}/><Campo rotulo="Categoria" name="categoria" maxLength={60} defaultValue={dialogo.item?.categoria} required/><Selecao rotulo="Setor de preparo" name="setor" defaultValue={dialogo.item?.setor??'COZINHA'} opcoes={opcoes(SETORES)}/><label className="flex items-center gap-2"><input type="checkbox" name="ativo" defaultChecked={dialogo.item?.ativo??true}/>{t('Ativo')}</label></>}
        {dialogo.tipo==='abrir' && <FormularioAbertura mesa={dialogo.mesa} livres={livres}/>}
        <div className="flex justify-end"><Botao type="submit" carregando={ocupado}>{t(dialogo.tipo==='abrir'?'Abrir comanda':'Salvar')}</Botao></div>
      </form>
    </Modal>}
  </div>
}

function FormularioAbertura({mesa,livres}:{mesa?:api.Mesa;livres:api.Mesa[]}) {
  const [tipo,setTipo]=useState<api.Tipo>(mesa?'MESA':'BALCAO')
  return <><Selecao rotulo="Tipo de atendimento" name="tipo" value={tipo} onChange={e=>setTipo(e.target.value as api.Tipo)} opcoes={opcoes(TIPOS)}/>{tipo==='MESA'&&<Selecao rotulo="Mesa" name="mesa" required textoVazio="Escolha uma mesa" defaultValue={String(mesa?.id??'')} opcoes={livres.map(m=>({valor:String(m.id),texto:m.nome}))}/>}<Campo rotulo="Identificação do pedido (opcional)" name="identificacao" maxLength={100}/></>
}

function Detalhe({id,podeVender,cardapio,aoFechar,aoMudar}:{id:number;podeVender:boolean;cardapio:api.Cardapio[];aoFechar:()=>void;aoMudar:()=>void}) {
  const {t}=useIdioma()
  const consultar=useCallback(()=>api.detalhe(id),[id])
  const q=useConsulta(consultar)
  const [ocupado,setOcupado]=useState(false)
  const [cancelamento,setCancelamento]=useState<number|'comanda'|null>(null)
  const [conferencia,setConferencia]=useState<api.Conferencia|null>(null)
  const [formas,setFormas]=useState<{codigo:string;nome:string}[]>([])
  const [forma,setForma]=useState('')
  const d=q.dados
  const c=d?.comanda
  const aberta=c?.status==='ABERTA'
  const ativos=d?.itens.filter(i=>i.status!=='CANCELADO')??[]
  const podeFechar=!!ativos.length&&ativos.every(i=>i.status==='ENTREGUE')
  async function acao(fn:()=>Promise<unknown>) {
    if(ocupado)return
    setOcupado(true)
    try { await fn();setCancelamento(null);setConferencia(null);aoMudar() } catch { setConferencia(null) /* aviso pela API */ }
    finally {setOcupado(false);q.recarregar()}
  }
  async function conferir() {
    setOcupado(true)
    try {const [v,f]=await Promise.all([api.conferencia(id),api.pagamentos()]);setConferencia(v);setFormas(f);setForma(f[0]?.codigo??'')} catch { /* aviso pela API */ }
    finally {setOcupado(false);q.recarregar()}
  }
  return <Modal aberto titulo={t('Comanda')+' #'+id+(c?' · '+c.local:'')} largura="grande" aoFechar={aoFechar}>
    {!d||!c ? <p>{t(q.falhou?'Não foi possível carregar a comanda.':'Carregando...')}</p> : <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2"><div><Etiqueta tom={aberta?'aviso':c.status==='FECHADA'?'sucesso':'erro'}>{t(SITUACOES[c.status])}</Etiqueta> {c.identificacao}</div><strong className="text-xl">{formatarMoeda(c.totalVenda??c.subtotal)}</strong><Botao variante="secundario" onClick={()=>{setConferencia(null);q.recarregar()}}><RefreshCw size={16}/>{t('Atualizar')}</Botao></div>
      {c.vendaId&&<p>{t('Venda registrada')} #{c.vendaId} {c.vendaCancelada&&' · '+t('Venda cancelada')}</p>}
      {c.motivo&&<p>{t('Motivo')}: {c.motivo}</p>}
      <div className="divide-y divide-borda rounded-md border border-borda">
      {d.itens.map(i=><div key={i.id} className="flex flex-wrap items-center justify-between gap-3 p-3">
        <div className="min-w-0 flex-1"><strong>{i.quantidade} × {i.nome}</strong><p className="text-xs text-texto-suave">{t(SETORES[i.setor])} · {formatarMoeda(i.preco)} / {t('unidade')} · {formatarDataHora(i.pedidoEm)}</p>{i.observacao&&<p className="break-words text-sm">{i.observacao}</p>}{i.motivo&&<p className="break-words text-sm text-perigo">{i.motivo}</p>}</div>
        <div className="flex flex-wrap items-center gap-2"><Etiqueta tom={i.status==='CANCELADO'?'erro':i.status==='ENTREGUE'||i.status==='PRONTO'?'sucesso':'aviso'}>{t(PREPAROS[i.status])}</Etiqueta>
        {aberta&&PROXIMO[i.status]&&<Botao variante="secundario" disabled={ocupado} onClick={()=>void acao(()=>api.mudar(i.id,i.status,PROXIMO[i.status]!))}>{t(i.status==='PENDENTE'?'Iniciar preparo':i.status==='PREPARANDO'?'Marcar pronto':'Entregar item')}</Botao>}
        {aberta&&i.status!=='ENTREGUE'&&i.status!=='CANCELADO'&&<Botao variante="discreto" disabled={ocupado} onClick={()=>{setCancelamento(i.id);setConferencia(null)}}>{t('Cancelar item')}</Botao>}</div>
      </div>)}
      {!d.itens.length&&<p className="p-4 text-sm text-texto-suave">{t('Nenhum item lançado.')}</p>}
      </div>
      {aberta&&<><form className="space-y-3 rounded-lg border border-borda p-3" onSubmit={e=>{e.preventDefault();const form=e.currentTarget;const f=new FormData(form);void acao(async()=>{await api.adicionar(id,{produtoId:Number(txt(f,'produto')),quantidade:Number(txt(f,'quantidade')),observacao:txt(f,'observacao'),revisao:c.revisao});form.reset()})}}>
        <div className="grid gap-3 sm:grid-cols-[1fr_100px]"><Selecao rotulo="Item do cardápio" name="produto" required textoVazio="Escolha um produto" opcoes={cardapio.filter(i=>i.ativo&&i.produtoAtivo).map(i=>({valor:String(i.produtoId),texto:i.nome+' · '+formatarMoeda(d.itens.find(item=>item.produtoId===i.produtoId)?.preco??i.preco)+' · '+t('Estoque')+': '+i.estoque}))}/><Campo rotulo="Quantidade" name="quantidade" type="number" min={1} max={999} defaultValue={1} required/></div>
        <AreaTexto rotulo="Observação do preparo" name="observacao" maxLength={500} rows={2}/><Botao type="submit" disabled={ocupado}><Plus size={16}/>{t('Lançar item')}</Botao>
      </form>
      <p className="text-xs text-texto-suave">{t('O estoque só é baixado no fechamento da comanda. Itens já entregues não podem ser cancelados aqui.')}</p>
      <div className="flex flex-wrap justify-end gap-2">
        {!ativos.length&&<Botao variante="perigo" disabled={ocupado} onClick={()=>{setCancelamento('comanda');setConferencia(null)}}>{t('Cancelar comanda')}</Botao>}
        {podeVender&&<Botao disabled={!podeFechar||ocupado} onClick={()=>{setCancelamento(null);void conferir()}}>{t('Conferir fechamento')}</Botao>}
      </div>
      {!podeVender&&<p className="text-sm text-texto-suave">{t('O fechamento exige permissão de Vendas ou PDV.')}</p>}
      {cancelamento!==null&&<form className="space-y-2 rounded-md border border-borda p-3" onSubmit={e=>{e.preventDefault();const motivo=txt(new FormData(e.currentTarget),'motivo');void acao(()=>cancelamento==='comanda'?api.cancelar(id,c.revisao,motivo):api.mudar(cancelamento,d.itens.find(i=>i.id===cancelamento)!.status,'CANCELADO',motivo))}}>
        <AreaTexto name="motivo" rotulo="Motivo do cancelamento" required maxLength={500}/><Botao variante="perigo" type="submit" disabled={ocupado}>{t('Confirmar cancelamento')}</Botao> <Botao variante="discreto" onClick={()=>setCancelamento(null)}>{t('Voltar')}</Botao>
      </form>}
      {conferencia&&<form className="space-y-3 rounded-md border border-borda p-3" onSubmit={e=>{e.preventDefault();const f=new FormData(e.currentTarget);void acao(()=>api.fechar(id,{revisao:conferencia.revisao,impostos:conferencia.impostos,formaPagamento:forma,valorRecebido:txt(f,'recebido')?Number(txt(f,'recebido')):null}))}}>
        <div className="grid gap-2 sm:grid-cols-3"><p>{t('Subtotal')}: <strong>{formatarMoeda(conferencia.subtotal)}</strong></p><p>{t('Impostos somados')}: <strong>{formatarMoeda(conferencia.impostos)}</strong></p><p>{t('Total')}: <strong>{formatarMoeda(conferencia.total)}</strong></p></div>
        <Selecao rotulo="Forma de pagamento" required value={forma} onChange={e=>setForma(e.target.value)} opcoes={formas.map(f=>({valor:f.codigo,texto:f.nome}))}/>
        {forma==='DINHEIRO'&&<Campo rotulo="Valor recebido (opcional)" type="number" name="recebido" min={conferencia.total} step="0.01"/>}
        <p className="text-sm text-texto-suave">{t('Confirme o recebimento antes de registrar a venda. Nenhum pagamento é processado por esta tela.')}</p>
        <Botao type="submit" carregando={ocupado} disabled={!forma}>{t('Fechar e registrar venda')}</Botao>
      </form>}
      </>}
    </div>}
  </Modal>
}

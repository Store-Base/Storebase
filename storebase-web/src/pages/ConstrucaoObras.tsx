import { useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { ClipboardList,FileText,Plus,RefreshCw,Ruler,Search,Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto,Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { formatarDataHora,formatarMoeda } from '../utils/formatadores'
import * as api from '../services/construcao'

function Linha({i,remover}:{i:api.Item;remover?:()=>void}){
  const {t}=useIdioma()
  const c='estoqueSuficiente' in i?i as api.Calculo:null
  return <div className="rounded-md border border-borda p-3 space-y-2">
    <div className="flex flex-wrap justify-between items-start gap-2"><div className="min-w-0"><p className="font-medium break-words">{i.produto}</p>{i.ambiente&&<p className="text-sm text-texto-suave break-words">{i.ambiente}</p>}</div><strong>{formatarMoeda(i.subtotal)}</strong></div>
    <div className="grid gap-2 text-sm sm:grid-cols-2">
      <span>{t('Medida total')}: {api.numero(i.medidaTotal)} {t(api.UNIDADES[i.unidade])}</span><span>{t('Rendimento')}: {api.numero(i.rendimento)} {t(api.UNIDADES[i.unidade])}</span>
      <span>{t('Quantidade de compra')}: <strong>{api.numero(i.quantidade)}</strong></span><span>{t('Preço unitário')}: {formatarMoeda(i.precoUnitario)}</span>
    </div>
    <div className="flex flex-wrap gap-2 items-center">{c&&<Etiqueta tom={c.estoqueSuficiente?'sucesso':'aviso'}>{t(c.estoqueSuficiente?'Estoque suficiente':'Estoque insuficiente')} · {api.numero(c.estoque)}</Etiqueta>}{remover&&<Botao variante="discreto" onClick={remover}><Trash2 size={15}/>{t('Remover')}</Botao>}</div>
  </div>
}

function Editor({detalhe,opcoes,bloqueado,salvar,fechar}:{detalhe:api.Detalhe|null;opcoes:api.Opcoes;bloqueado:boolean;salvar:(e:api.EntradaObra,id?:number)=>Promise<void>;fechar:()=>void}){
  const {t}=useIdioma()
  const o=detalhe?.obra
  const [itens,setItens]=useState<api.Item[]>(detalhe?.itens??[])
  const [produto,setProduto]=useState(''),[ambiente,setAmbiente]=useState(''),[medida,setMedida]=useState(''),[rep,setRep]=useState('1'),[sobra,setSobra]=useState('0')
  const [comp,setComp]=useState(''),[larg,setLarg]=useState(''),[alt,setAlt]=useState('')
  const [simulando,setSimulando]=useState(false)
  const p=opcoes.materiais.find(x=>String(x.id)===produto),unidade=p?.material?.unidade
  const geometrica=unidade==='METRO_QUADRADO'||unidade==='METRO_CUBICO'
  const opts=opcoes.materiais.filter(x=>!itens.some(i=>i.produtoId===x.id))
  const clientes=opcoes.clientes.some(c=>c.id===o?.clienteId)||!o?opcoes.clientes:[...opcoes.clientes,{id:o.clienteId,nome:o.cliente}]
  function usarMedida(){
    const valores=unidade==='METRO_CUBICO'?[comp,larg,alt]:[comp,larg]
    if(valores.some(v=>!v||!Number.isFinite(Number(v))||Number(v)<=0)){toast.error(t('Informe dimensões positivas.'));return}
    const m=valores.reduce((a,v)=>a*Number(v),1)
    if(!Number.isFinite(m)||m>9999999){toast.error(t('Medida fora do limite.'));return}
    setMedida(String(Math.ceil(m*1000-1e-8)/1000))
  }
  async function adicionar(){
    if(bloqueado||simulando||!p||itens.some(i=>i.produtoId===p.id))return
    if(!medida||Number(medida)<=0){toast.error(t('Informe a medida do material.'));return}
    setSimulando(true)
    try{
      const c=await api.simular({produtoId:p.id,ambiente,medida:Number(medida),repeticoes:Number(rep),sobraPercentual:Number(sobra)})
      setItens(i=>[...i,c]);setProduto('');setAmbiente('');setMedida('');setRep('1');setSobra('0');setComp('');setLarg('');setAlt('')
    }catch{/* aviso pela API */}finally{setSimulando(false)}
  }
  function submit(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(bloqueado||simulando||!itens.length)return
    const d=new FormData(e.currentTarget)
    void salvar({clienteId:Number(d.get('cliente')),nome:String(d.get('nome')),endereco:String(d.get('endereco')),observacao:String(d.get('observacao')),revisao:o?.revisao??0,itens:itens.map(({produtoId,ambiente,medida,repeticoes,sobraPercentual})=>({produtoId,ambiente,medida,repeticoes,sobraPercentual}))},o?.id)
  }
  return <Modal aberto titulo={o?'Editar estimativa':'Nova estimativa'} largura="grande" aoFechar={()=>!bloqueado&&!simulando&&fechar()}>
    <form onSubmit={submit} className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2"><Campo required rotulo="Nome da obra" name="nome" maxLength={120} defaultValue={o?.nome??''}/><Selecao required rotulo="Cliente" name="cliente" textoVazio="Selecione" defaultValue={o?String(o.clienteId):''} opcoes={clientes.map(c=>({valor:String(c.id),texto:c.nome}))}/></div>
      <Campo rotulo="Endereço da obra" name="endereco" maxLength={300} defaultValue={o?.endereco??''}/><AreaTexto rotulo="Observação" name="observacao" maxLength={500} defaultValue={o?.observacao??''} rows={2}/>
      <div className="space-y-3 rounded-lg border border-borda p-4">
        <h3 className="font-semibold">{t('Calcular material')}</h3>
        <Selecao rotulo="Material" textoVazio="Selecione" value={produto} onChange={e=>{setProduto(e.target.value);setMedida('');setComp('');setLarg('');setAlt('')}} opcoes={opts.map(x=>({valor:String(x.id),texto:x.nome+' · '+api.numero(x.material!.rendimento)+' '+t(api.UNIDADES[x.material!.unidade])}))}/>
        {!opts.length&&<p className="text-sm text-texto-suave">{t('Configure rendimentos ativos na tela Materiais e medidas.')}</p>}
        <Campo rotulo="Ambientes ou aplicação" value={ambiente} onChange={e=>setAmbiente(e.target.value)} maxLength={120}/>
        {geometrica&&<details className="rounded-md border border-borda p-3"><summary className="cursor-pointer text-sm font-medium">{t('Calcular medida retangular')}</summary><div className="mt-3 grid gap-2 sm:grid-cols-3">
          <Campo rotulo="Comprimento (m)" type="number" min="0.001" step="0.001" value={comp} onChange={e=>setComp(e.target.value)}/>
          <Campo rotulo="Largura (m)" type="number" min="0.001" step="0.001" value={larg} onChange={e=>setLarg(e.target.value)}/>
          {unidade==='METRO_CUBICO'&&<Campo rotulo="Altura (m)" type="number" min="0.001" step="0.001" value={alt} onChange={e=>setAlt(e.target.value)}/>}
        </div><Botao className="mt-2" variante="secundario" type="button" onClick={usarMedida}>{t('Usar medida calculada')}</Botao></details>}
        <div className="grid gap-3 sm:grid-cols-3"><Campo rotulo={unidade?t('Medida')+' ('+t(api.UNIDADES[unidade])+')':'Medida'} type="number" min="0.001" max="9999999" step="0.001" value={medida} onChange={e=>setMedida(e.target.value)}/><Campo rotulo="Repetições ou demãos" type="number" min="1" max="100" step="1" value={rep} onChange={e=>setRep(e.target.value)}/><Campo rotulo="Sobra (%)" type="number" min="0" max="100" step="0.01" value={sobra} onChange={e=>setSobra(e.target.value)}/></div>
        <p className="text-sm text-texto-suave">{t('Some as medidas de todos os ambientes do mesmo produto. A sobra é definida por você, sem cálculo técnico de obra.')}</p>
        <Botao type="button" variante="secundario" disabled={bloqueado||simulando||!p||!medida||itens.length>=100} carregando={simulando} onClick={()=>void adicionar()}><Plus size={16}/>{t('Calcular e adicionar')}</Botao>
      </div>
      <div className="space-y-2"><h3 className="font-semibold">{t('Materiais estimados')}</h3>{itens.map(i=><Linha key={i.produtoId} i={i} remover={()=>setItens(xs=>xs.filter(x=>x.produtoId!==i.produtoId))}/>)}{!itens.length&&<p className="text-sm text-texto-suave">{t('Adicione ao menos um material.')}</p>}</div>
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-md bg-realce p-3"><span>{t('Subtotal estimado (sem impostos e frete)')}</span><strong className="text-lg">{formatarMoeda(itens.reduce((s,i)=>s+Number(i.subtotal),0))}</strong></div>
      <p className="text-sm text-texto-suave">{t('A estimativa é recalculada com os rendimentos e preços vigentes ao salvar. Nenhum estoque é reservado.')}</p>
      <Botao type="submit" disabled={bloqueado||simulando||!itens.length} carregando={bloqueado}>{t('Salvar estimativa')}</Botao>
    </form>
  </Modal>
}

export default function ConstrucaoObras(){
  const {t}=useIdioma(),{pode}=useAcesso()
  const q=useConsulta(api.obras),op=useConsulta(api.opcoes)
  const [busca,setBusca]=useState(''),[filtro,setFiltro]=useState(''),[ocupado,setOcupado]=useState(false)
  const [editor,setEditor]=useState<api.Detalhe|'novo'|null>(null),[detalhe,setDetalhe]=useState<api.Detalhe|null>(null)
  const [acao,setAcao]=useState<{obra:api.Obra;tipo:'orcar'|'cancelar'}|null>(null)
  const lista=q.dados??[],bloqueado=ocupado||q.atualizando||op.atualizando||q.falhou||op.falhou
  const filtrados=lista.filter(o=>(o.nome+' '+o.cliente+' '+(o.endereco??'')).toLowerCase().includes(busca.toLowerCase())&&(!filtro||o.status===filtro))
  function atualizar(){q.recarregar();op.recarregar()}
  async function abrir(o:api.Obra,editar=false){
    if(bloqueado)return
    setOcupado(true)
    try{const d=await api.detalhe(o.id);if(editar)setEditor(d);else setDetalhe(d)}catch{/* aviso pela API */}finally{setOcupado(false)}
  }
  async function salvar(e:api.EntradaObra,id?:number){
    if(bloqueado)return
    setOcupado(true)
    try{await api.salvar(e,id);toast.success(t('Salvo com sucesso.'));setEditor(null)}catch{/* aviso pela API */}finally{setOcupado(false);atualizar()}
  }
  async function executar(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(bloqueado||!acao)return
    const d=new FormData(e.currentTarget);setOcupado(true)
    try{const resultado=acao.tipo==='orcar'?await api.orcar(acao.obra,String(d.get('forma')),Number(d.get('validade'))):await api.cancelar(acao.obra,String(d.get('motivo')));toast.success(t('Salvo com sucesso.'));setAcao(null);setDetalhe(resultado)}catch{/* aviso pela API */}finally{setOcupado(false);atualizar()}
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3"><p className="text-sm text-texto-suave">{t('Monte estimativas por cliente e gere orçamentos com os materiais calculados.')}</p><div className="flex flex-wrap gap-2">{pode('/construcao/materiais')&&<Link to="/construcao/materiais" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Materiais e medidas')}</Link>}<Botao variante="secundario" disabled={ocupado} onClick={atualizar}><RefreshCw size={16}/>{t('Atualizar')}</Botao><Botao disabled={bloqueado} onClick={()=>setEditor('novo')}><Plus size={16}/>{t('Nova estimativa')}</Botao></div></div>
    <Indicadores itens={[{nome:'Estimativas em aberto',valor:lista.filter(o=>o.status==='ESTIMATIVA').length,icone:ClipboardList},{nome:'Obras orçadas',valor:lista.filter(o=>o.status==='ORCADA').length,icone:FileText,tom:'sucesso'},{nome:'Subtotal de estimativas em aberto',valor:formatarMoeda(lista.filter(o=>o.status==='ESTIMATIVA').reduce((s,o)=>s+Number(o.total),0)),icone:Ruler}]}/>
    {(q.falhou||op.falhou)&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    <Cartao titulo="Obras e estimativas">
      <div className="mb-4 grid gap-3 sm:grid-cols-2"><Campo rotulo="Buscar obra, cliente ou endereço" value={busca} onChange={e=>setBusca(e.target.value)}/><Selecao rotulo="Situação" textoVazio="Todas" value={filtro} onChange={e=>setFiltro(e.target.value)} opcoes={Object.entries(api.ESTADOS).map(([valor,texto])=>({valor,texto}))}/></div>
      <div className="grid gap-3 lg:grid-cols-2">{filtrados.map(o=><article key={o.id} className="min-w-0 space-y-3 rounded-lg border border-borda p-4">
        <div className="flex flex-wrap items-start justify-between gap-2"><div className="min-w-0"><h3 className="font-semibold break-words">{o.nome}</h3><p className="text-sm text-texto-suave break-words">{o.cliente} · #{o.id}</p></div><Etiqueta tom={o.status==='ORCADA'?'sucesso':o.status==='ESTIMATIVA'?'info':'neutro'}>{t(api.ESTADOS[o.status])}</Etiqueta></div>
        {o.endereco&&<p className="text-sm text-texto-suave break-words">{o.endereco}</p>}<p className="text-sm text-texto-suave">{formatarDataHora(o.criadoEm)}</p><p className="text-sm">{t('Subtotal estimado (sem impostos e frete)')}: <strong>{formatarMoeda(o.total)}</strong></p>
        {o.orcamentoId&&<p className="text-sm">{t('Orçamento')} #{o.orcamentoId} · {o.statusOrcamento}</p>}{o.motivo&&<p className="text-sm break-words">{o.motivo}</p>}
        <div className="flex flex-wrap gap-2"><Botao variante="secundario" disabled={bloqueado} onClick={()=>void abrir(o)}><Search size={16}/>{t('Ver detalhes')}</Botao>{o.status==='ESTIMATIVA'&&<><Botao variante="secundario" disabled={bloqueado} onClick={()=>void abrir(o,true)}>{t('Editar estimativa')}</Botao><Botao disabled={bloqueado} onClick={()=>setAcao({obra:o,tipo:'orcar'})}>{t('Gerar orçamento')}</Botao><Botao variante="discreto" disabled={bloqueado} onClick={()=>setAcao({obra:o,tipo:'cancelar'})}>{t('Cancelar estimativa')}</Botao></>}</div>
      </article>)}</div>
      {!filtrados.length&&<Vazio icone={ClipboardList} titulo={q.carregando?'Carregando...':'Nenhuma estimativa encontrada'}/>}
    </Cartao>
    {editor&&op.dados&&<Editor detalhe={editor==='novo'?null:editor} opcoes={op.dados} bloqueado={bloqueado} salvar={salvar} fechar={()=>setEditor(null)}/>}
    {detalhe&&<Modal aberto titulo="Detalhes da estimativa" largura="grande" aoFechar={()=>setDetalhe(null)}><div className="space-y-3"><div className="flex flex-wrap justify-between gap-2"><h3 className="font-semibold break-words">{detalhe.obra.nome}</h3><Etiqueta tom="info">{t(api.ESTADOS[detalhe.obra.status])}</Etiqueta></div><p className="text-sm break-words">{detalhe.obra.cliente} · {detalhe.obra.endereco??'—'}</p>{detalhe.obra.observacao&&<p className="text-sm break-words">{detalhe.obra.observacao}</p>}{detalhe.itens.map(i=><Linha key={i.produtoId} i={i}/>)}<p className="font-semibold">{t('Subtotal estimado (sem impostos e frete)')}: {formatarMoeda(detalhe.obra.total)}</p>{detalhe.obra.orcamentoId&&<Link to="/orcamentos" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Orçamento')} #{detalhe.obra.orcamentoId} · {t('Abrir orçamentos')}</Link>}</div></Modal>}
    {acao&&<Modal aberto titulo={acao.tipo==='orcar'?'Gerar orçamento':'Cancelar estimativa'} aoFechar={()=>!ocupado&&setAcao(null)}><form onSubmit={executar} className="space-y-4"><p className="font-medium">{acao.obra.nome} · {acao.obra.cliente}</p>{acao.tipo==='orcar'?<><p className="text-sm text-texto-suave">{t('As quantidades salvas são mantidas. Preços vigentes e impostos simulados são recalculados no orçamento comum; confira-o antes de converter em venda.')}</p><Selecao required rotulo="Forma de pagamento" name="forma" textoVazio="Selecione" defaultValue={op.dados?.pagamentos.find(f=>f.codigo==='PIX')?.codigo??''} opcoes={(op.dados?.pagamentos??[]).map(f=>({valor:f.codigo,texto:f.nome}))}/><Campo required rotulo="Validade (dias)" name="validade" type="number" min={1} max={365} defaultValue={7}/></>:<AreaTexto required rotulo="Motivo" name="motivo" maxLength={300}/>}<Botao type="submit" disabled={bloqueado} carregando={ocupado}>{t('Confirmar')}</Botao></form></Modal>}
  </div>
}

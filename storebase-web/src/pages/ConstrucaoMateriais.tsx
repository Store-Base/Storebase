import { useState,type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { Boxes,CheckCircle,AlertCircle,RefreshCw,Ruler } from 'lucide-react'
import { toast } from 'sonner'
import { Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Selecao,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import { formatarMoeda } from '../utils/formatadores'
import * as api from '../services/construcao'

export default function ConstrucaoMateriais(){
  const {t}=useIdioma(),{pode}=useAcesso()
  const q=useConsulta(api.materiais)
  const [busca,setBusca]=useState(''),[filtro,setFiltro]=useState(''),[editar,setEditar]=useState<api.Produto|null>(null),[ocupado,setOcupado]=useState(false)
  const lista=q.dados??[],bloqueado=ocupado||q.atualizando||q.falhou
  const filtrados=lista.filter(p=>(p.nome+' '+p.codigo).toLowerCase().includes(busca.toLowerCase())&&(!filtro||(filtro==='ativo'?p.material?.ativo:filtro==='inativo'?p.material&&!p.material.ativo:!p.material)))
  async function salvar(e:FormEvent<HTMLFormElement>){
    e.preventDefault();if(!editar||bloqueado)return
    const d=new FormData(e.currentTarget);setOcupado(true)
    try{await api.configurar(editar,{unidade:String(d.get('unidade')) as api.Unidade,rendimento:Number(d.get('rendimento')),ativo:d.has('ativo')});toast.success(t('Salvo com sucesso.'));setEditar(null)}catch{/* aviso pela API */}finally{setOcupado(false);q.recarregar()}
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Defina quanto cada unidade de venda cobre para calcular compras de materiais.')}</p>
      <div className="flex flex-wrap gap-2">{pode('/construcao/obras')&&<Link to="/construcao/obras" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Obras e estimativas')}</Link>}<Botao variante="secundario" onClick={q.recarregar} disabled={ocupado}><RefreshCw size={16}/>{t('Atualizar')}</Botao></div>
    </div>
    <Indicadores itens={[{nome:'Produtos disponíveis',valor:lista.length,icone:Boxes},{nome:'Rendimentos ativos',valor:lista.filter(p=>p.material?.ativo).length,icone:CheckCircle,tom:'sucesso'},{nome:'Sem configuração',valor:lista.filter(p=>!p.material).length,icone:AlertCircle,tom:'aviso'}]}/>
    {q.falhou&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    <Cartao titulo="Rendimento dos materiais">
      <div className="mb-4 grid gap-3 sm:grid-cols-2"><Campo rotulo="Buscar produto ou código" value={busca} onChange={e=>setBusca(e.target.value)}/><Selecao rotulo="Configuração" textoVazio="Todas" value={filtro} onChange={e=>setFiltro(e.target.value)} opcoes={[{valor:'ativo',texto:'Ativa'},{valor:'inativo',texto:'Inativa'},{valor:'pendente',texto:'Sem configuração'}]}/></div>
      <div className="grid gap-3 lg:grid-cols-2">{filtrados.map(p=><article key={p.id} className="min-w-0 space-y-3 rounded-lg border border-borda p-4">
        <div className="flex flex-wrap items-start justify-between gap-2"><div className="min-w-0"><h3 className="break-words font-semibold">{p.nome}</h3><p className="break-words text-sm text-texto-suave">{p.codigo}</p></div><Etiqueta tom={p.material?.ativo?'sucesso':'neutro'}>{t(p.material?.ativo?'Ativa':p.material?'Inativa':'Sem configuração')}</Etiqueta></div>
        <div className="grid gap-2 text-sm sm:grid-cols-2"><div>{t('Estoque')}: <strong>{api.numero(p.estoque)}</strong></div><div>{t('Preço vigente')}: <strong>{formatarMoeda(p.preco)}</strong></div><div>{t('Rendimento por unidade de venda')}: <strong>{p.material?api.numero(p.material.rendimento)+' '+t(api.UNIDADES[p.material.unidade]):'—'}</strong></div><div>{t('Casas decimais da venda')}: <strong>{p.casasQuantidade}</strong></div></div>
        <Botao variante="secundario" disabled={bloqueado} onClick={()=>setEditar(p)}><Ruler size={16}/>{t('Configurar rendimento')}</Botao>
      </article>)}</div>
      {!filtrados.length&&<Vazio icone={Boxes} titulo={q.carregando?'Carregando...':'Nenhum produto encontrado'}/>}
    </Cartao>
    {editar&&<Modal aberto titulo="Configurar rendimento" aoFechar={()=>!ocupado&&setEditar(null)}>
      <form className="space-y-4" onSubmit={salvar}>
        <p className="font-medium">{editar.nome}</p>
        <p className="text-sm text-texto-suave">{t('Use o rendimento informado na embalagem ou ficha do fabricante. Exemplo: uma caixa cobre 2,5 m².')}</p>
        <Selecao rotulo="Unidade de medida" name="unidade" required defaultValue={editar.material?.unidade??'METRO_QUADRADO'} opcoes={Object.entries(api.NOMES_UNIDADES).map(([valor,texto])=>({valor,texto}))}/>
        <Campo rotulo="Rendimento por unidade de venda" name="rendimento" type="number" min={0.001} max={9999999} step={0.001} required defaultValue={editar.material?.rendimento??1}/>
        <label className="flex items-center gap-2 text-sm"><input type="checkbox" name="ativo" defaultChecked={editar.material?.ativo??true}/>{t('Rendimento ativo')}</label>
        <p className="text-sm text-texto-suave">{t('A quantidade será arredondada para cima conforme as casas decimais do produto. Estoque e preço não são alterados.')}</p>
        <Botao type="submit" carregando={ocupado} disabled={bloqueado}>{t('Salvar')}</Botao>
      </form>
    </Modal>}
  </div>
}

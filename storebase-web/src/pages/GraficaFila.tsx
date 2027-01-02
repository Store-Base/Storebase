import { useState } from 'react'
import { Link } from 'react-router-dom'
import { CheckCircle,Clock,Printer,RefreshCw } from 'lucide-react'
import { toast } from 'sonner'
import { AreaTexto,Botao,Campo,Cartao,Etiqueta,Indicadores,Modal,Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useAcesso } from '../hooks/useAcesso'
import * as api from '../services/grafica'
import { Especificacao } from '../components/grafica/Especificacao'

const ETAPAS=['ARTE_APROVADA','EM_PRODUCAO','PRONTA'] as const
export default function GraficaFila(){
  const {t}=useIdioma(),{pode}=useAcesso(),q=useConsulta(api.fila)
  const [busca,setBusca]=useState(''),[ocupado,setOcupado]=useState(false),[foco,setFoco]=useState<api.Fila|null>(null)
  const lista=q.dados??[],bloqueado=ocupado||q.falhou||q.atualizando
  const filtrados=lista.filter(p=>(p.titulo+' '+p.id+' '+p.material+' '+p.referencia).toLowerCase().includes(busca.toLowerCase()))
  async function produzir(p:api.Fila,conferencia=''){
    if(bloqueado)return
    setOcupado(true)
    try{await api.produzir(p,p.status==='ARTE_APROVADA'?'EM_PRODUCAO':'PRONTA',conferencia);toast.success(t('Salvo com sucesso.'));setFoco(null)}catch{/* aviso pela API */}finally{setOcupado(false);q.recarregar()}
  }
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3"><p className="text-sm text-texto-suave">{t('Organize a impressão e o acabamento por prazo de entrega.')}</p><div className="flex flex-wrap gap-2">
      {pode('/grafica/pedidos')&&<Link to="/grafica/pedidos" className="inline-flex min-h-10 items-center rounded-md border border-borda-campo px-4 text-sm font-medium hover:bg-realce">{t('Pedidos gráficos')}</Link>}
      <Botao variante="secundario" disabled={ocupado} onClick={q.recarregar}><RefreshCw size={16}/>{t('Atualizar')}</Botao></div></div>
    <Indicadores itens={[{nome:'Artes aprovadas',valor:lista.filter(p=>p.status==='ARTE_APROVADA').length,icone:Printer},{nome:'Em produção',valor:lista.filter(p=>p.status==='EM_PRODUCAO').length,icone:Clock},{nome:'Prontos',valor:lista.filter(p=>p.status==='PRONTA').length,icone:CheckCircle,tom:'sucesso'},{nome:'Atrasados',valor:lista.filter(api.atrasado).length,icone:Clock,tom:'aviso'}]}/>
    {q.falhou&&<p role="alert" className="text-perigo">{t('Falha na atualização. Confira a conexão e tente novamente.')}</p>}
    <Campo rotulo="Buscar trabalho, material ou arte" value={busca} onChange={e=>setBusca(e.target.value)}/>
    <div className="grid gap-4 xl:grid-cols-3">
      {ETAPAS.map(status=><Cartao key={status} titulo={api.ESTADOS[status]}>
        <div className="space-y-3">{filtrados.filter(p=>p.status===status).map(p=><article key={p.id} className="min-w-0 rounded-lg border border-borda p-3 space-y-3">
          <div className="flex flex-wrap items-start justify-between gap-2"><h3 className="font-semibold break-words">#{p.id} · {p.titulo}</h3>{api.atrasado(p)&&<Etiqueta tom="aviso">{t('Atrasado')}</Etiqueta>}</div>
          <Especificacao p={p}/>
          <div className="bg-realce rounded-md p-2 text-sm min-w-0"><p>{t('Arte')} · {t('Versão')} {p.numeroArte}</p><p className="font-medium break-all">{p.referencia}</p></div>
          {p.conferencia&&<p className="text-sm break-words">{t('Conferência')}: {p.conferencia}</p>}
          {p.status!=='PRONTA'&&<Botao disabled={bloqueado} onClick={()=>setFoco(p)}>{t(p.status==='ARTE_APROVADA'?'Iniciar produção':'Registrar conferência')}</Botao>}
        </article>)}</div>
        {!filtrados.some(p=>p.status===status)&&<Vazio icone={Printer} titulo={q.carregando?'Carregando...':'Nenhum trabalho nesta etapa'}/>}
      </Cartao>)}
    </div>
    {foco&&<Modal aberto titulo={foco.status==='ARTE_APROVADA'?'Iniciar produção':'Registrar conferência'} aoFechar={()=>!ocupado&&setFoco(null)}>
      <form className="space-y-4" onSubmit={e=>{e.preventDefault();if(!ocupado){const f=new FormData(e.currentTarget);void produzir(foco,String(f.get('conferencia')??''))}}}>
        <p className="font-semibold break-words">{foco.titulo}</p>
        {foco.status==='ARTE_APROVADA'?<p className="text-sm">{t('Confira a versão aprovada e as especificações. Após iniciar, as quantidades e a arte ficam bloqueadas.')}</p>:<AreaTexto rotulo="Conferência de qualidade" name="conferencia" required maxLength={500} rows={4}/>}
        <Botao type="submit" carregando={ocupado} disabled={bloqueado}>{t('Confirmar')}</Botao>
      </form>
    </Modal>}
  </div>
}

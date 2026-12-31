import { useEffect, useState } from 'react'
import { RefreshCw, CookingPot } from 'lucide-react'
import { Botao, Cartao, Etiqueta, Selecao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { fila, preparar, type Fila } from '../services/restaurante'
import { formatarDataHora } from '../utils/formatadores'

import { SETORES, PREPAROS, PROXIMO } from '../utils/restaurante'

export default function CozinhaRestaurante() {
  const { t } = useIdioma()
  const q = useConsulta(fila)
  const [setor, setSetor] = useState('')
  const [ocupado, setOcupado] = useState<number | null>(null)
  useEffect(() => {
    const timer = window.setInterval(q.recarregar, 10000)
    return () => window.clearInterval(timer)
  }, [q.recarregar])
  async function avancar(i: Fila) {
    const destino = PROXIMO[i.status]
    if (!destino || destino === 'ENTREGUE' || ocupado !== null) return
    setOcupado(i.id)
    try { await preparar(i.id, i.status, destino) } catch { /* aviso pela API */ }
    finally { setOcupado(null); q.recarregar() }
  }
  const pedidos = (q.dados ?? []).filter(i => !setor || i.setor === setor)
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3">
      <p className="text-sm text-texto-suave">{t('Pedidos aguardando preparo ou entrega. Atualização automática a cada 10 segundos.')}</p>
      <Botao variante="secundario" onClick={q.recarregar}><RefreshCw size={16}/>{t('Atualizar')}</Botao>
    </div>
    <div className="max-w-xs"><Selecao rotulo="Setor de preparo" value={setor} onChange={e => setSetor(e.target.value)} textoVazio="Todos" opcoes={Object.entries(SETORES).map(([valor, texto]) => ({ valor, texto }))}/></div>
    {q.falhou && <p role="alert" className="text-perigo">{t('Não foi possível atualizar a fila.')}</p>}
    {q.carregando ? <p>{t('Carregando...')}</p> : <div className="grid gap-4 lg:grid-cols-3">
      {(['PENDENTE', 'PREPARANDO', 'PRONTO'] as const).map(status => <Cartao key={status} titulo={t(PREPAROS[status]) + ' (' + pedidos.filter(i => i.status === status).length + ')'}>
        <div className="space-y-3">{pedidos.filter(i => i.status === status).map(i => <div key={i.id} className="space-y-2 rounded-lg border border-borda bg-fundo p-3">
          <div className="flex flex-wrap items-center justify-between gap-2"><strong>#{i.comandaId} · {i.local}</strong><Etiqueta tom="info">{t(SETORES[i.setor])}</Etiqueta></div>
          <div className="text-lg font-semibold">{i.quantidade} × {i.nome}</div>
          {i.observacao && <p className="whitespace-pre-wrap break-words rounded-md bg-realce p-2 text-sm">{i.observacao}</p>}
          <div className="text-xs text-texto-suave">{formatarDataHora(i.pedidoEm)}</div>
          {status !== 'PRONTO' && <Botao className="w-full" carregando={ocupado === i.id} disabled={ocupado !== null} onClick={() => void avancar(i)}>{t(status === 'PENDENTE' ? 'Iniciar preparo' : 'Marcar pronto')}</Botao>}
          {status === 'PRONTO' && <p className="text-sm text-texto-suave">{t('Aguardando entrega pelo atendimento.')}</p>}
        </div>)}
          {!pedidos.some(i => i.status === status) && <Vazio icone={CookingPot} titulo="Nenhum pedido"/>}
        </div>
      </Cartao>)}
    </div>}
  </div>
}

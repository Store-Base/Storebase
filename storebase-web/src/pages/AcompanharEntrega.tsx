import { AlertCircle, CalendarDays, CheckCircle2, Package, RefreshCw } from 'lucide-react'
import { useCallback, useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import { Botao, Carregando, Cartao, Etiqueta } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { consultarRastreamentoPublico } from '../services/rastreamentoEntrega'
import { formatarData, formatarDataHora } from '../utils/formatadores'

const SITUACOES: Record<string, string> = {
  PROGRAMADA: 'Programada', EM_ROTA: 'Em rota', ENTREGUE: 'Entregue',
  FALHA: 'Tentativa sem sucesso', CANCELADA: 'Cancelada', EM_REVISAO: 'Aguardando atualização',
}
const MARCOS: Record<string, string> = {
  CADASTRO: 'Entrega programada', EDICAO: 'Programação atualizada', DESPACHO: 'Entrega despachada',
  RECEBIMENTO: 'Recebimento registrado', TENTATIVA: 'Tentativa sem sucesso', REPROGRAMACAO: 'Entrega reprogramada',
  CANCELAMENTO: 'Entrega cancelada', EM_TRANSITO: 'Em trânsito', PROXIMO_DESTINO: 'Próximo ao destino',
  NO_DESTINO: 'Chegada ao destino registrada', OCORRENCIA: 'Ocorrência no trajeto',
}

/** Sem menu de funcionários e sem dados pessoais. O segredo está no fragmento, não na URL da API. */
export default function AcompanharEntrega() {
  const token = useLocation().hash.slice(1)
  const consultar = useCallback(() => consultarRastreamentoPublico(token), [token])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  useEffect(() => {
    if (!/^[A-Za-z0-9_-]{43}$/.test(token)) return
    const id = window.setInterval(() => {
      if (document.visibilityState === 'visible') recarregar()
    }, 30000)
    return () => window.clearInterval(id)
  }, [token, recarregar])
  return <main className="mx-auto min-h-dvh w-full max-w-2xl space-y-4 p-4 sm:p-8">
    <header className="flex items-center gap-3 py-2">
      <Package className="size-8 text-destaque" aria-hidden />
      <div><p className="text-sm text-texto-suave">StoreBase</p><h1 className="text-xl font-semibold sm:text-2xl">Acompanhe sua entrega</h1></div>
    </header>
    {carregando ? <Carregando /> : dados?.estado === 'ok' ? <>
      <Cartao>
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div><p className="text-sm text-texto-suave">Situação da entrega</p><h2 className="mt-1 text-2xl font-bold">{SITUACOES[dados.dados.situacao] ?? 'Aguardando atualização'}</h2></div>
          <Etiqueta tom={dados.dados.situacao === 'ENTREGUE' ? 'sucesso' : dados.dados.situacao === 'EM_ROTA' ? 'info' : 'neutro'}>{dados.dados.situacao === 'ENTREGUE' ? 'Concluída' : 'Acompanhamento'}</Etiqueta>
        </div>
        <div className="mt-4 flex items-center gap-2 text-sm"><CalendarDays className="size-5" aria-hidden />Previsão: <strong>{formatarData(dados.dados.previsao)}</strong></div>
        <div className="mt-3"><Botao variante="secundario" onClick={recarregar}><RefreshCw className="size-4" aria-hidden />Atualizar</Botao></div>
      </Cartao>
      <Cartao>
        <h2 className="mb-4 font-semibold">Histórico</h2>
        <ol className="space-y-4">
          {dados.dados.historico.map((h, i) => <li key={h.registradaEm + h.tipo + i} className="flex gap-3">
            <CheckCircle2 className="mt-0.5 size-5 shrink-0 text-destaque" aria-hidden />
            <div><p className="font-medium">{MARCOS[h.tipo] ?? 'Atualização registrada'}</p><p className="text-sm text-texto-suave">{formatarDataHora(h.registradaEm)}</p></div>
          </li>)}
        </ol>
        <p className="mt-5 text-sm text-texto-suave">As etapas são atualizadas pela empresa. Não representam a localização em tempo real.</p>
      </Cartao>
    </> : <Cartao>
      <AlertCircle className="mb-2 size-6 text-texto-suave" aria-hidden />
      <h2 className="text-lg font-semibold">{dados?.estado === 'erro' ? 'Não foi possível consultar agora' : 'Link indisponível'}</h2>
      <p className="mt-2 text-sm text-texto-suave">{dados?.estado === 'erro' ? 'Confira a conexão e tente novamente.' : 'O link pode estar vencido, revogado ou incorreto. Solicite um novo à empresa.'}</p>
      <Botao className="mt-4" variante="secundario" onClick={recarregar}>Tentar novamente</Botao>
    </Cartao>}
  </main>
}

import { CheckCheck, RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { ConfiguracaoDosAvisos } from '../components/avisos/ConfiguracaoDosAvisos'
import { Abas, Botao, Carregando, Cartao, Etiqueta, Vazio } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useConsulta } from '../hooks/useConsulta'
import { atualizarAvisos, listarAvisos, marcarAvisoLido, marcarTodosLidos } from '../services/avisos'
import { formatarDataHora } from '../utils/formatadores'

/** Central de avisos: o que pede atenção, com o caminho para resolver. */
export function Avisos() {
  const { sessao } = useAuth()
  const [aba, setAba] = useState<'avisos' | 'envio'>('avisos')
  if (sessao?.cargo !== 'ADMINISTRADOR') return <Lista />
  return (
    <Abas
      rotulo="Central de avisos"
      ativa={aba}
      aoMudar={setAba}
      abas={[
        { id: 'avisos', titulo: 'Avisos', conteudo: <Lista /> },
        { id: 'envio', titulo: 'O que avisar', conteudo: aba === 'envio' && <ConfiguracaoDosAvisos /> },
      ]}
    />
  )
}

function Lista() {
  const { dados, recarregar } = useConsulta(listarAvisos)
  const [atualizando, setAtualizando] = useState(false)
  if (!dados) return <Carregando />
  const novos = dados.filter((aviso) => !aviso.lido).length

  async function atualizar() {
    setAtualizando(true)
    try {
      await atualizarAvisos()
      recarregar()
      toast.success('Avisos atualizados.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAtualizando(false)
    }
  }

  return (
    <Cartao
      titulo={novos ? `${novos} sem ler` : 'Nada novo'}
      acoes={
        <div className="flex flex-wrap gap-2">
          <Botao variante="secundario" carregando={atualizando} onClick={() => void atualizar()}>
            <RefreshCw aria-hidden className="size-4" /> Atualizar
          </Botao>
          <Botao
            variante="secundario"
            disabled={!novos}
            onClick={() => void marcarTodosLidos().then(recarregar, () => {})}
          >
            <CheckCheck aria-hidden className="size-4" /> Marcar tudo como lido
          </Botao>
        </div>
      }
    >
      {dados.length === 0 ? (
        <Vazio titulo="Nenhum aviso" descricao="Quando algo pedir atenção, aparece aqui." />
      ) : (
        <ul className="divide-y divide-borda">
          {dados.map((aviso) => (
            <li key={aviso.id} className="flex flex-wrap items-center gap-3 py-3">
              <div className="min-w-0 flex-1">
                <Link
                  to={aviso.caminho}
                  onClick={() => void marcarAvisoLido(aviso.id).catch(() => {})}
                  className={`block hover:underline ${aviso.lido ? 'text-texto-suave' : 'font-semibold'}`}
                >
                  {aviso.titulo}
                </Link>
                <span className="text-sm text-texto-suave">
                  {aviso.texto ? `${aviso.texto} · ` : ''}
                  {formatarDataHora(aviso.criadoEm)}
                </span>
              </div>
              {!aviso.lido && (
                <>
                  <Etiqueta tom="info">novo</Etiqueta>
                  <Botao variante="discreto" onClick={() => void marcarAvisoLido(aviso.id).then(recarregar, () => {})}>
                    Marcar como lido
                  </Botao>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
    </Cartao>
  )
}

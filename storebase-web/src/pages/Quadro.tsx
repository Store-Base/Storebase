import { Link2, Plus, RefreshCw, SlidersHorizontal } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { toast } from 'sonner'
import { AGENDA_MUDOU } from '../components/layout/Lembretes'
import { Calendario } from '../components/quadro/Calendario'
import { CartaoAberto } from '../components/quadro/CartaoAberto'
import { CartaoResumo } from '../components/quadro/CartaoResumo'
import { Colunas } from '../components/quadro/Colunas'
import { Ligacoes } from '../components/quadro/Ligacoes'
import { Personalizar } from '../components/quadro/Personalizar'
import { Favoritos } from '../components/relatorios/Favoritos'
import { Botao, CaixaMarcar, Campo, Carregando, Cartao, Selecao, Vazio } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useFavoritoAberto } from '../hooks/useFavoritoAberto'
import * as api from '../services/quadro'
import type { Prioridade, Quadro as DadosQuadro } from '../types/quadro'
import { filtrar, type FiltroQuadro, PRIORIDADES, SEM_FILTRO } from '../utils/quadro'

type Visao = 'quadro' | 'lista' | 'calendario' | 'minhas'

const VISOES: { id: Visao; nome: string }[] = [
  { id: 'quadro', nome: 'Quadro' },
  { id: 'lista', nome: 'Lista' },
  { id: 'calendario', nome: 'Calendário' },
  { id: 'minhas', nome: 'Minhas tarefas' },
]

const CHAVE_VISAO = 'storebase.quadro.visao'
/** Para o que a sincronização trouxe aparecer sem recarregar a página. */
const INTERVALO_MS = 60_000

export function Quadro() {
  const sessao = useAuth().sessao
  const eu = sessao?.id ?? 0
  const administrador = sessao?.cargo === 'ADMINISTRADOR'
  const [quadro, setQuadro] = useState<DadosQuadro>()
  const [falhou, setFalhou] = useState(false)
  const [visao, setVisao] = useState<Visao>(() => (localStorage.getItem(CHAVE_VISAO) as Visao) || 'quadro')
  const [filtro, setFiltro] = useState<FiltroQuadro>(SEM_FILTRO)
  /** Número do cartão aberto, ou 'novo'. */
  const [aberto, setAberto] = useState<number | 'novo'>()
  const [janela, setJanela] = useState<'personalizar' | 'ligacoes'>()
  const [sincronizando, setSincronizando] = useState(false)
  const arrastando = useRef(false)
  /** Só a resposta do último pedido vale. */
  const pedido = useRef(0)

  const carregar = useCallback(async () => {
    const este = ++pedido.current
    try {
      const dados = await api.buscarQuadro()
      if (este !== pedido.current) return
      setQuadro(dados)
      setFalhou(false)
    } catch {
      if (este === pedido.current) setFalhou(true)
    }
  }, [])

  const atualizar = useCallback(() => {
    void carregar()
    window.dispatchEvent(new Event(AGENDA_MUDOU))
  }, [carregar])

  useEffect(() => {
    const agora = setTimeout(() => void carregar(), 0)
    const relogio = setInterval(() => {
      if (!arrastando.current && document.visibilityState === 'visible') void carregar()
    }, INTERVALO_MS)
    return () => {
      clearTimeout(agora)
      clearInterval(relogio)
    }
  }, [carregar])

  useFavoritoAberto((guardado) => {
    if (!guardado.quadro) return
    setFiltro({ ...SEM_FILTRO, ...guardado.quadro.filtro })
    setVisao(guardado.quadro.visao as Visao)
  })

  const fechar = useCallback(() => setAberto(undefined), [])

  function escolherVisao(nova: Visao) {
    setVisao(nova)
    localStorage.setItem(CHAVE_VISAO, nova)
  }

  async function mover(id: number, colunaId: number, antesDe: number | null) {
    if (!quadro) return
    // Mostra já no lugar novo; o servidor confirma em seguida.
    const movido = quadro.cartoes.find((c) => c.id === id)
    if (movido) {
      const sem = quadro.cartoes.filter((c) => c.id !== id)
      const posicao = antesDe === null ? sem.length : sem.findIndex((c) => c.id === antesDe)
      sem.splice(posicao, 0, { ...movido, colunaId })
      pedido.current++
      setQuadro({ ...quadro, cartoes: sem })
    }
    try {
      await api.moverCartao(id, colunaId, antesDe)
    } catch {
      // O http.ts já mostrou o aviso; o recarregar devolve o cartão.
    }
    atualizar()
  }

  async function ordenar(ids: number[]) {
    if (!quadro) return
    pedido.current++
    setQuadro({ ...quadro, colunas: ids.map((id) => quadro.colunas.find((c) => c.id === id)!) })
    try {
      await api.ordenarColunas(ids)
    } catch {
      // Idem.
    }
    atualizar()
  }

  async function criar(colunaId: number, titulo: string): Promise<boolean> {
    try {
      await api.salvarCartao({
        titulo,
        descricao: null,
        colunaId,
        prioridade: 'NORMAL',
        responsavelId: filtro.pessoa ?? eu,
        pessoas: [],
        data: null,
        hora: null,
        lembreteMinutos: null,
        vinculoTipo: null,
        vinculoId: null,
        etiquetas: filtro.etiqueta ? [filtro.etiqueta] : [],
      })
      atualizar()
      return true
    } catch {
      return false
    }
  }

  async function sincronizar() {
    setSincronizando(true)
    try {
      await api.sincronizar()
      const [notion, google] = await Promise.all([api.buscarNotion(), api.buscarGoogle()])
      const erro = (notion.ligado && notion.erro) || (google.ligado && google.erro)
      if (erro) toast.error(erro)
      else if (notion.ligado || google.ligado) toast.success('Sincronizado.')
      else toast.info('Nada ligado ainda. Abra "Notion e Google".')
      atualizar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSincronizando(false)
    }
  }

  if (!quadro) {
    return falhou ? (
      <Vazio
        titulo="Não foi possível carregar o quadro"
        acao={
          <Botao variante="secundario" onClick={() => void carregar()}>
            Tentar novamente
          </Botao>
        }
      />
    ) : (
      <Carregando />
    )
  }

  const mudar = (novos: Partial<FiltroQuadro>) => setFiltro((antes) => ({ ...antes, ...novos }))
  const visiveis = filtrar(quadro.cartoes, visao === 'minhas' ? { ...filtro, pessoa: eu } : filtro)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-center gap-2">
          <div role="group" aria-label="Visão" className="flex flex-wrap gap-1 rounded-md bg-rebaixado p-1">
            {VISOES.map((v) => (
              <button
                key={v.id}
                type="button"
                aria-pressed={visao === v.id}
                onClick={() => escolherVisao(v.id)}
                className={`min-h-9 rounded px-3 text-sm font-medium ${visao === v.id ? 'bg-primaria text-white' : 'hover:bg-realce'}`}
              >
                {v.nome}
              </button>
            ))}
          </div>
          <span className="ml-auto flex flex-wrap gap-2">
            <Botao variante="secundario" carregando={sincronizando} onClick={() => void sincronizar()}>
              <RefreshCw aria-hidden className="size-4" /> Sincronizar agora
            </Botao>
            <Botao variante="secundario" onClick={() => setJanela('ligacoes')}>
              <Link2 aria-hidden className="size-4" /> Notion e Google
            </Botao>
            <Botao variante="secundario" onClick={() => setJanela('personalizar')}>
              <SlidersHorizontal aria-hidden className="size-4" /> Personalizar
            </Botao>
            <Botao onClick={() => setAberto('novo')}>
              <Plus aria-hidden className="size-4" /> Novo cartão
            </Botao>
          </span>
        </div>
        <div className="mt-3 flex flex-wrap items-end gap-3">
          <Campo rotulo="Procurar" type="search" value={filtro.busca} onChange={(e) => mudar({ busca: e.target.value })} />
          {visao !== 'minhas' && quadro.pessoas.length > 1 && (
            <Selecao
              rotulo="De quem"
              textoVazio="Todos"
              opcoes={quadro.pessoas.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
              value={filtro.pessoa ?? ''}
              onChange={(e) => mudar({ pessoa: Number(e.target.value) || null })}
            />
          )}
          {quadro.etiquetas.length > 0 && (
            <Selecao
              rotulo="Etiqueta"
              textoVazio="Todas"
              opcoes={quadro.etiquetas.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
              value={filtro.etiqueta ?? ''}
              onChange={(e) => mudar({ etiqueta: Number(e.target.value) || null })}
            />
          )}
          <Selecao
            rotulo="Prioridade"
            textoVazio="Todas"
            opcoes={Object.entries(PRIORIDADES).map(([valor, { nome }]) => ({ valor, texto: nome }))}
            value={filtro.prioridade}
            onChange={(e) => mudar({ prioridade: e.target.value as Prioridade | '' })}
          />
          <Selecao
            rotulo="Prazo"
            textoVazio="Qualquer"
            opcoes={[
              { valor: 'atrasados', texto: 'Atrasados' },
              { valor: 'hoje', texto: 'Hoje' },
              { valor: 'semana', texto: 'Próximos 7 dias' },
              { valor: 'sem', texto: 'Sem prazo' },
            ]}
            value={filtro.prazo}
            onChange={(e) => mudar({ prazo: e.target.value as FiltroQuadro['prazo'] })}
          />
          <CaixaMarcar
            rotulo="Concluídos há mais de 30 dias"
            checked={filtro.antigos}
            onChange={(e) => mudar({ antigos: e.target.checked })}
          />
          <Favoritos filtros={() => ({ quadro: { visao, filtro } })} />
        </div>
      </Cartao>

      {visao === 'quadro' && (
        <Colunas
          colunas={quadro.colunas}
          cartoes={visiveis}
          etiquetas={quadro.etiquetas}
          moverColunas={administrador}
          aoAbrir={setAberto}
          aoMover={(id, coluna, antes) => void mover(id, coluna, antes)}
          aoOrdenar={(ids) => void ordenar(ids)}
          aoCriar={criar}
          aoArrastar={(sim) => (arrastando.current = sim)}
        />
      )}
      {visao === 'calendario' && <Calendario cartoes={visiveis} aoAbrir={setAberto} />}
      {(visao === 'lista' || visao === 'minhas') && (
        <Cartao>
          {visiveis.length === 0 ? (
            <p className="text-sm text-texto-suave">Nenhum cartão.</p>
          ) : (
            <ul className="flex flex-col divide-y divide-borda">
              {[...visiveis]
                .sort(
                  (a, b) =>
                    Number(a.concluida) - Number(b.concluida) || (a.data ?? '9999').localeCompare(b.data ?? '9999'),
                )
                .map((c) => (
                  <li key={c.id} className="py-1">
                    <button
                      type="button"
                      onClick={() => setAberto(c.id)}
                      className="flex w-full flex-col rounded-md p-2 text-left hover:bg-realce"
                    >
                      <span className="text-xs font-semibold text-texto-suave">
                        {quadro.colunas.find((coluna) => coluna.id === c.colunaId)?.nome}
                      </span>
                      <CartaoResumo cartao={c} etiquetas={quadro.etiquetas} />
                    </button>
                  </li>
                ))}
            </ul>
          )}
        </Cartao>
      )}

      {aberto !== undefined && (
        <CartaoAberto
          key={aberto}
          id={aberto === 'novo' ? null : aberto}
          quadro={quadro}
          aoFechar={fechar}
          aoMudar={atualizar}
        />
      )}
      {janela === 'personalizar' && (
        <Personalizar
          quadro={quadro}
          administrador={administrador}
          aoFechar={() => setJanela(undefined)}
          aoMudar={atualizar}
        />
      )}
      {janela === 'ligacoes' && (
        <Ligacoes administrador={administrador} aoFechar={() => setJanela(undefined)} aoMudar={atualizar} />
      )}
    </div>
  )
}

export default Quadro

import { BotaoHistorico } from '../components/historico/BotaoHistorico'
import { useRecente } from '../hooks/useRecente'
import { Eye, HandCoins, Kanban, List, Pencil, Plus, Printer, Send, Settings2, Wrench, XCircle } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { OpcoesImpressao } from '../components/documentos/OpcoesImpressao'
import { EnviarModal } from '../components/envio/EnviarModal'
import { EntregarOrdem } from '../components/ordens/EntregarOrdem'
import { FichaOrdem } from '../components/ordens/FichaOrdem'
import { EtapasDaOrdem } from '../components/ordens/EtapasDaOrdem'
import { FormularioOrdem } from '../components/ordens/FormularioOrdem'
import { QuadroDeOrdens } from '../components/ordens/QuadroDeOrdens'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Selecao,
  TabelaPaginada,
  Vazio,
  Modal,
} from '../components/ui'
import { CLASSE_CONTROLE } from '../components/ui/controle'
import { conteudoDaOrdem } from '../utils/pdf/documentos'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useParametro } from '../hooks/useParametro'
import { listarEtapas, mudarEtapa } from '../services/itens'
import { listarOrdens, mudarStatusOrdem } from '../services/ordens'
import type { OrdemServico, StatusOrdem } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { etapaDa, SITUACOES_ORDEM as SITUACOES } from '../utils/ordem'

/** A escolha entre lista e quadro fica neste navegador. */
const CHAVE_VISAO = 'storebase.ordens.visao'

const encerrada = ({ status }: OrdemServico) => status === 'ENTREGUE' || status === 'CANCELADA'

export function OrdensServico() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarOrdens)
  const { pode } = useAcesso()
  const etapasConsulta = useConsulta(listarEtapas)
  const etapas = etapasConsulta.dados ?? []
  const [editandoEtapas, setEditandoEtapas] = useState(false)
  const pedida = Number(useParametro('abrir'))
  const [quadro, setQuadro] = useState(() => localStorage.getItem(CHAVE_VISAO) === 'quadro' && !pedida)
  const [busca, setBusca] = useState(pedida ? formatarCodigo(pedida) : '')
  /** Sem escolha, mostra o que ainda está na loja. A pedida pela busca geral aparece mesmo encerrada. */
  const [situacao, setSituacao] = useState<StatusOrdem | 'abertas' | 'todas'>(
    pedida ? 'todas' : 'abertas',
  )
  const [formulario, setFormulario] = useState<OrdemServico | 'nova'>()
  const [aEntregar, setAEntregar] = useState<OrdemServico>()
  const [aCancelar, setACancelar] = useState<OrdemServico>()
  const [aEnviar, setAEnviar] = useState<OrdemServico>()
  const [aImprimir, setAImprimir] = useState<OrdemServico>()
  const emUso = typeof formulario === 'object' ? formulario : (aImprimir ?? aEnviar ?? aEntregar)
  useRecente('ORDEM', emUso?.id)
  const [ocupado, setOcupado] = useState(false)
  const [aberta, setAberta] = useState<number>()
  const fichada = dados?.find(({ id }) => id === aberta)

  async function mudar(ordem: OrdemServico, status: StatusOrdem) {
    setOcupado(true)
    try {
      await mudarStatusOrdem(ordem.id, status)
      toast.success(`Ordem ${formatarCodigo(ordem.id)}: ${SITUACOES[status].texto.toLowerCase()}.`)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setOcupado(false)
    }
  }

  async function mover(ordem: OrdemServico, etapaId: number) {
    setOcupado(true)
    try {
      await mudarEtapa(ordem.id, etapaId)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  function escolherVisao(emQuadro: boolean) {
    localStorage.setItem(CHAVE_VISAO, emQuadro ? 'quadro' : 'lista')
    setQuadro(emQuadro)
  }

  // No quadro só entram as ordens em aberto, com a mesma busca.
  const noQuadro = (dados ?? []).filter(
    (ordem) => !encerrada(ordem) && combinaComBusca(busca, ordem.id, [ordem.cliente, ordem.equipamento, ordem.tecnico]),
  )

  const encontradas = (dados ?? []).filter(
    (ordem) =>
      (situacao === 'todas' ||
        (situacao === 'abertas' ? !encerrada(ordem) : ordem.status === situacao)) &&
      combinaComBusca(busca, ordem.id, [ordem.cliente, ordem.equipamento, ordem.tecnico]),
  )

  const colunas: Coluna<OrdemServico>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    {
      titulo: 'Cliente',
      celula: (ordem) => <span className="font-medium">{ordem.cliente}</span>,
    },
    {
      titulo: 'Equipamento',
      celula: ({ equipamento, tecnico }) => (
        <>
          <span className="block">{equipamento}</span>
          <span className="block text-texto-suave">{tecnico}</span>
        </>
      ),
    },
    { titulo: 'Previsão', celula: ({ previsao }) => previsao && formatarData(previsao) },
    { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
    {
      titulo: 'Situação',
      celula: (ordem) =>
        encerrada(ordem) ? (
          <Etiqueta tom={SITUACOES[ordem.status].tom}>{SITUACOES[ordem.status].texto}</Etiqueta>
        ) : (
          <select
            aria-label={`Etapa da ordem ${formatarCodigo(ordem.id)}`}
            className={`${CLASSE_CONTROLE} min-w-40`}
            value={etapaDa(ordem, etapas)?.id ?? ''}
            disabled={ocupado}
            onChange={(evento) => void mover(ordem, Number(evento.target.value))}
          >
            {etapas.map((etapa) => (
              <option key={etapa.id} value={etapa.id}>
                {etapa.nome}
              </option>
            ))}
          </select>
        ),
    },
    {
      titulo: 'Ações',
      celula: (ordem) => {
        const alvo = `ordem ${formatarCodigo(ordem.id)}`
        return (
          <div className="flex gap-1">
            <BotaoIcone icone={Eye} dica="Abrir" alvo={alvo} onClick={() => setAberta(ordem.id)} />
            {!encerrada(ordem) && (
              <>
                <BotaoIcone icone={Pencil} dica="Editar" alvo={alvo} onClick={() => setFormulario(ordem)} />
                {pode('/vendas') && (
                  <BotaoIcone
                    icone={HandCoins}
                    dica="Entregar e receber"
                    alvo={alvo}
                    onClick={() => setAEntregar(ordem)}
                  />
                )}
              </>
            )}
            <BotaoHistorico tipo="ORDEM" id={ordem.id} nome={alvo} icone />
            <BotaoIcone
              icone={Printer}
              dica="Imprimir"
              alvo={alvo}
              onClick={() => setAImprimir(ordem)}
            />
            <BotaoIcone icone={Send} dica="Enviar" alvo={alvo} onClick={() => setAEnviar(ordem)} />
            {!encerrada(ordem) && (
              <BotaoIcone icone={XCircle} dica="Cancelar ordem" alvo={alvo} onClick={() => setACancelar(ordem)} />
            )}
          </div>
        )
      },
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Código, cliente, equipamento ou responsável"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        {!quadro && (
          <Selecao
            rotulo="Situação"
            opcoes={[
              { valor: 'abertas', texto: 'Na loja' },
              { valor: 'todas', texto: 'Todas' },
              ...Object.entries(SITUACOES).map(([valor, { texto }]) => ({ valor, texto })),
            ]}
            value={situacao}
            onChange={(evento) => setSituacao(evento.target.value as StatusOrdem | 'abertas' | 'todas')}
          />
        )}
        <Botao variante="secundario" aria-pressed={quadro} onClick={() => escolherVisao(!quadro)}>
          {quadro ? <List aria-hidden className="size-4" /> : <Kanban aria-hidden className="size-4" />}
          {quadro ? 'Lista' : 'Quadro'}
        </Botao>
        {pode('/modelos-ordem') && (
          <Botao variante="secundario" onClick={() => setEditandoEtapas(true)}>
            <Settings2 aria-hidden className="size-4" /> Etapas
          </Botao>
        )}
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova ordem
        </Botao>
      </div>

      {quadro ? (
        <QuadroDeOrdens
          ordens={noQuadro}
          etapas={etapas}
          ocupado={ocupado}
          aoMover={(ordem, etapaId) => void mover(ordem, etapaId)}
          aoAbrir={({ id }) => setAberta(id)}
        />
      ) : (
      <TabelaPaginada
        ajustavel
        key={`${busca} ${situacao}`}
        legenda="Ordens de serviço"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as ordens"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Wrench} titulo="Nenhuma ordem de serviço encontrada" />
          )
        }
      />
      )}
      {editandoEtapas && (
        <EtapasDaOrdem
          etapas={etapas}
          aoFechar={() => setEditandoEtapas(false)}
          aoSalvar={() => {
            setEditandoEtapas(false)
            etapasConsulta.recarregar()
          }}
        />
      )}

      {fichada && <FichaOrdem ordem={fichada} aoFechar={() => setAberta(undefined)} aoMudar={recarregar} />}
      {formulario && (
        <FormularioOrdem
          ordem={formulario === 'nova' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      {aEntregar && (
        <EntregarOrdem
          ordem={aEntregar}
          aoCancelar={() => setAEntregar(undefined)}
          aoEntregar={() => {
            setAEntregar(undefined)
            recarregar()
          }}
        />
      )}
      {aImprimir && (
        <Modal
          aberto
          titulo={`Imprimir ordem ${formatarCodigo(aImprimir.id)}`}
          aoFechar={() => setAImprimir(undefined)}
        >
          <OpcoesImpressao
            documento="ordem"
            arquivo={`ordem-de-servico-${formatarCodigo(aImprimir.id)}`}
            personalizar="ordem"
            conteudo={(modelo) => conteudoDaOrdem(aImprimir, modelo.ordem)}
          />
        </Modal>
      )}
      {aEnviar && (
        <EnviarModal
          tipo="ordens-servico"
          id={aEnviar.id}
          clienteId={aEnviar.clienteId}
          total={aEnviar.total}
          gerar={async () =>
            (await import('../utils/pdf/montar')).montarDocumento((modelo) =>
              conteudoDaOrdem(aEnviar, modelo.ordem),
            )
          }
          aoFechar={() => setAEnviar(undefined)}
        />
      )}
      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar ordem"
        mensagem={`A ordem de ${aCancelar?.cliente} fica cancelada e não muda mais. Nada é cobrado nem sai do estoque.`}
        textoConfirmar="Cancelar ordem"
        perigo
        carregando={ocupado}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void mudar(aCancelar, 'CANCELADA')}
      />
    </Cartao>
  )
}

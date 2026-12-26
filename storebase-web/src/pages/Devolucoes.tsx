import { Eye, Plus, Undo2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { DetalheDevolucaoModal } from '../components/devolucoes/DetalheDevolucaoModal'
import { EscolhaVenda } from '../components/devolucoes/EscolhaVenda'
import { FormularioDevolucao } from '../components/devolucoes/FormularioDevolucao'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  ResultadoConsulta,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { buscarVendaDisponivel, listarDevolucoes } from '../services/devolucoes'
import type { Devolucao } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../utils/formatadores'

/** O passo fica no endereço: ?nova escolhe a venda, e ?venda=12 abre a devolução dela. */
export function Devolucoes() {
  const [parametros, setParametros] = useSearchParams()
  const [detalhe, setDetalhe] = useState<Devolucao>()
  const vendaId = Number(parametros.get('venda'))
  const voltar = () => setParametros({})

  return (
    <>
      {vendaId > 0 ? (
        <Formulario
          key={vendaId}
          vendaId={vendaId}
          aoVoltar={voltar}
          aoRegistrar={(devolucao) => {
            setDetalhe(devolucao)
            voltar()
          }}
        />
      ) : parametros.has('nova') ? (
        <EscolhaVenda
          aoEscolher={(id) => setParametros({ venda: String(id) })}
          aoVoltar={voltar}
        />
      ) : (
        <Lista aoAbrir={setDetalhe} aoCriar={() => setParametros({ nova: '' })} />
      )}
      {detalhe && (
        <DetalheDevolucaoModal devolucao={detalhe} aoFechar={() => setDetalhe(undefined)} />
      )}
    </>
  )
}

function Formulario({
  vendaId,
  ...acoes
}: {
  vendaId: number
  aoVoltar: () => void
  aoRegistrar: (devolucao: Devolucao) => void
}) {
  const { nomeForma } = useFormasPagamento()
  const consultar = useCallback(() => buscarVendaDisponivel(vendaId), [vendaId])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(disponivel) => (
        <FormularioDevolucao disponivel={disponivel} nomeForma={nomeForma} {...acoes} />
      )}
    </ResultadoConsulta>
  )
}

function Lista({
  aoAbrir,
  aoCriar,
}: {
  aoAbrir: (devolucao: Devolucao) => void
  aoCriar: () => void
}) {
  const [busca, setBusca] = useState('')
  const { dados, carregando, falhou, recarregar } = useConsulta(listarDevolucoes)
  const encontradas = (dados ?? []).filter((devolucao) =>
    combinaComBusca(busca, devolucao.id, [devolucao.cliente, formatarCodigo(devolucao.vendaId)]),
  )

  const colunas: Coluna<Devolucao>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
    {
      titulo: 'Pedido de venda',
      celula: ({ vendaId }) => <span className="tabular-nums">{formatarCodigo(vendaId)}</span>,
    },
    {
      titulo: 'Cliente',
      celula: ({ cliente }) => <span className="font-medium">{cliente ?? 'Avulso'}</span>,
    },
    {
      titulo: 'Abatido',
      numerica: true,
      celula: ({ valorAbatido }) => formatarMoeda(valorAbatido),
    },
    {
      titulo: 'Em dinheiro',
      numerica: true,
      celula: ({ valorDinheiro }) => formatarMoeda(valorDinheiro),
    },
    {
      titulo: 'Em crédito',
      numerica: true,
      celula: ({ valorCredito }) => formatarMoeda(valorCredito),
    },
    { titulo: 'Total', numerica: true, celula: ({ valorTotal }) => formatarMoeda(valorTotal) },
    {
      titulo: 'Ações',
      celula: (devolucao) => (
        <BotaoIcone
          icone={Eye}
          dica="Ver detalhes"
          alvo={`devolução ${formatarCodigo(devolucao.id)}`}
          onClick={() => aoAbrir(devolucao)}
        />
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Código, cliente ou número do pedido de venda"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao onClick={aoCriar}>
          <Plus aria-hidden className="size-4" /> Nova devolução
        </Botao>
      </div>
      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Devoluções"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as devoluções"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Undo2} titulo="Nenhuma devolução encontrada" />
          )
        }
      />
    </Cartao>
  )
}

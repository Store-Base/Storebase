import { useRecente } from '../../hooks/useRecente'
import { Ban, Calculator, History, PackageCheck, Repeat, Send, Tags, Truck, Undo2 } from 'lucide-react'
import { useCallback, useContext, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useAutorizacoes } from '../../hooks/useAutorizacoes'
import { useConsulta } from '../../hooks/useConsulta'
import { SomenteConsultaContext } from '../../contexts/ConsultaContext'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { listarEnderecos } from '../../services/clientes'
import { buscarTributosVenda, buscarVenda } from '../../services/vendas'
import type { ItemVenda } from '../../types'
import { textoCodigos } from '../../utils/fiscal'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { resumoDaVenda, textoPagamento, totalDoItem } from '../../utils/pagamento'
import { conteudoDaVenda } from '../../utils/pdf/comprovante'
import { explicarVenda } from '../../services/impostos'
import { ExplicarImpostosModal } from '../impostos/ExplicarImpostosModal'
import { AlterarTipoModal } from '../plano/AlterarTipoModal'
import { OpcoesImpressao } from '../documentos/OpcoesImpressao'
import { EnviarModal } from '../envio/EnviarModal'
import { Botao, Carregando, type Coluna, Modal, Tabela, Vazio } from '../ui'
import { CancelarVendaModal } from './CancelarVendaModal'
import { LinhaDoTempo } from './LinhaDoTempo'
import { NotasDaVenda } from '../notas/NotasDaVenda'
import { CartaoDaVenda } from './CartaoDaVenda'
import { RetiradaModal } from './RetiradaModal'
import { ResumoPagamento } from './ResumoPagamento'
import { TabelaTributos, TotaisTributos } from './TabelaTributos'

/** O desconto só aparece quando foi dado em algum item. */
const colunas = (
  porItem: boolean,
  comDevolucao: boolean,
  comCodigos: boolean,
): Coluna<ItemVenda>[] => [
  { titulo: 'Produto', celula: (item) => item.nomeProduto },
  ...(comCodigos
    ? [
        {
          titulo: 'CFOP / CST',
          celula: (item: ItemVenda) => (
            <span className="whitespace-nowrap tabular-nums">{textoCodigos(item)}</span>
          ),
        },
      ]
    : []),
  { titulo: 'Quantidade', numerica: true, celula: (item) => item.quantidade },
  ...(comDevolucao
    ? [
        {
          titulo: 'Devolvidos',
          numerica: true,
          celula: (item: ItemVenda) => item.quantidadeDevolvida,
        },
      ]
    : []),
  { titulo: 'Preço', numerica: true, celula: (item) => formatarMoeda(item.precoUnitario) },
  ...(porItem
    ? [
        {
          titulo: 'Desconto por unidade',
          numerica: true,
          celula: (item: ItemVenda) => formatarMoeda(item.descontoUnitario),
        },
      ]
    : []),
  { titulo: 'Total', numerica: true, celula: (item) => formatarMoeda(totalDoItem(item)) },
]

interface DetalheVendaModalProps {
  id: number
  titulo?: string
  aoFechar: () => void
  /** Para a lista por trás se atualizar. */
  aoCancelarVenda?: () => void
  /** Na venda recém registrada do PDV: o Enter já imprime. */
  focarImpressao?: boolean
}

export function DetalheVendaModal({
  id,
  titulo = `Pedido de venda ${formatarCodigo(id)}`,
  aoFechar,
  aoCancelarVenda,
  focarImpressao,
}: DetalheVendaModalProps) {
  const consultar = useCallback(() => Promise.all([buscarVenda(id), buscarTributosVenda(id)]), [id])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [venda, tributos] = dados ?? []
  const { nomeForma } = useFormasPagamento()
  const idDoCliente = venda?.enderecoId ? venda.cliente?.id : undefined
  const buscarEnderecos = useCallback(async () => (idDoCliente ? await listarEnderecos(idDoCliente) : []), [idDoCliente])
  const { dados: enderecos } = useConsulta(buscarEnderecos)
  const somenteConsulta = useContext(SomenteConsultaContext)
  const navegar = useNavigate()
  const { pode } = useAcesso()
  const { configuracao, administrador } = useAutorizacoes()
  // Quem vende também cancela, com a senha do gerente.
  const podeCancelar =
    administrador || (configuracao.cancelarVenda && (pode('/vendas/nova') || pode('/pdv')))
  const [cancelando, setCancelando] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [classificando, setClassificando] = useState(false)
  const [verHistoria, setVerHistoria] = useState(false)
  const [retirando, setRetirando] = useState(false)
  const [explicando, setExplicando] = useState(false)
  const explicar = useCallback(() => explicarVenda(id), [id])
  useRecente('VENDA', id)

  return (
    <Modal
      aberto
      titulo={titulo}
      aoFechar={aoFechar}
      largura={tributos?.totais ? 'grande' : 'media'}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          {/* Com devolução, o que resta também se desfaz por devolução. */}
          {!somenteConsulta &&
            venda &&
            podeCancelar &&
            !venda.cancelada &&
            venda.itens.every((item) => item.quantidadeDevolvida === 0) && (
              <Botao variante="secundario" onClick={() => setCancelando(true)}>
                <Ban aria-hidden className="size-4" /> Cancelar pedido de venda
              </Botao>
            )}
          {!somenteConsulta &&
            pode('/devolucoes') &&
            !venda?.cancelada &&
            venda?.itens.some((item) => item.quantidadeDevolvida < item.quantidade) && (
              <Botao variante="secundario" onClick={() => navegar(`/devolucoes?venda=${id}`)}>
                <Undo2 aria-hidden className="size-4" /> Devolver itens
              </Botao>
            )}
          {!somenteConsulta && venda && !venda.cancelada && pode('/vendas/retiradas') && (
            <Botao variante="secundario" onClick={() => setRetirando(true)}>
              <PackageCheck aria-hidden className="size-4" /> Retirada
            </Botao>
          )}
          {!somenteConsulta && venda?.cliente && !venda.cancelada && pode('/vendas/repetidas') && (
            <Botao variante="secundario" onClick={() => navegar(`/vendas/repetidas?venda=${id}`)}>
              <Repeat aria-hidden className="size-4" /> Repetir
            </Botao>
          )}
          {!somenteConsulta && venda?.cliente && !venda.cancelada && pode('/vendas/etiquetas-envio') && (
            <Botao variante="secundario" onClick={() => navegar(`/vendas/etiquetas-envio?venda=${id}`)}>
              <Truck aria-hidden className="size-4" /> Etiqueta de envio
            </Botao>
          )}
          {!somenteConsulta && venda && !venda.cancelada && pode('/vendas') && (
            <Botao variante="secundario" onClick={() => setClassificando(true)}>
              <Tags aria-hidden className="size-4" /> Tipo
            </Botao>
          )}
          {!somenteConsulta && venda && tributos && (
            <Botao variante="secundario" onClick={() => setEnviando(true)}>
              <Send aria-hidden className="size-4" /> Enviar
            </Botao>
          )}
        </>
      }
    >
      {carregando ? (
        <Carregando />
      ) : !venda || !tributos ? (
        <Vazio titulo="Não foi possível carregar o pedido de venda" />
      ) : (
        <div className="flex flex-col gap-4">
          <OpcoesImpressao
            documento="venda"
            focar={focarImpressao}
            arquivo={`comprovante-${formatarCodigo(venda.id)}`}
            personalizar={somenteConsulta ? undefined : 'comprovante'}
            conteudo={(modelo) =>
              conteudoDaVenda(venda, tributos, textoPagamento(venda, nomeForma), modelo.comprovante)
            }
          />
          {venda.cancelada && (
            <p className="rounded-md bg-erro-fundo p-3 text-sm text-erro-texto">
              <strong>Pedido de venda cancelado</strong>
              {venda.canceladaEm && ` em ${formatarDataHora(venda.canceladaEm)}`}
              {venda.canceladaPor && `, por ${venda.canceladaPor}`}. Motivo:{' '}
              {venda.motivoCancelamento}
            </p>
          )}
          <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
            {[
              ['Data', formatarData(venda.data)],
              ['Cliente', venda.clienteNome],
              ['Funcionário', venda.funcionarioNome],
              ['Pagamento', textoPagamento(venda, nomeForma)],
              ...(venda.sinal
                ? [['Sinal', `${formatarMoeda(venda.sinal.valor)} em ${nomeForma(venda.sinal.formaPagamento)}`]]
                : []),
              ...(venda.dataEntrega ? [['Entrega', formatarData(venda.dataEntrega)]] : []),
              ...(venda.enderecoId
                ? [['Endereço', enderecos?.find((e) => e.id === venda.enderecoId)?.nome ?? 'Endereço removido do cadastro']]
                : []),
            ].map(([nome, valor]) => (
              <div key={nome} className="contents">
                <dt className="text-texto-suave">{nome}</dt>
                <dd>{valor}</dd>
              </div>
            ))}
          </dl>
          <Tabela
            legenda="Itens do pedido de venda"
            colunas={colunas(
              resumoDaVenda(venda).porItem,
              venda.itens.some((item) => item.quantidadeDevolvida > 0),
              venda.itens.some((item) => item.cfop),
            )}
            linhas={venda.itens}
            chave={(item) => item.produto.id}
          />
          <section className="flex flex-col gap-3">
            <Botao
              variante="secundario"
              className="self-start"
              aria-expanded={verHistoria}
              onClick={() => setVerHistoria(!verHistoria)}
            >
              <History aria-hidden className="size-4" />
              {verHistoria ? 'Esconder a linha do tempo' : 'Ver a linha do tempo'}
            </Botao>
            {/* A chave refaz a consulta quando a venda é cancelada. */}
            {verHistoria && <LinhaDoTempo key={String(venda.cancelada)} vendaId={id} />}
          </section>
          {venda.observacoes && (
            <p className="rounded-md bg-rebaixado p-3 text-sm whitespace-pre-line">
              <strong>Observações:</strong> {venda.observacoes}
            </p>
          )}
          <ResumoPagamento {...resumoDaVenda(venda)} />
          {(pode('/vendas') || pode('/maquininhas')) && <CartaoDaVenda vendaId={venda.id} />}
          {/* A chave refaz a consulta quando a venda é cancelada, que cancela a nota junto. */}
          {!somenteConsulta && (
            <NotasDaVenda key={String(venda.cancelada)} vendaId={id} cancelada={venda.cancelada} semCliente={!venda.cliente} />
          )}
          {tributos.totais && (
            <section className="flex flex-col gap-3 border-t border-borda pt-4">
              <h3 className="font-semibold">Tributos gravados no pedido de venda</h3>
              <TabelaTributos itens={tributos.itens} />
              <TotaisTributos itens={tributos.itens} />
              {!somenteConsulta && (pode('/vendas') || pode('/pdv')) && (
                <Botao variante="secundario" className="self-start" onClick={() => setExplicando(true)}>
                  <Calculator aria-hidden className="size-4" /> Explicar o imposto
                </Botao>
              )}
              <p className="text-sm text-texto-suave">
                {tributos.itens.length < venda.itens.length &&
                  'Item sem regra na matriz no dia do pedido de venda não aparece aqui. '}
                Os valores não servem para apuração.
              </p>
            </section>
          )}
        </div>
      )}
      {venda && tributos && enviando && (
        <EnviarModal
          tipo="vendas"
          id={venda.id}
          clienteId={venda.cliente?.id ?? null}
          total={venda.total}
          gerar={async () =>
            (await import('../../utils/pdf/montar')).montarDocumento((modelo) =>
              conteudoDaVenda(venda, tributos, textoPagamento(venda, nomeForma), modelo.comprovante),
            )
          }
          aoFechar={() => setEnviando(false)}
        />
      )}
      {explicando && (
        <ExplicarImpostosModal consultar={explicar} aoFechar={() => setExplicando(false)} />
      )}
      {retirando && <RetiradaModal vendaId={id} aoFechar={() => setRetirando(false)} />}
      {classificando && (
        <AlterarTipoModal
          alvo="vendas"
          id={id}
          descricao={titulo}
          aoFechar={() => setClassificando(false)}
        />
      )}
      {venda && cancelando && (
        <CancelarVendaModal
          venda={venda}
          aoFechar={() => setCancelando(false)}
          aoCancelar={() => {
            setCancelando(false)
            recarregar()
            aoCancelarVenda?.()
          }}
        />
      )}
    </Modal>
  )
}

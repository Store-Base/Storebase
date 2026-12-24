import { Ban, Download, Send, Undo2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { useLocal } from '../../hooks/useLocal'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { buscarTributosVenda, buscarVenda } from '../../services/vendas'
import type { ItemVenda, TributosVenda, Venda } from '../../types'
import { textoCodigos } from '../../utils/fiscal'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { resumoDaVenda, textoPagamento, totalDoItem } from '../../utils/pagamento'
import { EnviarModal } from '../envio/EnviarModal'
import { Botao, Carregando, type Coluna, Modal, Tabela, Vazio } from '../ui'
import { CancelarVendaModal } from './CancelarVendaModal'
import { NfceDaVenda } from './NfceDaVenda'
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
}

export function DetalheVendaModal({
  id,
  titulo = `Venda ${formatarCodigo(id)}`,
  aoFechar,
  aoCancelarVenda,
}: DetalheVendaModalProps) {
  const consultar = useCallback(() => Promise.all([buscarVenda(id), buscarTributosVenda(id)]), [id])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [venda, tributos] = dados ?? []
  const { nomeForma } = useFormasPagamento()
  const comLoja = useLocal().lojas.length > 1
  const navegar = useNavigate()
  const { sessao } = useAuth()
  const { pode } = useAcesso()
  const [cancelando, setCancelando] = useState(false)
  const [baixando, setBaixando] = useState(false)
  const [enviando, setEnviando] = useState(false)

  async function baixar(vendaCarregada: Venda, tributosGravados: TributosVenda) {
    setBaixando(true)
    try {
      // Só aqui, porque a biblioteca de PDF é grande.
      const { baixarComprovante } = await import('../../utils/pdf/comprovante')
      baixarComprovante(
        vendaCarregada,
        tributosGravados,
        textoPagamento(vendaCarregada, nomeForma),
      )
    } catch {
      toast.error('Não foi possível gerar o comprovante.')
    } finally {
      setBaixando(false)
    }
  }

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
          {venda &&
            sessao?.cargo === 'ADMINISTRADOR' &&
            !venda.cancelada &&
            venda.itens.every((item) => item.quantidadeDevolvida === 0) && (
              <Botao variante="secundario" onClick={() => setCancelando(true)}>
                <Ban aria-hidden className="size-4" /> Cancelar venda
              </Botao>
            )}
          {pode('/devolucoes') &&
            !venda?.cancelada &&
            venda?.itens.some((item) => item.quantidadeDevolvida < item.quantidade) && (
              <Botao variante="secundario" onClick={() => navegar(`/devolucoes?venda=${id}`)}>
                <Undo2 aria-hidden className="size-4" /> Devolver itens
              </Botao>
            )}
          {venda && tributos && (
            <Botao variante="secundario" onClick={() => setEnviando(true)}>
              <Send aria-hidden className="size-4" /> Enviar
            </Botao>
          )}
          {venda && tributos && (
            <Botao carregando={baixando} onClick={() => void baixar(venda, tributos)}>
              <Download aria-hidden className="size-4" /> Baixar comprovante
            </Botao>
          )}
        </>
      }
    >
      {carregando ? (
        <Carregando />
      ) : !venda || !tributos ? (
        <Vazio titulo="Não foi possível carregar a venda" />
      ) : (
        <div className="flex flex-col gap-4">
          {venda.cancelada && (
            <p className="rounded-md bg-erro-fundo p-3 text-sm text-erro-texto">
              <strong>Venda cancelada</strong>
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
              ...(comLoja ? [['Loja', venda.loja]] : []),
              ['Pagamento', textoPagamento(venda, nomeForma)],
            ].map(([nome, valor]) => (
              <div key={nome} className="contents">
                <dt className="text-texto-suave">{nome}</dt>
                <dd>{valor}</dd>
              </div>
            ))}
          </dl>
          <Tabela
            legenda="Itens da venda"
            colunas={colunas(
              resumoDaVenda(venda).porItem,
              venda.itens.some((item) => item.quantidadeDevolvida > 0),
              venda.itens.some((item) => item.cfop),
            )}
            linhas={venda.itens}
            chave={(item) => item.produto.id}
          />
          {venda.observacoes && (
            <p className="rounded-md bg-rebaixado p-3 text-sm whitespace-pre-line">
              <strong>Observações:</strong> {venda.observacoes}
            </p>
          )}
          <ResumoPagamento {...resumoDaVenda(venda)} />
          {/* A chave refaz a consulta quando a venda é cancelada, que cancela a nota junto. */}
          <NfceDaVenda key={String(venda.cancelada)} vendaId={id} cancelada={venda.cancelada} />
          {tributos.totais && (
            <section className="flex flex-col gap-3 border-t border-borda pt-4">
              <h3 className="font-semibold">Tributos gravados na venda</h3>
              <TabelaTributos itens={tributos.itens} />
              <TotaisTributos itens={tributos.itens} />
              <p className="text-sm text-texto-suave">
                {tributos.itens.length < venda.itens.length &&
                  'Item sem regra na matriz no dia da venda não aparece aqui. '}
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
            (await import('../../utils/pdf/comprovante')).gerarComprovante(
              venda,
              tributos,
              textoPagamento(venda, nomeForma),
            )
          }
          aoFechar={() => setEnviando(false)}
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

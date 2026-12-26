import { Ban, Eye, PackageCheck, Plus, ShoppingBag, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { DetalhePedidoCompra } from '../components/compras/DetalhePedidoCompra'
import { FormularioPedidoCompra } from '../components/compras/FormularioPedidoCompra'
import { SugestaoDeCompra } from '../components/compras/SugestaoDeCompra'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { cancelarPedidoCompra, listarPedidosCompra } from '../services/pedidosCompra'
import type { PedidoCompra } from '../types'
import { combinaComBusca } from '../utils/busca'
import { NOME_STATUS_PEDIDO } from '../utils/compras'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'

export function PedidosCompra() {
  const navegar = useNavigate()
  const { pode } = useAcesso()
  const [parametros, setParametros] = useSearchParams()
  // O Estoque manda "?sugerir=1" ou "?produto=12".
  const produto = Number(parametros.get('produto')) || undefined
  const sugerindo = parametros.has('sugerir') || produto !== undefined
  const [digitando, setDigitando] = useState(false)
  const [busca, setBusca] = useState('')
  const [detalhe, setDetalhe] = useState<PedidoCompra>()
  const [aCancelar, setACancelar] = useState<PedidoCompra>()
  const [ocupado, setOcupado] = useState(false)
  const { dados, carregando, falhou, recarregar } = useConsulta(listarPedidosCompra)

  function voltar() {
    setDigitando(false)
    setParametros({}, { replace: true })
  }

  function concluir() {
    voltar()
    recarregar()
  }

  async function cancelar(pedido: PedidoCompra) {
    setOcupado(true)
    try {
      await cancelarPedidoCompra(pedido.id)
      toast.success('Pedido cancelado.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setOcupado(false)
    }
  }

  // Aberto por endereço, como pela busca: "?abrir=12".
  const pedida = dados?.find(({ id }) => id === Number(parametros.get('abrir')))
  const aberto = detalhe ?? pedida

  if (sugerindo) {
    return <SugestaoDeCompra produtoEscolhido={produto} aoVoltar={voltar} aoGerar={concluir} />
  }
  if (digitando) return <FormularioPedidoCompra aoVoltar={voltar} aoSalvar={concluir} />

  const encontrados = (dados ?? []).filter((pedido) =>
    combinaComBusca(busca, pedido.id, [
      pedido.fornecedor,
      NOME_STATUS_PEDIDO[pedido.status].texto,
      ...pedido.itens.map(({ nome }) => nome),
    ]),
  )

  const colunas: Coluna<PedidoCompra>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    {
      titulo: 'Fornecedor',
      celula: ({ fornecedor }) => <span className="font-medium">{fornecedor}</span>,
    },
    { titulo: 'Previsão', celula: ({ previsao }) => (previsao ? formatarData(previsao) : '') },
    { titulo: 'Itens', numerica: true, celula: ({ itens }) => itens.length },
    { titulo: 'Total', numerica: true, celula: ({ valorTotal }) => formatarMoeda(valorTotal) },
    {
      titulo: 'Situação',
      celula: ({ status }) => (
        <Etiqueta tom={NOME_STATUS_PEDIDO[status].tom}>{NOME_STATUS_PEDIDO[status].texto}</Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (pedido) => {
        const alvo = `pedido ${formatarCodigo(pedido.id)}`
        return (
          <div className="flex gap-1">
            <BotaoIcone
              icone={Eye}
              dica="Ver detalhes"
              alvo={alvo}
              onClick={() => setDetalhe(pedido)}
            />
            {pedido.status === 'ABERTO' && pode('/entradas') && (
              <BotaoIcone
                icone={PackageCheck}
                dica="Receber pela nota"
                alvo={alvo}
                onClick={() => navegar(`/entradas?pedido=${pedido.id}`)}
              />
            )}
            {pedido.status === 'ABERTO' && (
              <BotaoIcone
                icone={Ban}
                dica="Cancelar pedido"
                alvo={alvo}
                onClick={() => setACancelar(pedido)}
              />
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
            placeholder="Fornecedor, situação, código ou produto"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao variante="secundario" onClick={() => setDigitando(true)}>
          <Plus aria-hidden className="size-4" /> Novo pedido
        </Botao>
        <Botao onClick={() => setParametros({ sugerir: '1' })}>
          <Sparkles aria-hidden className="size-4" /> Sugerir pelo estoque baixo
        </Botao>
      </div>

      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Pedidos de compra"
        colunas={colunas}
        linhas={encontrados}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os pedidos"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio
              icone={ShoppingBag}
              titulo={busca ? 'Nenhum pedido encontrado' : 'Nenhum pedido de compra ainda'}
            />
          )
        }
      />

      {aberto && (
        <DetalhePedidoCompra
          pedido={aberto}
          aoFechar={() => {
            setDetalhe(undefined)
            if (pedida) setParametros({}, { replace: true })
          }}
        />
      )}
      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar pedido de compra"
        mensagem={`O pedido para ${aCancelar?.fornecedor} fica como cancelado e não pode mais ser recebido.`}
        textoConfirmar="Cancelar pedido"
        perigo
        carregando={ocupado}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void cancelar(aCancelar)}
      />
    </Cartao>
  )
}

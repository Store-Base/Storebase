import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { listarHistoricoCliente } from '../../services/clientes'
import type { Cliente, Venda } from '../../types'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { textoPagamento } from '../../utils/pagamento'
import { Botao, type Coluna, Etiqueta, Modal, Tabela, Vazio } from '../ui'

const colunas = (nomeForma: (codigo: string | null) => string): Coluna<Venda>[] => [
  { titulo: 'Venda', celula: (venda) => venda.id },
  { titulo: 'Data', celula: (venda) => formatarData(venda.data) },
  {
    titulo: 'Itens',
    celula: (venda) =>
      venda.itens.map((item) => `${item.quantidade}x ${item.nomeProduto}`).join(', '),
  },
  {
    titulo: 'Pagamento',
    celula: (venda) => textoPagamento(venda, nomeForma),
  },
  {
    titulo: 'Total',
    numerica: true,
    celula: (venda) =>
      venda.cancelada ? <Etiqueta tom="erro">Cancelada</Etiqueta> : formatarMoeda(venda.total),
  },
  {
    titulo: 'Devolvido',
    numerica: true,
    celula: (venda) => (venda.valorDevolvido > 0 ? formatarMoeda(venda.valorDevolvido) : '-'),
  },
]

export function HistoricoComprasModal({
  cliente,
  aoFechar,
}: {
  cliente: Cliente
  aoFechar: () => void
}) {
  const { nomeForma } = useFormasPagamento()
  const consultar = useCallback(() => listarHistoricoCliente(cliente.id), [cliente.id])
  const { dados, carregando, falhou } = useConsulta(consultar)

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Histórico de compras: ${formatarCodigo(cliente.id)} ${cliente.nome}`}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      <Tabela
        legenda="Compras do cliente"
        colunas={colunas(nomeForma)}
        linhas={dados ?? []}
        chave={(venda) => venda.id}
        carregando={carregando}
        vazio={
          <Vazio
            titulo={
              falhou ? 'Não foi possível carregar o histórico' : 'Nenhuma compra registrada'
            }
          />
        }
      />
    </Modal>
  )
}

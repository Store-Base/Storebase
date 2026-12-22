import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarHistoricoCliente } from '../../services/clientes'
import type { Cliente, Venda } from '../../types'
import { NOME_FORMA_PAGAMENTO } from '../../utils/pagamento'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { Botao, type Coluna, Modal, Tabela, Vazio } from '../ui'

const COLUNAS: Coluna<Venda>[] = [
  { titulo: 'Venda', celula: (venda) => venda.id },
  { titulo: 'Data', celula: (venda) => formatarData(venda.data) },
  {
    titulo: 'Itens',
    celula: (venda) =>
      venda.itens.map((item) => `${item.quantidade}x ${item.nomeProduto}`).join(', '),
  },
  {
    titulo: 'Pagamento',
    celula: (venda) =>
      venda.formaPagamento ? NOME_FORMA_PAGAMENTO[venda.formaPagamento] : 'Não informado',
  },
  { titulo: 'Total', numerica: true, celula: (venda) => formatarMoeda(venda.total) },
]

export function HistoricoComprasModal({
  cliente,
  aoFechar,
}: {
  cliente: Cliente
  aoFechar: () => void
}) {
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
        colunas={COLUNAS}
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

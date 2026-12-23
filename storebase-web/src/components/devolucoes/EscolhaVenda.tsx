import { Undo2 } from 'lucide-react'
import { useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarVendas } from '../../services/vendas'
import type { Venda } from '../../types'
import { combinaComBusca } from '../../utils/busca'
import { formatarDocumento } from '../../utils/documento'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Cartao, type Coluna, TabelaPaginada, Vazio } from '../ui'

const buscarVendas = () => listarVendas()

/** Lista as vendas que ainda têm item para devolver. */
export function EscolhaVenda({
  aoEscolher,
  aoVoltar,
}: {
  aoEscolher: (id: number) => void
  aoVoltar: () => void
}) {
  const [busca, setBusca] = useState('')
  const { dados, carregando, falhou } = useConsulta(buscarVendas)
  const encontradas = (dados?.vendas ?? []).filter(
    (venda) =>
      !venda.cancelada &&
      venda.itens.some((item) => item.quantidadeDevolvida < item.quantidade) &&
      combinaComBusca(busca, venda.id, [
        venda.clienteNome,
        venda.cliente?.cpf,
        venda.cliente && formatarDocumento(venda.cliente.cpf),
        ...venda.itens.map((item) => item.nomeProduto),
      ]),
  )

  const colunas: Coluna<Venda>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    {
      titulo: 'Cliente',
      celula: ({ clienteNome }) => <span className="font-medium">{clienteNome}</span>,
    },
    {
      titulo: 'Itens',
      celula: ({ itens }) =>
        itens.map((item) => `${item.quantidade}x ${item.nomeProduto}`).join(', '),
    },
    { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
    {
      titulo: 'Ações',
      celula: ({ id }) => (
        <Botao
          variante="secundario"
          aria-label={`Devolver: venda ${formatarCodigo(id)}`}
          onClick={() => aoEscolher(id)}
        >
          <Undo2 aria-hidden className="size-4" /> Devolver
        </Botao>
      ),
    },
  ]

  return (
    <Cartao
      titulo="Qual venda vai ser devolvida?"
      acoes={
        <Botao variante="secundario" onClick={aoVoltar}>
          Voltar
        </Botao>
      }
    >
      <div className="mb-4 max-w-md">
        <Campo
          rotulo="Procurar venda"
          type="search"
          autoFocus
          placeholder="Código da venda, cliente ou produto"
          value={busca}
          onChange={(evento) => setBusca(evento.target.value)}
        />
      </div>
      <TabelaPaginada
        key={busca}
        legenda="Vendas para devolver"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio
            titulo={falhou ? 'Não foi possível carregar as vendas' : 'Nenhuma venda encontrada'}
          />
        }
      />
    </Cartao>
  )
}

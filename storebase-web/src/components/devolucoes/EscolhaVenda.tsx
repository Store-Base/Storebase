import { Undo2 } from 'lucide-react'
import { useState } from 'react'
import { vendaDaChave } from '../../services/notas'
import { useConsulta } from '../../hooks/useConsulta'
import { listarVendas } from '../../services/vendas'
import type { Venda } from '../../types'
import { combinaComBusca } from '../../utils/busca'
import { formatarDocumento } from '../../utils/documento'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Cartao, type Coluna, TabelaPaginada, Vazio } from '../ui'
import { formatarQuantidade } from '../../utils/quantidade'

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
        itens.map((item) => `${formatarQuantidade(item.quantidade)}x ${item.nomeProduto}`).join(', '),
    },
    { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
    {
      titulo: 'Ações',
      celula: ({ id }) => (
        <Botao
          variante="secundario"
          aria-label={`Devolver: pedido de venda ${formatarCodigo(id)}`}
          onClick={() => aoEscolher(id)}
        >
          <Undo2 aria-hidden className="size-4" /> Devolver
        </Botao>
      ),
    },
  ]

  /** A chave tem 44 dígitos; colada com espaços, como sai no DANFE, também vale. */
  async function procurar(texto: string) {
    setBusca(texto)
    const chave = texto.replace(/\s/g, '')
    if (!/^\d{44}$/.test(chave)) return
    try {
      aoEscolher(await vendaDaChave(chave))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <Cartao
      titulo="Qual pedido de venda vai ser devolvido?"
      acoes={
        <Botao variante="secundario" onClick={aoVoltar}>
          Voltar
        </Botao>
      }
    >
      <div className="mb-4 max-w-md">
        <Campo
          rotulo="Procurar pedido de venda"
          type="search"
          autoFocus
          placeholder="Código, cliente, produto ou chave da nota"
          value={busca}
          onChange={(evento) => void procurar(evento.target.value)}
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
            titulo={falhou ? 'Não foi possível carregar as vendas' : 'Nenhum pedido de venda encontrado'}
          />
        }
      />
    </Cartao>
  )
}

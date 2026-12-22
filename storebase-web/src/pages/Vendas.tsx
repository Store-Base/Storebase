import { Eye, Plus, ShoppingCart } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { useConsulta } from '../hooks/useConsulta'
import { listarVendas } from '../services/vendas'
import type { FormaPagamento, Venda } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarDocumento } from '../utils/documento'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { NOME_FORMA_PAGAMENTO, OPCOES_FORMA_PAGAMENTO } from '../utils/pagamento'
import { paginar } from '../utils/pagina'

export function Vendas() {
  const navegar = useNavigate()
  const [dataInicio, setDataInicio] = useState('')
  const [dataFim, setDataFim] = useState('')
  const [formaPagamento, setFormaPagamento] = useState<FormaPagamento | ''>('')
  const [cliente, setCliente] = useState('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  const [detalhe, setDetalhe] = useState<number>()

  const consultar = useCallback(
    () =>
      listarVendas({
        dataInicio: dataInicio || undefined,
        dataFim: dataFim || undefined,
        formaPagamento: formaPagamento || undefined,
      }),
    [dataInicio, dataFim, formaPagamento],
  )
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)

  // Sem cliente, o id zero não combina com nenhum código.
  const encontradas = (dados?.vendas ?? []).filter((venda) =>
    combinaComBusca(cliente, venda.cliente?.id ?? 0, [
      venda.clienteNome,
      venda.cliente?.cpf,
      venda.cliente && formatarDocumento(venda.cliente.cpf),
    ]),
  )
  const receita = encontradas.reduce((soma, venda) => soma + venda.total, 0)
  const { linhas, pagina, totalPaginas } = paginar(encontradas, paginaPedida)

  const colunas: Coluna<Venda>[] = [
    {
      titulo: 'Código',
      celula: (venda) => <span className="tabular-nums">{formatarCodigo(venda.id)}</span>,
    },
    { titulo: 'Data', celula: (venda) => formatarData(venda.data) },
    {
      titulo: 'Cliente',
      celula: (venda) => <span className="font-medium">{venda.clienteNome}</span>,
    },
    { titulo: 'Funcionário', celula: (venda) => venda.funcionarioNome },
    {
      titulo: 'Pagamento',
      celula: (venda) => (
        <>
          {venda.formaPagamento ? NOME_FORMA_PAGAMENTO[venda.formaPagamento] : 'Não informado'}
          {venda.parcelas > 1 && ` em ${venda.parcelas}x`}
        </>
      ),
    },
    { titulo: 'Total', numerica: true, celula: (venda) => formatarMoeda(venda.total) },
    {
      titulo: 'Ações',
      celula: (venda) => (
        <BotaoIcone
          icone={Eye}
          dica="Ver detalhes"
          alvo={`venda ${formatarCodigo(venda.id)}`}
          onClick={() => setDetalhe(venda.id)}
        />
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <dl className="grid gap-4 sm:grid-cols-2">
        {[
          ['Total de vendas', dados ? encontradas.length : '...'],
          ['Receita no período', dados ? formatarMoeda(receita) : '...'],
        ].map(([nome, valor]) => (
          <div key={nome} className="rounded-lg border border-borda bg-superficie p-5 shadow-sm">
            <dt className="text-sm text-texto-suave">{nome}</dt>
            <dd className="text-2xl font-bold tabular-nums">{valor}</dd>
          </div>
        ))}
      </dl>

      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-4">
          <div className="min-w-60 flex-1">
            <Campo
              rotulo="Cliente"
              type="search"
              placeholder="Nome, código, CPF ou CNPJ"
              value={cliente}
              onChange={(evento) => {
                setCliente(evento.target.value)
                setPaginaPedida(0)
              }}
            />
          </div>
          <Campo
            rotulo="De"
            type="date"
            value={dataInicio}
            max={dataFim || undefined}
            onChange={(evento) => {
              setDataInicio(evento.target.value)
              setPaginaPedida(0)
            }}
          />
          <Campo
            rotulo="Até"
            type="date"
            value={dataFim}
            min={dataInicio || undefined}
            onChange={(evento) => {
              setDataFim(evento.target.value)
              setPaginaPedida(0)
            }}
          />
          <Selecao
            rotulo="Pagamento"
            textoVazio="Todas as formas"
            opcoes={OPCOES_FORMA_PAGAMENTO}
            value={formaPagamento}
            onChange={(evento) => {
              setFormaPagamento(evento.target.value as FormaPagamento | '')
              setPaginaPedida(0)
            }}
          />
          <Botao onClick={() => navegar('/vendas/nova')}>
            <Plus aria-hidden className="size-4" /> Nova venda
          </Botao>
        </div>

        <Tabela
          legenda="Vendas"
          colunas={colunas}
          linhas={linhas}
          chave={(venda) => venda.id}
          carregando={carregando}
          vazio={
            falhou ? (
              <Vazio
                titulo="Não foi possível carregar as vendas"
                acao={
                  <Botao variante="secundario" onClick={recarregar}>
                    Tentar novamente
                  </Botao>
                }
              />
            ) : (
              <Vazio icone={ShoppingCart} titulo="Nenhuma venda encontrada" />
            )
          }
        />
        {encontradas.length > 0 && (
          <Paginacao
            pagina={pagina}
            totalPaginas={totalPaginas}
            totalItens={encontradas.length}
            aoMudar={setPaginaPedida}
          />
        )}
      </Cartao>

      {detalhe !== undefined && (
        <DetalheVendaModal id={detalhe} aoFechar={() => setDetalhe(undefined)} />
      )}
    </div>
  )
}

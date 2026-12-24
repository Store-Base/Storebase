import { Eye, Plus, ShoppingCart } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Indicadores,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { useParametro } from '../hooks/useParametro'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { useLocal } from '../hooks/useLocal'
import { listarVendas } from '../services/vendas'
import type { Venda } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarDocumento } from '../utils/documento'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { FORMA_CREDITO, textoPagamento } from '../utils/pagamento'
import { paginar } from '../utils/pagina'

export function Vendas() {
  const comLoja = useLocal().lojas.length > 1
  const navegar = useNavigate()
  const { formas, nomeForma } = useFormasPagamento()
  const [dataInicio, setDataInicio] = useState('')
  const [dataFim, setDataFim] = useState('')
  const [formaPagamento, setFormaPagamento] = useState('')
  const [cliente, setCliente] = useState('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  const [detalhe, setDetalhe] = useState<number | undefined>(
    Number(useParametro('abrir')) || undefined,
  )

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
  const validas = encontradas.filter(({ cancelada }) => !cancelada)
  const canceladas = encontradas.length - validas.length
  const receita = encontradas.reduce((soma, venda) => soma + venda.valorLiquido, 0)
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
    ...(comLoja ? [{ titulo: 'Loja', celula: (venda: Venda) => venda.loja }] : []),
    {
      titulo: 'Pagamento',
      celula: (venda) => textoPagamento(venda, nomeForma),
    },
    {
      titulo: 'Total',
      numerica: true,
      celula: (venda) => (
        <>
          <span className={venda.cancelada ? 'text-texto-suave line-through' : ''}>
            {formatarMoeda(venda.total)}
          </span>
          {venda.cancelada && (
            <span className="block">
              <Etiqueta tom="erro">Cancelada</Etiqueta>
            </span>
          )}
          {venda.valorDevolvido > 0 && (
            <span className="block text-xs text-texto-suave">
              devolvido {formatarMoeda(venda.valorDevolvido)}
            </span>
          )}
        </>
      ),
    },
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
      <Indicadores
        itens={[
          {
            nome: 'Total de vendas',
            valor: dados ? validas.length : '...',
            detalhe: canceladas > 0 ? `mais ${canceladas} ${canceladas === 1 ? 'cancelada' : 'canceladas'}` : undefined,
          },
          {
            nome: 'Receita no período',
            valor: dados ? formatarMoeda(receita) : '...',
            detalhe: 'sem o que foi devolvido',
          },
        ]}
      />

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
            opcoes={[
              ...formas.map(({ codigo, nome }) => ({ valor: codigo, texto: nome })),
              { valor: FORMA_CREDITO, texto: nomeForma(FORMA_CREDITO) },
            ]}
            value={formaPagamento}
            onChange={(evento) => {
              setFormaPagamento(evento.target.value)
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
        <DetalheVendaModal
          id={detalhe}
          aoFechar={() => setDetalhe(undefined)}
          aoCancelarVenda={recarregar}
        />
      )}
    </div>
  )
}

import { Eye } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { relatorioVendas } from '../../services/relatorios'
import type {
  ClienteRelatorio,
  GrupoVendas,
  Periodo,
  ProdutoRelatorio,
  RelatorioVendas,
  VendaRelatorio,
} from '../../types'
import { combinaComBusca } from '../../utils/busca'
import { evolucaoDasVendas } from '../../utils/datas'
import { formatarDocumento } from '../../utils/documento'
import {
  formatarCodigo,
  formatarData,
  formatarDiferenca,
  formatarMoeda,
  formatarParticipacao,
  textoPeriodo,
} from '../../utils/formatadores'
import { textoPagamento } from '../../utils/pagamento'
import type { RelatorioPdf } from '../../utils/pdf/relatorio'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { ValorClicavel } from '../analise/ValorClicavel'
import { GraficoValores } from '../graficos/GraficoValores'
import {
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Indicadores,
  ResultadoConsulta,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../ui'
import { DetalheVendaModal } from '../vendas/DetalheVendaModal'
import { BotoesRelatorio } from './BotoesRelatorio'
import { formatarQuantidade } from '../../utils/quantidade'

const SEM_CLIENTE = 'Pedido de venda avulso'

/** Os números do alto que saem de uma lista de vendas, pelo nome. */
const MEDIDA_DO_INDICADOR: Record<string, Numero['medida']> = {
  Faturamento: 'liquido',
  Vendas: 'quantidade',
  'Ticket médio': 'ticket',
  Descontos: 'desconto',
  'Juros recebidos': 'juros',
  'Diferença nos totais': 'diferenca',
  'Impostos somados': 'impostos',
  Devolvido: 'devolvido',
}

/** O que a pessoa escolhe dentro do relatório, guardado também nos favoritos. */
export interface EscolhasDeVendas {
  busca: string
  comItens: boolean
  aoBuscar: (busca: string) => void
  aoDetalhar: (comItens: boolean) => void
}

export function RelatorioVendasPeriodo({
  periodo,
  escolhas,
}: {
  periodo: Periodo
  escolhas: EscolhasDeVendas
}) {
  const consultar = useCallback(() => relatorioVendas(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(dados) =>
        dados.quantidadeTotal === 0 ? (
          <Vazio titulo="Nenhum pedido de venda no período" />
        ) : (
          <Conteudo dados={dados} periodo={periodo} escolhas={escolhas} />
        )
      }
    </ResultadoConsulta>
  )
}

function indicadoresDe(dados: RelatorioVendas) {
  const [melhorCliente] = dados.clientes
  const comDiferenca = dados.vendas.filter(({ diferenca }) => diferenca !== 0).length
  return [
    {
      nome: 'Faturamento',
      valor: formatarMoeda(dados.totalGeral),
      detalhe: 'com impostos e juros, sem o devolvido',
    },
    {
      nome: 'Vendas',
      valor: String(dados.quantidadeTotal),
      detalhe: `${dados.itensVendidos} ${dados.itensVendidos === 1 ? 'item vendido' : 'itens vendidos'}`,
    },
    { nome: 'Ticket médio', valor: formatarMoeda(dados.ticketMedio), detalhe: 'por pedido de venda' },
    {
      nome: 'Descontos',
      valor: formatarMoeda(dados.desconto),
      detalhe: `${formatarParticipacao(dados.desconto, dados.subtotal)} do valor dos itens`,
    },
    { nome: 'Juros recebidos', valor: formatarMoeda(dados.juros), detalhe: 'nas vendas parceladas' },
    ...(comDiferenca > 0
      ? [
          {
            nome: 'Diferença nos totais',
            valor: formatarDiferenca(dados.diferenca),
            detalhe: `${comDiferenca} ${comDiferenca === 1 ? 'venda não bate' : 'vendas não batem'} com os itens`,
          },
        ]
      : []),
    ...(dados.impostos > 0
      ? [
          {
            nome: 'Impostos somados',
            valor: formatarMoeda(dados.impostos),
            detalhe: 'cobrados por fora do preço',
          },
        ]
      : []),
    ...(dados.devolvido > 0
      ? [
          {
            nome: 'Devolvido',
            valor: formatarMoeda(dados.devolvido),
            detalhe: 'das vendas do período',
          },
        ]
      : []),
    {
      nome: 'Clientes atendidos',
      valor: String(dados.clientesAtendidos),
      detalhe: melhorCliente && `quem mais comprou: ${melhorCliente.nome}`,
    },
  ]
}

const colunasGrupo = (titulo: string, totalGeral: number): Coluna<GrupoVendas>[] => [
  { titulo, celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  { titulo: 'Vendas', numerica: true, celula: ({ quantidade }) => quantidade },
  { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
  { titulo: 'Parte', numerica: true, celula: ({ total }) => formatarParticipacao(total, totalGeral) },
]

const COLUNAS_CLIENTE: Coluna<ClienteRelatorio & { posicao: number }>[] = [
  { titulo: 'Posição', numerica: true, celula: ({ posicao }) => `${posicao}º` },
  { titulo: 'Cliente', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  {
    titulo: 'CPF ou CNPJ',
    celula: ({ documento }) => (
      <span className="whitespace-nowrap tabular-nums">{formatarDocumento(documento)}</span>
    ),
  },
  { titulo: 'Compras', numerica: true, celula: ({ quantidade }) => quantidade },
  { titulo: 'Última compra', celula: ({ ultimaCompra }) => formatarData(ultimaCompra) },
  { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
]

const COLUNAS_PRODUTO: Coluna<ProdutoRelatorio & { posicao: number }>[] = [
  { titulo: 'Posição', numerica: true, celula: ({ posicao }) => `${posicao}º` },
  { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  { titulo: 'Categoria', celula: ({ categoria }) => categoria ?? 'Sem categoria' },
  { titulo: 'Quantidade', numerica: true, celula: ({ quantidade }) => quantidade },
  { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
]

function comPosicao<T>(lista: T[]) {
  return lista.map((item, i) => ({ ...item, posicao: i + 1 }))
}

function Conteudo({
  dados,
  periodo,
  escolhas: { busca, comItens, aoBuscar: setBusca, aoDetalhar: setComItens },
}: {
  dados: RelatorioVendas
  periodo: Periodo
  escolhas: EscolhasDeVendas
}) {
  const { nomeForma } = useFormasPagamento()
  const [detalhe, setDetalhe] = useState<number>()
  const [numero, setNumero] = useState<Numero>()
  const explicar = (titulo: string, medida: Numero['medida'], filtro?: Numero['filtro'], filtros?: string[]) =>
    setNumero({ titulo, medida, filtro, filtros, origem: 'VENDAS', periodo })
  const clicavel = (rotulo: string, total: number, abrir: () => void) => (
    <ValorClicavel rotulo={`Ver de onde veio ${rotulo}: ${formatarMoeda(total)}`} onClick={abrir}>
      {formatarMoeda(total)}
    </ValorClicavel>
  )
  /** A coluna Total das listas por grupo abre as vendas do grupo. */
  function comTotalClicavel<T extends { total: number }>(colunas: Coluna<T>[], abrir: (linha: T) => () => void, nome: (linha: T) => string) {
    return colunas.map((coluna) =>
      coluna.titulo === 'Total'
        ? { ...coluna, celula: (linha: T) => clicavel(nome(linha), linha.total, abrir(linha)) }
        : coluna,
    )
  }
  const { passo, pontos } = evolucaoDasVendas(dados.porDia, periodo)

  const encontradas = dados.vendas.filter((venda) =>
    combinaComBusca(busca, venda.id, [
      venda.cliente ?? SEM_CLIENTE,
      venda.documento,
      venda.documento && formatarDocumento(venda.documento),
      venda.vendedor,
    ]),
  )

  const colunasVenda: Coluna<VendaRelatorio>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    {
      titulo: 'Cliente',
      celula: ({ cliente }) => <span className="font-medium">{cliente ?? SEM_CLIENTE}</span>,
    },
    { titulo: 'Vendedor', celula: ({ vendedor }) => vendedor },
    { titulo: 'Pagamento', celula: (venda) => textoPagamento(venda, nomeForma) },
    { titulo: 'Itens', numerica: true, celula: ({ quantidadeItens }) => quantidadeItens },
    { titulo: 'Desconto', numerica: true, celula: ({ desconto }) => formatarMoeda(desconto) },
    {
      titulo: 'Total',
      numerica: true,
      celula: ({ total, devolvido, diferenca }) => (
        <>
          {formatarMoeda(total)}
          {diferenca !== 0 && (
            <span className="block text-xs text-texto-suave">
              diferença {formatarDiferenca(diferenca)}
            </span>
          )}
          {devolvido > 0 && (
            <span className="block text-xs text-texto-suave">
              devolvido {formatarMoeda(devolvido)}
            </span>
          )}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: ({ id }) => (
        <BotaoIcone
          icone={Eye}
          dica="Ver detalhes"
          alvo={`pedido de venda ${formatarCodigo(id)}`}
          onClick={() => setDetalhe(id)}
        />
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-4 print:hidden">
        <CaixaMarcar
          rotulo="Detalhar os itens de cada pedido de venda no arquivo"
          checked={comItens}
          onChange={(evento) => setComItens(evento.target.checked)}
        />
        <BotoesRelatorio
          arquivo={`relatorio-de-vendas-${periodo.dataInicio}-a-${periodo.dataFim}`}
          montar={() => montarPdf(dados, periodo, comItens, nomeForma)}
        />
      </div>
      <Indicadores
        itens={indicadoresDe(dados).map((item) => {
          const medida = MEDIDA_DO_INDICADOR[item.nome]
          return medida ? { ...item, aoClicar: () => explicar(item.nome, medida) } : item
        })}
      />
      <Cartao titulo={`Faturamento por ${passo}`}>
        <GraficoValores
          descricao={`Faturamento por ${passo}. ${pontos
            .map(({ nome, valor }) => `${nome}: ${formatarMoeda(valor)}`)
            .join('; ')}`}
          rotulos={pontos.map(({ nome }) => nome)}
          series={[{ nome: 'Faturamento', valores: pontos.map(({ valor }) => valor), cor: 'azul' }]}
        />
      </Cartao>
      <div className="grid gap-4 xl:grid-cols-2">
        <Cartao titulo="Por forma de pagamento" className="min-w-0">
          <Tabela
            legenda="Vendas por forma de pagamento"
            colunas={comTotalClicavel(
              colunasGrupo('Forma', dados.totalGeral),
              ({ chave, nome }) => () => explicar(`Vendas em ${nome}`, 'forma', { forma: chave }, [`forma de pagamento ${nome}`]),
              ({ nome }) => nome,
            )}
            linhas={dados.pagamentos}
            chave={({ chave }) => chave}
          />
        </Cartao>
        <Cartao titulo="Por vendedor" className="min-w-0">
          <Tabela
            legenda="Vendas por vendedor"
            colunas={comTotalClicavel(
              colunasGrupo('Vendedor', dados.totalGeral),
              ({ chave, nome }) => () =>
                explicar(`Vendas de ${nome}`, 'liquido', { vendedorId: Number(chave) }, [`vendedor ${nome}`]),
              ({ nome }) => nome,
            )}
            linhas={dados.vendedores}
            chave={({ chave }) => chave}
          />
        </Cartao>
      </div>
      <Cartao titulo="Clientes que mais compraram">
        <TabelaPaginada
          legenda="Clientes que mais compraram"
          colunas={comTotalClicavel(
            COLUNAS_CLIENTE,
            ({ nome, documento }) => () => explicar(`Compras de ${nome}`, 'liquido', { documento }, [`cliente ${nome}`]),
            ({ nome }) => nome,
          )}
          linhas={comPosicao(dados.clientes)}
          chave={({ id }) => id}
          vazio={<Vazio titulo="Só houve pedido de venda avulso no período" />}
        />
      </Cartao>
      <Cartao titulo="Produtos que mais venderam">
        <TabelaPaginada
          legenda="Produtos que mais venderam"
          colunas={comTotalClicavel(
            COLUNAS_PRODUTO,
            ({ id, nome }) => () => explicar(`Vendas de ${nome}`, 'rateado', { produtoId: id }, [`produto ${nome}`]),
            ({ nome }) => nome,
          )}
          linhas={comPosicao(dados.produtos)}
          chave={({ id }) => id}
        />
      </Cartao>
      <Cartao titulo="Todas as vendas">
        <div className="mb-4 max-w-md">
          <Campo
            rotulo="Procurar"
            type="search"
            placeholder="Cliente, documento, vendedor ou código"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <TabelaPaginada
          // Busca nova começa da primeira página.
          key={busca}
          legenda="Todas as vendas"
          colunas={colunasVenda}
          linhas={encontradas}
          chave={({ id }) => id}
          vazio={<Vazio titulo="Nenhum pedido de venda encontrado" />}
        />
      </Cartao>
      {detalhe !== undefined && (
        <DetalheVendaModal id={detalhe} aoFechar={() => setDetalhe(undefined)} />
      )}
      {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
    </div>
  )
}

type NomeForma = (codigo: string | null) => string

/** O PDF e a planilha levam as listas inteiras, sem a busca nem a paginação da tela. */
function montarPdf(
  dados: RelatorioVendas,
  periodo: Periodo,
  comItens: boolean,
  nomeForma: NomeForma,
): RelatorioPdf {
  const { passo, pontos } = evolucaoDasVendas(dados.porDia, periodo)
  // Juros e impostos numa coluna só, e o devolvido junto do total, para o nome do cliente caber.
  const comAcrescimos = dados.juros > 0 || dados.impostos > 0
  const acrescimos = ({ juros, impostos }: { juros: number; impostos: number }) =>
    formatarMoeda(Math.round((juros + impostos) * 100) / 100)
  const comDiferenca = dados.vendas.some(({ diferenca }) => diferenca !== 0)
  const totalComNotas = (valor: number, devolvido: number, diferenca: number) =>
    formatarMoeda(valor) +
    (diferenca !== 0 ? `\n(diferença\n${formatarDiferenca(diferenca)})` : '') +
    (devolvido > 0 ? `\n(devolvido ${formatarMoeda(devolvido)})` : '')
  const total = formatarMoeda(dados.totalGeral)
  const secaoGrupo = (titulo: string, coluna: string, grupos: GrupoVendas[]) => ({
    titulo,
    colunas: [
      { titulo: coluna },
      { titulo: 'Vendas', numerica: true, largura: 25 },
      { titulo: 'Total', numerica: true, largura: 35 },
      { titulo: 'Parte', numerica: true, largura: 25 },
    ],
    linhas: grupos.map((grupo) => [
      grupo.nome,
      formatarQuantidade(grupo.quantidade),
      formatarMoeda(grupo.total),
      formatarParticipacao(grupo.total, dados.totalGeral),
    ]),
    total: ['Total', String(dados.quantidadeTotal), total, '100%'],
  })

  return {
    titulo: 'Relatório de vendas',
    recorte: textoPeriodo(periodo),
    indicadores: indicadoresDe(dados),
    grafico: { titulo: `Faturamento por ${passo}`, pontos },
    secoes: [
      secaoGrupo('Vendas por forma de pagamento', 'Forma', dados.pagamentos),
      secaoGrupo('Vendas por vendedor', 'Vendedor', dados.vendedores),
      {
        titulo: 'Clientes que mais compraram',
        colunas: [
          { titulo: '#', numerica: true, largura: 9 },
          { titulo: 'Cliente' },
          { titulo: 'CPF ou CNPJ', largura: 34 },
          { titulo: 'Compras', numerica: true, largura: 17 },
          { titulo: 'Última compra', largura: 24 },
          { titulo: 'Total', numerica: true, largura: 28 },
        ],
        linhas: dados.clientes.map((cliente, i) => [
          String(i + 1),
          cliente.nome,
          formatarDocumento(cliente.documento),
          String(cliente.quantidade),
          formatarData(cliente.ultimaCompra),
          formatarMoeda(cliente.total),
        ]),
        vazio: 'Só houve pedido de venda avulso no período.',
      },
      {
        titulo: 'Produtos que mais venderam',
        colunas: [
          { titulo: '#', numerica: true, largura: 9 },
          { titulo: 'Referência', largura: 28 },
          { titulo: 'Produto' },
          { titulo: 'Categoria', largura: 34 },
          { titulo: 'Quantidade', numerica: true, largura: 20 },
          { titulo: 'Total', numerica: true, largura: 28 },
        ],
        linhas: dados.produtos.map((produto, i) => [
          String(i + 1),
          produto.codigo,
          produto.nome,
          produto.categoria ?? 'Sem categoria',
          formatarQuantidade(produto.quantidade),
          formatarMoeda(produto.total),
        ]),
      },
      {
        titulo: 'Todas as vendas',
        colunas: [
          { titulo: 'Código', largura: 14 },
          { titulo: 'Data', largura: 18 },
          { titulo: 'Cliente' },
          { titulo: 'Vendedor', largura: 25 },
          { titulo: 'Pagamento', largura: 27 },
          { titulo: 'Itens', numerica: true, largura: 11 },
          { titulo: 'Desconto', numerica: true, largura: 20 },
          ...(comAcrescimos ? [{ titulo: 'Acréscimos', numerica: true, largura: 20 }] : []),
          { titulo: 'Total', numerica: true, largura: 25 },
        ],
        linhas: dados.vendas.map((venda) => [
          formatarCodigo(venda.id),
          formatarData(venda.data),
          venda.cliente ?? SEM_CLIENTE,
          venda.vendedor,
          textoPagamento(venda, nomeForma),
          formatarQuantidade(venda.quantidadeItens),
          formatarMoeda(venda.desconto),
          ...(comAcrescimos ? [acrescimos(venda)] : []),
          totalComNotas(venda.total, venda.devolvido, venda.diferenca),
        ]),
        detalhes: comItens
          ? dados.vendas.map(({ id, itens }) =>
              // O código se repete porque a linha da venda pode ficar na página anterior.
              [
                `Itens do pedido de venda ${formatarCodigo(id)}`,
                ...itens.map(
                  (item) =>
                    `${formatarQuantidade(item.quantidade)} x ${item.nome} a ${formatarMoeda(item.precoUnitario)}` +
                    (item.descontoUnitario > 0
                      ? `, desconto de ${formatarMoeda(item.descontoUnitario)} por unidade`
                      : '') +
                    `: ${formatarMoeda(item.total)}` +
                    (item.quantidadeDevolvida > 0
                      ? ` (${formatarQuantidade(item.quantidadeDevolvida)} devolvidos)`
                      : ''),
                ),
              ].join('\n'),
            )
          : undefined,
        total: [
          'Total',
          '',
          `${dados.quantidadeTotal} ${dados.quantidadeTotal === 1 ? 'venda' : 'vendas'}`,
          '',
          '',
          String(dados.itensVendidos),
          formatarMoeda(dados.desconto),
          ...(comAcrescimos ? [acrescimos(dados)] : []),
          totalComNotas(dados.totalGeral, dados.devolvido, dados.diferenca),
        ],
      },
    ],
    observacao:
      (comAcrescimos ? 'Os acréscimos são os juros e os impostos somados à pedido de venda. ' : '') +
      (comDiferenca
        ? 'A diferença aparece quando o total gravado na venda não bate com a soma dos itens. '
        : '') +
      'O total por produto considera o desconto e não considera os acréscimos. ' +
      'O pedido de venda avulso não entra na lista de clientes. ' +
      'A devolução é descontada na data do pedido de venda, e não na data em que foi feita.',
  }
}

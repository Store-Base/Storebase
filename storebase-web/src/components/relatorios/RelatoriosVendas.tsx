import { useCallback } from 'react'
import { relatorioClientes, relatorioFaturamento, relatorioVendas } from '../../services/relatorios'
import type { ClienteCompras, FaturamentoMes, FormaPagamento, Periodo } from '../../types'
import { completarAno } from '../../utils/datas'
import { formatarDocumento } from '../../utils/documento'
import { formatarMoeda } from '../../utils/formatadores'
import { NOME_FORMA_PAGAMENTO } from '../../utils/pagamento'
import { GraficoValores } from '../graficos/GraficoValores'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela, Vazio } from '../ui'

const COLUNAS_FORMA: Coluna<[string, number]>[] = [
  {
    titulo: 'Forma',
    celula: ([forma]) => NOME_FORMA_PAGAMENTO[forma as FormaPagamento] ?? 'Não informado',
  },
  { titulo: 'Total', numerica: true, celula: ([, total]) => formatarMoeda(total) },
]

export function RelatorioVendasPeriodo({ periodo }: { periodo: Periodo }) {
  const consultar = useCallback(() => relatorioVendas(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {({ quantidadeTotal, totalGeral, porPagamento }) => (
        <div className="flex flex-col gap-4">
          <Indicadores
            itens={[
              { nome: 'Total de vendas', valor: quantidadeTotal },
              { nome: 'Receita total', valor: formatarMoeda(totalGeral) },
            ]}
          />
          <Cartao titulo="Por forma de pagamento">
            <Tabela
              legenda="Vendas por forma de pagamento"
              colunas={COLUNAS_FORMA}
              linhas={Object.entries(porPagamento)}
              chave={([forma]) => forma}
              vazio={<Vazio titulo="Nenhuma venda no período" />}
            />
          </Cartao>
        </div>
      )}
    </ResultadoConsulta>
  )
}

const COLUNAS_MES: Coluna<FaturamentoMes>[] = [
  { titulo: 'Mês', celula: ({ mes }) => mes },
  {
    titulo: 'Receita bruta',
    numerica: true,
    celula: ({ receitaBruta }) => formatarMoeda(receitaBruta),
  },
  {
    titulo: 'Receita líquida',
    numerica: true,
    celula: ({ receitaLiquida }) => formatarMoeda(receitaLiquida),
  },
]

export function RelatorioFaturamentoAno({ ano }: { ano: number }) {
  const consultar = useCallback(() => relatorioFaturamento(ano), [ano])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(dados) => {
        const meses = completarAno(dados, ano)
        const somar = (campo: 'receitaBruta' | 'receitaLiquida') =>
          dados.reduce((soma, mes) => soma + mes[campo], 0)
        return (
          <div className="flex flex-col gap-4">
            <Indicadores
              itens={[
                {
                  nome: `Receita bruta em ${ano}`,
                  valor: formatarMoeda(somar('receitaBruta')),
                  detalhe: 'antes do desconto',
                },
                {
                  nome: `Receita líquida em ${ano}`,
                  valor: formatarMoeda(somar('receitaLiquida')),
                  detalhe: 'com desconto e juros',
                },
              ]}
            />
            <Cartao titulo={`Faturamento por mês em ${ano}`}>
              <GraficoValores
                descricao={`Faturamento por mês em ${ano}. Os valores estão na tabela a seguir.`}
                rotulos={meses.map(({ mes }) => mes)}
                series={[
                  {
                    nome: 'Receita bruta',
                    valores: meses.map(({ receitaBruta }) => receitaBruta),
                    cor: 'laranja',
                  },
                  {
                    nome: 'Receita líquida',
                    valores: meses.map(({ receitaLiquida }) => receitaLiquida),
                    cor: 'azul',
                  },
                ]}
              />
            </Cartao>
            <Tabela
              legenda={`Faturamento por mês em ${ano}`}
              colunas={COLUNAS_MES}
              linhas={meses}
              chave={({ mes }) => mes}
            />
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

const COLUNAS_CLIENTE: Coluna<ClienteCompras>[] = [
  { titulo: 'Cliente', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  {
    titulo: 'CPF ou CNPJ',
    celula: ({ cpf }) => <span className="tabular-nums">{formatarDocumento(cpf)}</span>,
  },
  { titulo: 'Compras', numerica: true, celula: ({ qtdCompras }) => qtdCompras },
  {
    titulo: 'Total gasto',
    numerica: true,
    celula: ({ totalCompras }) => formatarMoeda(totalCompras),
  },
]

export function RelatorioClientesPeriodo({ periodo }: { periodo: Periodo }) {
  const consultar = useCallback(() => relatorioClientes(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(clientes) => (
        <Tabela
          legenda="Compras por cliente"
          colunas={COLUNAS_CLIENTE}
          linhas={clientes}
          chave={({ cpf }) => cpf}
        />
      )}
    </ResultadoConsulta>
  )
}

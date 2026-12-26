import { useCallback, useState } from 'react'
import { retrospectiva } from '../../services/analises'
import type { Destaque, MesComparado, Retrospectiva } from '../../types/analise'
import { dataIso } from '../../utils/datas'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { ValorClicavel } from '../analise/ValorClicavel'
import { GraficoValores } from '../graficos/GraficoValores'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela, Vazio } from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'
import { formatarQuantidade } from '../../utils/quantidade'

const MESES = 'Jan Fev Mar Abr Mai Jun Jul Ago Set Out Nov Dez'.split(' ')

/** "+12%" sobre o anterior; sem base, "sem comparação". */
function variacao(atual: number, anterior: number): string {
  if (anterior === 0) return 'sem comparação'
  const parte = Math.round(((atual - anterior) / anterior) * 1000) / 10
  return `${parte > 0 ? '+' : ''}${parte.toLocaleString('pt-BR')}%`
}

export function RelatorioRetrospectiva({ ano }: { ano: number }) {
  const consultar = useCallback(() => retrospectiva(ano), [ano])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(dados) =>
        dados.atual.quantidade === 0 && dados.anterior.quantidade === 0 ? (
          <Vazio titulo={`Nenhum pedido de venda em ${ano} nem em ${ano - 1}`} />
        ) : (
          <Conteudo dados={dados} />
        )
      }
    </ResultadoConsulta>
  )
}

function Conteudo({ dados }: { dados: Retrospectiva }) {
  const { ano, ate, atual, anterior } = dados
  const [numero, setNumero] = useState<Numero>()
  const parcial = !ate.endsWith('-12-31')
  const recorte = parcial
    ? `${ano} até ${formatarData(ate)}, contra o mesmo período de ${ano - 1}`
    : `${ano} contra ${ano - 1}`

  function explicar(titulo: string, mes?: number) {
    const inicio = new Date(ano, mes === undefined ? 0 : mes - 1, 1)
    const fim = mes === undefined ? ate : dataIso(new Date(ano, mes, 0))
    setNumero({
      titulo,
      medida: 'liquido',
      origem: 'RETROSPECTIVA',
      periodo: { dataInicio: dataIso(inicio), dataFim: fim > ate ? ate : fim },
    })
  }

  const indicadores = [
    { nome: `Vendido em ${ano}`, valor: formatarMoeda(atual.total), detalhe: `${variacao(atual.total, anterior.total)} (antes ${formatarMoeda(anterior.total)})` },
    { nome: 'Vendas', valor: String(atual.quantidade), detalhe: `${variacao(atual.quantidade, anterior.quantidade)} (antes ${anterior.quantidade})` },
    { nome: 'Ticket médio', valor: formatarMoeda(atual.ticketMedio), detalhe: `${variacao(atual.ticketMedio, anterior.ticketMedio)} (antes ${formatarMoeda(anterior.ticketMedio)})` },
    { nome: 'Clientes identificados', valor: String(atual.clientes), detalhe: `antes ${anterior.clientes}` },
    { nome: 'Unidades vendidas', valor: formatarQuantidade(atual.unidades), detalhe: `antes ${formatarQuantidade(anterior.unidades)}` },
  ]
  const melhores = [...dados.meses].sort((a, b) => b.total - a.total).filter((m) => m.total > 0).slice(0, 3)

  const colunasMes: Coluna<MesComparado>[] = [
    { titulo: 'Mês', celula: (m) => MESES[m.mes - 1] },
    {
      titulo: String(ano),
      numerica: true,
      celula: (m) => (
        <ValorClicavel
          rotulo={`Ver de onde veio o total de ${MESES[m.mes - 1]}: ${formatarMoeda(m.total)}`}
          onClick={() => explicar(`Vendas de ${MESES[m.mes - 1]}/${ano}`, m.mes)}
        >
          {formatarMoeda(m.total)}
        </ValorClicavel>
      ),
    },
    { titulo: String(ano - 1), numerica: true, celula: (m) => formatarMoeda(m.anterior) },
    { titulo: 'Variação', numerica: true, celula: (m) => variacao(m.total, m.anterior) },
  ]
  const colunasDestaque = (titulo: string, quantidade: string): Coluna<Destaque>[] => [
    { titulo, celula: (d) => <span className="font-medium">{d.nome}</span> },
    { titulo: quantidade, numerica: true, celula: (d) => d.quantidade },
    { titulo: String(ano), numerica: true, celula: (d) => formatarMoeda(d.total) },
    { titulo: String(ano - 1), numerica: true, celula: (d) => formatarMoeda(d.anterior) },
  ]
  const secaoDestaque = (titulo: string, coluna: string, quantidade: string, lista: Destaque[]) => ({
    titulo,
    colunas: [
      { titulo: coluna },
      { titulo: quantidade, numerica: true, largura: 22 },
      { titulo: String(ano), numerica: true, largura: 32 },
      { titulo: String(ano - 1), numerica: true, largura: 32 },
    ],
    linhas: lista.map((d) => [d.nome, formatarQuantidade(d.quantidade), formatarMoeda(d.total), formatarMoeda(d.anterior)]),
    vazio: 'Nada no período.',
  })

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <p className="text-sm text-texto-suave">{recorte}.</p>
        <div className="print:hidden">
          <BotoesRelatorio
            arquivo={`retrospectiva-${ano}`}
            montar={() => ({
              titulo: `Retrospectiva de ${ano}`,
              recorte,
              indicadores,
              grafico: {
                titulo: `Vendido por mês em ${ano}`,
                pontos: dados.meses.map((m) => ({ nome: MESES[m.mes - 1], valor: m.total })),
              },
              secoes: [
                {
                  titulo: 'Mês a mês',
                  colunas: [
                    { titulo: 'Mês' },
                    { titulo: String(ano), numerica: true },
                    { titulo: String(ano - 1), numerica: true },
                    { titulo: 'Variação', numerica: true },
                  ],
                  linhas: dados.meses.map((m) => [
                    MESES[m.mes - 1],
                    formatarMoeda(m.total),
                    formatarMoeda(m.anterior),
                    variacao(m.total, m.anterior),
                  ]),
                  total: ['Total', formatarMoeda(atual.total), formatarMoeda(anterior.total), variacao(atual.total, anterior.total)],
                },
                secaoDestaque('Produtos que mais venderam', 'Produto', 'Unidades', dados.produtos),
                secaoDestaque('Clientes que mais compraram', 'Cliente', 'Compras', dados.clientes),
              ],
              observacao: 'Sem as vendas canceladas e sem o que foi devolvido.',
            })}
          />
        </div>
      </div>
      <Indicadores
        itens={indicadores.map((item, i) => (i < 3 ? { ...item, aoClicar: () => explicar(item.nome) } : item))}
      />
      {melhores.length > 0 && (
        <p className="text-sm">
          Melhores meses:{' '}
          <strong>{melhores.map((m) => `${MESES[m.mes - 1]} (${formatarMoeda(m.total)})`).join(', ')}</strong>.
        </p>
      )}
      <Cartao titulo="Mês a mês">
        <GraficoValores
          descricao={`Vendido por mês em ${ano} e em ${ano - 1}. Os valores estão na tabela a seguir.`}
          rotulos={dados.meses.map((m) => MESES[m.mes - 1])}
          series={[
            { nome: String(ano - 1), valores: dados.meses.map((m) => m.anterior), cor: 'laranja' },
            { nome: String(ano), valores: dados.meses.map((m) => m.total), cor: 'azul' },
          ]}
        />
      </Cartao>
      <Tabela legenda="Comparação mês a mês" colunas={colunasMes} linhas={dados.meses} chave={(m) => m.mes} />
      <Cartao titulo="Produtos que mais venderam">
        <Tabela
          legenda="Produtos que mais venderam no ano"
          colunas={colunasDestaque('Produto', 'Unidades')}
          linhas={dados.produtos.map((d, chave) => ({ ...d, chave }))}
          chave={(d) => (d as Destaque & { chave: number }).chave}
        />
      </Cartao>
      <Cartao titulo="Clientes que mais compraram">
        <Tabela
          legenda="Clientes que mais compraram no ano"
          colunas={colunasDestaque('Cliente', 'Compras')}
          linhas={dados.clientes.map((d, chave) => ({ ...d, chave }))}
          chave={(d) => (d as Destaque & { chave: number }).chave}
        />
      </Cartao>
      {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
    </div>
  )
}

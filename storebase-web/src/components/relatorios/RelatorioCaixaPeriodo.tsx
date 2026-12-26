import { Eye } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { buscarCaixa } from '../../services/caixa'
import { relatorioCaixa } from '../../services/relatorios'
import type { Caixa, Periodo, RelatorioCaixa } from '../../types'
import {
  descreverMovimento,
  linhasDaGaveta,
  textoDiferenca,
  tomDiferenca,
} from '../../utils/caixa'
import {
  formatarCodigo,
  formatarDataHora,
  formatarMoeda,
  textoPeriodo,
} from '../../utils/formatadores'
import { ConteudoCaixa, FormasDoCaixa } from '../caixa/ConteudoCaixa'
import {
  BotaoIcone,
  Botao,
  Cartao,
  type Coluna,
  Etiqueta,
  Indicadores,
  Modal,
  ResultadoConsulta,
  TabelaPaginada,
  Vazio,
} from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'

const COMO_LER =
  'Cada caixa entra no dia em que foi aberto. Só o dinheiro é contado; as outras formas aparecem para conferir com a maquininha e o banco. A diferença é o contado menos o esperado e soma só os caixas já fechados.'

const situacao = ({ diferenca }: Caixa) =>
  diferenca === null ? 'Aberto' : textoDiferenca(diferenca)

export function RelatorioCaixaPeriodo({ periodo }: { periodo: Periodo }) {
  const { nomeForma } = useFormasPagamento()
  const [detalhe, setDetalhe] = useState<number>()
  const consultar = useCallback(() => relatorioCaixa(periodo), [periodo])

  const colunas: Coluna<Caixa>[] = [
    {
      titulo: 'Caixa',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    {
      titulo: 'Abertura',
      celula: ({ abertoEm, abertoPor }) => (
        <>
          {formatarDataHora(abertoEm)}
          <span className="block text-xs text-texto-suave">{abertoPor}</span>
        </>
      ),
    },
    {
      titulo: 'Fechamento',
      celula: ({ fechadoEm, fechadoPor }) =>
        fechadoEm && (
          <>
            {formatarDataHora(fechadoEm)}
            <span className="block text-xs text-texto-suave">{fechadoPor}</span>
          </>
        ),
    },
    {
      titulo: 'Esperado',
      numerica: true,
      celula: ({ valorEsperado }) => formatarMoeda(valorEsperado),
    },
    {
      titulo: 'Contado',
      numerica: true,
      celula: ({ valorContado }) => (valorContado === null ? '-' : formatarMoeda(valorContado)),
    },
    {
      titulo: 'Situação',
      celula: (caixa) => (
        <Etiqueta tom={caixa.diferenca === null ? 'info' : tomDiferenca(caixa.diferenca)}>
          {situacao(caixa)}
        </Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: ({ id }) => (
        <BotaoIcone
          icone={Eye}
          dica="Ver detalhes"
          alvo={`caixa ${formatarCodigo(id)}`}
          onClick={() => setDetalhe(id)}
        />
      ),
    },
  ]

  return (
    <ResultadoConsulta consultar={consultar}>
      {({ caixas, totais }) =>
        caixas.length === 0 ? (
          <Vazio titulo="Nenhum caixa aberto no período" />
        ) : (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`relatorio-de-caixa-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Relatório de caixa',
                  recorte: textoPeriodo(periodo),
                  indicadores: indicadoresDe(caixas.length, totais).map((indicador) => ({
                    ...indicador,
                    valor: String(indicador.valor),
                  })),
                  secoes: [
                    {
                      titulo: 'Caixas',
                      colunas: [
                        { titulo: 'Abertura', largura: 26 },
                        { titulo: 'Fechamento', largura: 26 },
                        { titulo: 'Inicial', numerica: true },
                        { titulo: 'Vendas', numerica: true },
                        { titulo: 'Reforços', numerica: true },
                        { titulo: 'Retiradas', numerica: true },
                        { titulo: 'Devolvido', numerica: true },
                        { titulo: 'Contas', numerica: true },
                        { titulo: 'Esperado', numerica: true },
                        { titulo: 'Contado', numerica: true },
                        { titulo: 'Diferença', numerica: true },
                      ],
                      linhas: caixas.map((caixa) => [
                        formatarDataHora(caixa.abertoEm),
                        caixa.fechadoEm ? formatarDataHora(caixa.fechadoEm) : 'Aberto',
                        formatarMoeda(caixa.valorAbertura),
                        formatarMoeda(caixa.vendasDinheiro),
                        formatarMoeda(caixa.reforcos),
                        formatarMoeda(caixa.retiradas),
                        formatarMoeda(caixa.devolucoes),
                        formatarMoeda(caixa.recebimentos - caixa.pagamentos),
                        formatarMoeda(caixa.valorEsperado),
                        caixa.valorContado === null ? '-' : formatarMoeda(caixa.valorContado),
                        caixa.diferenca === null ? '-' : formatarMoeda(caixa.diferenca),
                      ]),
                      detalhes: caixas.map(
                        (caixa) =>
                          `Caixa ${formatarCodigo(caixa.id)}. Aberto por ${caixa.abertoPor}` +
                          (caixa.fechadoPor ? `, fechado por ${caixa.fechadoPor}` : '') +
                          (caixa.observacao ? `. ${caixa.observacao}` : ''),
                      ),
                      total: [
                        'Total',
                        '',
                        '',
                        formatarMoeda(totais.vendasDinheiro),
                        formatarMoeda(totais.reforcos),
                        formatarMoeda(totais.retiradas),
                        formatarMoeda(totais.devolucoes),
                        formatarMoeda(totais.recebimentos - totais.pagamentos),
                        '',
                        '',
                        formatarMoeda(totais.diferenca),
                      ],
                    },
                    {
                      titulo: 'Por forma de pagamento',
                      colunas: [
                        { titulo: 'Forma' },
                        { titulo: 'Vendas', numerica: true, largura: 36 },
                        { titulo: 'Devolvido', numerica: true, largura: 28 },
                        { titulo: 'Recebido', numerica: true, largura: 28 },
                        { titulo: 'Pago', numerica: true, largura: 28 },
                        { titulo: 'Total', numerica: true, largura: 30 },
                      ],
                      linhas: totais.formas.map((forma) => [
                        nomeForma(forma.forma),
                        formatarMoeda(forma.vendas),
                        formatarMoeda(forma.devolucoes),
                        formatarMoeda(forma.recebimentos),
                        formatarMoeda(forma.pagamentos),
                        formatarMoeda(forma.total),
                      ]),
                      vazio: 'Nenhum pedido de venda nos caixas do período.',
                    },
                  ],
                  observacao: COMO_LER,
                })}
              />
            </div>
            <Indicadores itens={indicadoresDe(caixas.length, totais)} />
            <TabelaPaginada
              legenda="Caixas do período"
              colunas={colunas}
              linhas={caixas}
              chave={({ id }) => id}
            />
            <Cartao titulo="Por forma de pagamento">
              <FormasDoCaixa formas={totais.formas} />
            </Cartao>
            <p className="text-sm text-texto-suave">{COMO_LER}</p>
            {detalhe !== undefined && (
              <DetalheCaixaModal id={detalhe} aoFechar={() => setDetalhe(undefined)} />
            )}
          </div>
        )
      }
    </ResultadoConsulta>
  )
}

function indicadoresDe(
  quantidade: number,
  totais: RelatorioCaixa['totais'],
) {
  return [
    { nome: 'Caixas no período', valor: quantidade },
    { nome: 'Vendas em dinheiro', valor: formatarMoeda(totais.vendasDinheiro) },
    { nome: 'Reforços', valor: formatarMoeda(totais.reforcos) },
    { nome: 'Retiradas', valor: formatarMoeda(totais.retiradas) },
    {
      nome: 'Devolvido em dinheiro',
      valor: formatarMoeda(totais.devolucoes),
      detalhe: 'devoluções e cancelamentos',
    },
    { nome: 'Contas recebidas em dinheiro', valor: formatarMoeda(totais.recebimentos) },
    { nome: 'Contas pagas em dinheiro', valor: formatarMoeda(totais.pagamentos) },
    {
      nome: 'Diferença',
      valor: formatarMoeda(totais.diferenca),
      detalhe: 'contado menos esperado',
      tom: tomDiferenca(totais.diferenca),
    },
  ]
}

function DetalheCaixaModal({ id, aoFechar }: { id: number; aoFechar: () => void }) {
  const { nomeForma } = useFormasPagamento()
  const consultar = useCallback(() => buscarCaixa(id), [id])
  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Caixa ${formatarCodigo(id)}`}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      <ResultadoConsulta consultar={consultar}>
        {(caixa) => (
          <div className="flex flex-col gap-4">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <p className="text-sm text-texto-suave">
                Aberto em {formatarDataHora(caixa.abertoEm)}, por {caixa.abertoPor}.
                {caixa.fechadoEm &&
                  ` Fechado em ${formatarDataHora(caixa.fechadoEm)}, por ${caixa.fechadoPor}, com ${formatarMoeda(caixa.valorContado ?? 0)} contados. ${situacao(caixa)}.`}
                {caixa.observacao && (
                  <span className="mt-1 block text-texto">
                    <strong>Observação:</strong> {caixa.observacao}
                  </span>
                )}
              </p>
              <BotoesRelatorio
                arquivo={`caixa-${formatarCodigo(id)}`}
                montar={() => ({
                  titulo: `Caixa ${formatarCodigo(id)}`,
                  recorte: `Aberto em ${formatarDataHora(caixa.abertoEm)}, por ${caixa.abertoPor}${caixa.fechadoEm ? `. Fechado em ${formatarDataHora(caixa.fechadoEm)}, por ${caixa.fechadoPor}` : ''}`,
                  indicadores: [
                    { nome: 'Dinheiro esperado', valor: formatarMoeda(caixa.valorEsperado) },
                    {
                      nome: 'Dinheiro contado',
                      valor:
                        caixa.valorContado === null ? '-' : formatarMoeda(caixa.valorContado),
                    },
                    {
                      nome: 'Diferença',
                      valor: caixa.diferenca === null ? '-' : formatarMoeda(caixa.diferenca),
                      detalhe: situacao(caixa),
                    },
                  ],
                  secoes: [
                    {
                      titulo: 'Dinheiro na gaveta',
                      colunas: [
                        { titulo: 'Lançamento' },
                        { titulo: 'Valor', numerica: true, largura: 40 },
                      ],
                      linhas: linhasDaGaveta(caixa).map(({ nome, valor }) => [
                        nome,
                        formatarMoeda(valor),
                      ]),
                      total: ['Dinheiro esperado', formatarMoeda(caixa.valorEsperado)],
                    },
                    {
                      titulo: 'Por forma de pagamento',
                      colunas: [
                        { titulo: 'Forma' },
                        { titulo: 'Vendas', numerica: true, largura: 36 },
                        { titulo: 'Devolvido', numerica: true, largura: 28 },
                        { titulo: 'Recebido', numerica: true, largura: 28 },
                        { titulo: 'Pago', numerica: true, largura: 28 },
                        { titulo: 'Total', numerica: true, largura: 30 },
                      ],
                      linhas: caixa.formas.map((forma) => [
                        nomeForma(forma.forma),
                        formatarMoeda(forma.vendas),
                        formatarMoeda(forma.devolucoes),
                        formatarMoeda(forma.recebimentos),
                        formatarMoeda(forma.pagamentos),
                        formatarMoeda(forma.total),
                      ]),
                      vazio: 'Nenhum pedido de venda neste caixa.',
                    },
                    {
                      titulo: 'Movimentos',
                      colunas: [
                        { titulo: 'Data', largura: 28 },
                        { titulo: 'Movimento' },
                        { titulo: 'Forma', largura: 32 },
                        { titulo: 'Funcionário', largura: 34 },
                        { titulo: 'Valor', numerica: true, largura: 28 },
                      ],
                      linhas: (caixa.movimentos ?? []).map((movimento) => [
                        formatarDataHora(movimento.data),
                        descreverMovimento(movimento),
                        nomeForma(movimento.formaPagamento),
                        movimento.funcionario,
                        formatarMoeda(movimento.valor),
                      ]),
                      vazio: 'Nenhum movimento neste caixa.',
                    },
                  ],
                  observacao: caixa.observacao ? `Observação: ${caixa.observacao}` : undefined,
                })}
              />
            </div>
            <ConteudoCaixa caixa={caixa} />
          </div>
        )}
      </ResultadoConsulta>
    </Modal>
  )
}

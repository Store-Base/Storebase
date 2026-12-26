import type { Fatura } from '../../types'
import { formatarDocumento } from '../../utils/documento'
import { descreverConta, porPedido, somarSaldos } from '../../utils/financeiro'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import type { RelatorioPdf } from '../../utils/pdf/relatorio'
import { BotoesRelatorio } from '../relatorios/BotoesRelatorio'
import { Botao, type Coluna, Modal, Tabela } from '../ui'

const COLUNAS: Coluna<Fatura['contas'][number]>[] = [
  { titulo: 'Lançado', celula: ({ emissao }) => formatarData(emissao) },
  { titulo: 'Descrição', celula: descreverConta },
  { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
  { titulo: 'Pago', numerica: true, celula: ({ valorPago }) => formatarMoeda(valorPago) },
  { titulo: 'A pagar', numerica: true, celula: ({ saldo }) => formatarMoeda(saldo) },
]

/** Os pedidos que a cobrança fecha, com o que cada um tem nela. */
const pedidosDa = (fatura: Fatura) =>
  porPedido(fatura.contas)
    .filter(({ vendaId }) => vendaId !== null)
    .map(({ vendaId, contas }) => ({
      vendaId: vendaId as number,
      parcelas: contas.length,
      valor: contas.reduce((soma, { valor }) => soma + Math.round(valor * 100), 0) / 100,
      saldo: somarSaldos(contas),
    }))

/** O que vai para o cliente. */
function paraImprimir(fatura: Fatura): RelatorioPdf {
  return {
    titulo: `Fatura ${formatarCodigo(fatura.id)}`,
    recorte: `${fatura.cliente}, vencimento em ${formatarData(fatura.vencimento)}`,
    indicadores: [
      {
        nome: 'Cliente',
        valor: fatura.cliente,
        detalhe: formatarDocumento(fatura.documento),
      },
      { nome: 'Vencimento', valor: formatarData(fatura.vencimento) },
      { nome: 'A pagar', valor: formatarMoeda(fatura.saldo) },
    ],
    secoes: [
      ...(pedidosDa(fatura).length
        ? [
            {
              titulo: 'Pedidos nesta cobrança',
              colunas: [
                { titulo: 'Pedido' },
                { titulo: 'Parcelas', numerica: true },
                { titulo: 'Valor', numerica: true },
                { titulo: 'A pagar', numerica: true },
              ],
              linhas: pedidosDa(fatura).map((pedido) => [
                formatarCodigo(pedido.vendaId),
                String(pedido.parcelas),
                formatarMoeda(pedido.valor),
                formatarMoeda(pedido.saldo),
              ]),
            },
          ]
        : []),
      {
        titulo: 'Lançamentos',
        colunas: [
          { titulo: 'Lançado' },
          { titulo: 'Descrição' },
          { titulo: 'Valor', numerica: true },
          { titulo: 'Pago', numerica: true },
          { titulo: 'A pagar', numerica: true },
        ],
        linhas: fatura.contas.map((conta) => [
          formatarData(conta.emissao),
          descreverConta(conta),
          formatarMoeda(conta.valor),
          formatarMoeda(conta.valorPago),
          formatarMoeda(conta.saldo),
        ]),
        total: ['', 'Total', formatarMoeda(fatura.valor), '', formatarMoeda(fatura.saldo)],
      },
    ],
    observacao: fatura.observacao ?? undefined,
  }
}

export function DetalheFaturaModal({
  fatura,
  aoFechar,
}: {
  fatura: Fatura
  aoFechar: () => void
}) {
  const codigo = formatarCodigo(fatura.id)
  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Fatura ${codigo}, ${fatura.cliente}`}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      <p className="mb-3 text-sm text-texto-suave">
        Gerada em {formatarData(fatura.emissao)}, vence em {formatarData(fatura.vencimento)}.
        {fatura.observacao && ` ${fatura.observacao}`}
      </p>
      {pedidosDa(fatura).length > 0 && (
        <p className="mb-3 text-sm">
          <span className="font-medium">Pedidos nesta cobrança:</span>{' '}
          {pedidosDa(fatura)
            .map((pedido) => `${formatarCodigo(pedido.vendaId)} (${formatarMoeda(pedido.saldo)})`)
            .join(', ')}
        </p>
      )}
      <Tabela
        legenda="Contas da fatura"
        colunas={COLUNAS}
        linhas={fatura.contas}
        chave={({ id }) => id}
      />
      <p className="mt-2 text-right font-semibold tabular-nums">
        A pagar: {formatarMoeda(fatura.saldo)}
      </p>
      <div className="mt-4 flex justify-end">
        <BotoesRelatorio arquivo={`fatura-${codigo}`} montar={() => paraImprimir(fatura)} />
      </div>
    </Modal>
  )
}

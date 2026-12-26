import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import type { Caixa, FormaDoCaixa, MovimentoCaixa } from '../../types'
import { descreverMovimento, linhasDaGaveta } from '../../utils/caixa'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { Cartao, type Coluna, Tabela, TabelaPaginada, Vazio } from '../ui'

/** A conta da gaveta, o total de cada forma e os movimentos, no caixa aberto e no detalhe do relatório. */
export function ConteudoCaixa({ caixa }: { caixa: Caixa }) {
  return (
    <>
      <div className="grid items-start gap-4 lg:grid-cols-[2fr_3fr]">
        <Cartao titulo="Dinheiro na gaveta" className="min-w-0">
          <dl className="text-sm tabular-nums">
            {linhasDaGaveta(caixa).map(({ nome, valor }) => (
              <div key={nome} className="flex justify-between gap-4 py-1">
                <dt className="text-texto-suave">{nome}</dt>
                <dd className="whitespace-nowrap">{formatarMoeda(valor)}</dd>
              </div>
            ))}
            <div className="mt-1 flex justify-between gap-4 border-t border-borda pt-2 font-bold">
              <dt>Dinheiro esperado</dt>
              <dd>{formatarMoeda(caixa.valorEsperado)}</dd>
            </div>
          </dl>
        </Cartao>
        <Cartao titulo="Por forma de pagamento" className="min-w-0">
          <FormasDoCaixa formas={caixa.formas} />
        </Cartao>
      </div>
      <Cartao titulo="Movimentos">
        <MovimentosDoCaixa movimentos={caixa.movimentos ?? []} />
      </Cartao>
    </>
  )
}

export function FormasDoCaixa({ formas }: { formas: FormaDoCaixa[] }) {
  const { nomeForma } = useFormasPagamento()
  const colunas: Coluna<FormaDoCaixa>[] = [
    { titulo: 'Forma', celula: ({ forma }) => nomeForma(forma) },
    { titulo: 'Vendas', numerica: true, celula: ({ vendas }) => formatarMoeda(vendas) },
    { titulo: 'Devolvido', numerica: true, celula: ({ devolucoes }) => formatarMoeda(devolucoes) },
    // Só aparecem quando houve baixa de conta.
    ...(formas.some(({ recebimentos, pagamentos }) => recebimentos !== 0 || pagamentos !== 0)
      ? ([
          {
            titulo: 'Recebido',
            numerica: true,
            celula: ({ recebimentos }) => formatarMoeda(recebimentos),
          },
          { titulo: 'Pago', numerica: true, celula: ({ pagamentos }) => formatarMoeda(pagamentos) },
        ] satisfies Coluna<FormaDoCaixa>[])
      : []),
    { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
  ]
  return (
    <>
      <Tabela
        legenda="Por forma de pagamento"
        colunas={colunas}
        linhas={formas}
        chave={({ forma }) => forma}
        vazio={<Vazio titulo="Nenhum pedido de venda ainda" />}
      />
      {formas.length > 0 && (
        <p className="mt-3 text-sm text-texto-suave">
          Só o dinheiro entra na contagem da gaveta. Confira as outras formas com a maquininha e o
          banco.
        </p>
      )}
    </>
  )
}

function MovimentosDoCaixa({ movimentos }: { movimentos: MovimentoCaixa[] }) {
  const { nomeForma } = useFormasPagamento()
  const colunas: Coluna<MovimentoCaixa>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
    { titulo: 'Movimento', celula: descreverMovimento },
    { titulo: 'Forma', celula: ({ formaPagamento }) => nomeForma(formaPagamento) },
    { titulo: 'Funcionário', celula: ({ funcionario }) => funcionario },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
  ]
  return (
    <TabelaPaginada
      legenda="Movimentos do caixa"
      colunas={colunas}
      linhas={movimentos}
      chave={({ id }) => id}
      vazio={<Vazio titulo="Nenhum movimento ainda" />}
    />
  )
}

import { useState } from 'react'
import { useImpostosVenda } from '../../hooks/useImpostosVenda'
import type { Orcamento } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { calcularPagamento, somarItens, valorAPagar } from '../../utils/pagamento'
import { CaixaMarcar, Confirmacao } from '../ui'

export interface OpcoesConversao {
  entrega: boolean
  credito: number
  impostosSomados: number
}

interface ConverterOrcamentoProps {
  orcamento: Orcamento
  saldoCredito: number
  nomeForma: (codigo: string | null) => string
  carregando: boolean
  /** Recusada pelo servidor, a conversão continua aberta. */
  aoConverter: (opcoes: OpcoesConversao) => Promise<void>
  aoCancelar: () => void
}

/** Calcula os impostos de novo, porque a regra e o destino podem não ser os do orçamento. */
export function ConverterOrcamento({
  orcamento,
  saldoCredito,
  nomeForma,
  carregando,
  aoConverter,
  aoCancelar,
}: ConverterOrcamentoProps) {
  const [entrega, setEntrega] = useState(false)
  const [usarCredito, setUsarCredito] = useState(false)
  const { simulacao, impostos, codigos, calculando, falhou, recalcular } = useImpostosVenda({
    clienteId: orcamento.clienteId || null,
    entrega,
    desconto: orcamento.desconto,
    itens: orcamento.itens.map(({ produto, quantidade, precoUnitario, descontoUnitario }) => ({
      produtoId: produto.id,
      quantidade,
      precoUnitario,
      descontoUnitario,
    })),
  })
  const erros = codigos?.itens.flatMap(({ erro }) => erro ?? []) ?? []

  const { parcelas, taxaJuros } = orcamento
  const aPagar = valorAPagar(somarItens(orcamento.itens), orcamento.desconto, impostos)
  const credito = Math.min(saldoCredito, aPagar)
  const { total, valorParcela } = calcularPagamento(aPagar, parcelas, taxaJuros)
  const comCredito = calcularPagamento(aPagar, parcelas, taxaJuros, credito)

  async function converter() {
    await aoConverter({ entrega, credito: usarCredito ? credito : 0, impostosSomados: impostos })
    recalcular()
  }

  return (
    <Confirmacao
      aberto
      titulo="Converter em pedido de venda"
      mensagem={
        calculando || falhou
          ? `Pedido de venda para ${orcamento.clienteNome}.`
          : `O pedido de venda para ${orcamento.clienteNome} sai com o total de ${formatarMoeda(total)} em ${nomeForma(orcamento.formaPagamento)}${parcelas > 1 ? `, ${parcelas}x de ${formatarMoeda(valorParcela)}` : ''}. O estoque é baixado e o orçamento não pode mais ser alterado.`
      }
      textoConfirmar="Converter"
      carregando={carregando || calculando}
      bloqueado={falhou || erros.length > 0}
      aoCancelar={aoCancelar}
      aoConfirmar={() => void converter()}
    >
      <div className="flex flex-col gap-3">
        <p role="status" className="text-sm text-texto-suave">
          {calculando
            ? 'Calculando os impostos...'
            : impostos > 0
              ? `Já com ${formatarMoeda(impostos)} de impostos somados. No orçamento eram ${formatarMoeda(orcamento.impostosSomados)}.`
              : ''}
        </p>
        {simulacao && simulacao.avisos.length > 0 && (
          <ul className="flex flex-col gap-1 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
            {simulacao.avisos.map((aviso) => (
              <li key={aviso}>{aviso}</li>
            ))}
          </ul>
        )}
        {falhou && (
          <p role="alert" className="text-sm font-medium text-erro-texto">
            Os impostos não foram calculados. Feche e tente de novo.
          </p>
        )}
        {erros.map((erro) => (
          <p key={erro} role="alert" className="text-sm font-medium text-erro-texto">
            {erro} Corrija no cadastro do produto.
          </p>
        ))}
        {credito > 0 && (
          <CaixaMarcar
            rotulo={`Usar ${formatarMoeda(credito)} do crédito do cliente`}
            dica={`O pedido de venda fica em ${formatarMoeda(comCredito.total)}, e faltam ${formatarMoeda(comCredito.total - credito)} para pagar.`}
            checked={usarCredito}
            onChange={(evento) => setUsarCredito(evento.target.checked)}
          />
        )}
        <CaixaMarcar
          rotulo="Pedido de venda com entrega"
          dica="O CFOP e os impostos seguem o endereço do cliente. Sem entrega, o da loja."
          checked={entrega}
          onChange={(evento) => setEntrega(evento.target.checked)}
        />
      </div>
    </Confirmacao>
  )
}

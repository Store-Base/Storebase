import type { Pagamento } from '../../hooks/usePagamento'
import type { FormaPagamento } from '../../types'
import { aceitaParcelas, MAXIMO_PARCELAS, OPCOES_FORMA_PAGAMENTO } from '../../utils/pagamento'
import { Campo, Selecao } from '../ui'

const CONDICOES = Array.from({ length: MAXIMO_PARCELAS }, (_, i) => ({
  valor: String(i + 1),
  texto: i === 0 ? 'À vista' : `${i + 1}x`,
}))

interface CamposPagamentoProps {
  pagamento: Pagamento
  mostrarErros: boolean
}

export function CamposPagamento({ pagamento, mostrarErros }: CamposPagamentoProps) {
  const { campos, erros, setDesconto, mudarForma, setParcelas, setTaxa } = pagamento
  const parcela = aceitaParcelas(campos.forma)

  return (
    <>
      <Campo
        rotulo="Desconto (R$)"
        type="number"
        min={0}
        step={0.01}
        inputMode="decimal"
        value={campos.desconto}
        onChange={(evento) => setDesconto(evento.target.value)}
        erro={mostrarErros ? erros.desconto : undefined}
      />
      <Selecao
        rotulo="Forma de pagamento"
        opcoes={OPCOES_FORMA_PAGAMENTO}
        value={campos.forma}
        onChange={(evento) => mudarForma(evento.target.value as FormaPagamento)}
      />
      <Selecao
        rotulo="Condição de pagamento"
        opcoes={CONDICOES}
        disabled={!parcela}
        dica={parcela ? undefined : 'Só cartão de crédito e boleto parcelam.'}
        value={String(campos.parcelas)}
        onChange={(evento) => setParcelas(Number(evento.target.value))}
      />
      {campos.parcelas > 1 && (
        <Campo
          rotulo="Juros por parcela (%)"
          type="number"
          min={0}
          step={0.01}
          inputMode="decimal"
          value={campos.taxa}
          onChange={(evento) => setTaxa(evento.target.value)}
          erro={mostrarErros ? erros.taxa : undefined}
        />
      )}
    </>
  )
}

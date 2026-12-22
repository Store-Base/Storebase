import type { Pagamento } from '../../hooks/usePagamento'
import type { FormaPagamento } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import {
  aceitaParcelas,
  MAXIMO_PARCELAS,
  OPCOES_FORMA_PAGAMENTO,
  type TipoDesconto,
} from '../../utils/pagamento'
import { Campo, Selecao } from '../ui'

const CONDICOES = Array.from({ length: MAXIMO_PARCELAS }, (_, i) => ({
  valor: String(i + 1),
  texto: i === 0 ? 'À vista' : `${i + 1}x`,
}))

const TIPOS_DESCONTO: { valor: TipoDesconto; texto: string }[] = [
  { valor: 'VALOR', texto: 'Em reais (R$)' },
  { valor: 'PERCENTUAL', texto: 'Em percentual (%)' },
]

interface CamposPagamentoProps {
  pagamento: Pagamento
  mostrarErros: boolean
}

export function CamposPagamento({ pagamento, mostrarErros }: CamposPagamentoProps) {
  const {
    campos,
    erros,
    resumo,
    mudarTipoDesconto,
    setDesconto,
    mudarForma,
    setParcelas,
    setTaxa,
  } = pagamento
  const emPercentual = campos.tipoDesconto === 'PERCENTUAL'
  const parcela = aceitaParcelas(campos.forma)

  return (
    <>
      <Selecao
        rotulo="Tipo de desconto"
        opcoes={TIPOS_DESCONTO}
        value={campos.tipoDesconto}
        onChange={(evento) => mudarTipoDesconto(evento.target.value as TipoDesconto)}
      />
      <Campo
        rotulo={emPercentual ? 'Desconto (%)' : 'Desconto (R$)'}
        type="number"
        min={0}
        step={0.01}
        inputMode="decimal"
        value={campos.desconto}
        onChange={(evento) => setDesconto(evento.target.value)}
        erro={mostrarErros ? erros.desconto : undefined}
        dica={
          emPercentual && resumo.desconto > 0
            ? `Equivale a ${formatarMoeda(resumo.desconto)}.`
            : undefined
        }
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

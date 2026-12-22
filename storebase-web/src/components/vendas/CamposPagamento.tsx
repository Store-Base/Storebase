import { useId } from 'react'
import type { Pagamento } from '../../hooks/usePagamento'
import { formatarMoeda } from '../../utils/formatadores'
import { Campo, Selecao } from '../ui'
import { CampoDesconto } from './CampoDesconto'

interface CamposPagamentoProps {
  pagamento: Pagamento
  mostrarErros: boolean
}

export function CamposPagamento({ pagamento, mostrarErros }: CamposPagamentoProps) {
  const {
    campos,
    descontoPorItem,
    formas,
    maximoParcelas,
    erros,
    resumo,
    mudarEmPercentual,
    setDesconto,
    mudarForma,
    setParcelas,
    setTaxa,
  } = pagamento
  const idDesconto = useId()

  return (
    <>
      {!descontoPorItem && (
        <div className="flex flex-col gap-1">
          <label htmlFor={idDesconto} className="text-sm font-medium">
            Desconto no total
          </label>
          <CampoDesconto
            id={idDesconto}
            nome="Desconto no total"
            valor={campos.desconto}
            emPercentual={campos.emPercentual}
            // O limite da categoria aparece logo, sem esperar a pessoa finalizar.
            erro={mostrarErros || campos.desconto ? erros.desconto : undefined}
            dica={
              campos.emPercentual && resumo.desconto > 0
                ? `Equivale a ${formatarMoeda(resumo.desconto)}.`
                : undefined
            }
            aoMudar={setDesconto}
            aoMudarEmPercentual={mudarEmPercentual}
          />
        </div>
      )}
      <Selecao
        rotulo="Forma de pagamento"
        opcoes={formas.map(({ codigo, nome, ativo }) => ({
          valor: codigo,
          texto: ativo ? nome : `${nome} (desativada)`,
        }))}
        value={campos.forma}
        onChange={(evento) => mudarForma(evento.target.value)}
      />
      <Selecao
        rotulo="Condição de pagamento"
        opcoes={Array.from({ length: maximoParcelas }, (_, i) => ({
          valor: String(i + 1),
          texto: i === 0 ? 'À vista' : `${i + 1}x`,
        }))}
        disabled={maximoParcelas === 1}
        dica={maximoParcelas === 1 ? 'Esta forma de pagamento não parcela.' : undefined}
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

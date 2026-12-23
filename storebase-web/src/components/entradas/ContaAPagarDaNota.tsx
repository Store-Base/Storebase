import { Plus, Trash2 } from 'lucide-react'
import type { ParcelaDigitada } from '../../utils/financeiro'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, BotaoIcone, CaixaMarcar, Campo, Cartao } from '../ui'

/** As parcelas que a entrada lança em contas a pagar. Sem nenhuma, não lança. */
export function ContaAPagarDaNota({
  parcelas,
  total,
  tentou,
  aoMudar,
}: {
  parcelas: ParcelaDigitada[]
  /** Soma dos itens da nota. */
  total: number
  tentou: boolean
  aoMudar: (parcelas: ParcelaDigitada[]) => void
}) {
  const soma = parcelas.reduce((soma, { valor }) => soma + Math.round(Number(valor) * 100), 0) / 100
  const falta = Math.max(Math.round((total - soma) * 100), 0) / 100
  const nova = () => ({
    chave: Math.max(0, ...parcelas.map(({ chave }) => chave)) + 1,
    vencimento: '',
    valor: falta > 0 ? falta.toFixed(2) : '',
  })
  const mudar = (chave: number, mudanca: Partial<ParcelaDigitada>) =>
    aoMudar(parcelas.map((p) => (p.chave === chave ? { ...p, ...mudanca } : p)))

  return (
    <Cartao titulo="Conta a pagar">
      <CaixaMarcar
        rotulo="Lançar esta nota em contas a pagar"
        dica="Cada parcela aparece em Pagar/Receber, na baixa a pagar."
        checked={parcelas.length > 0}
        onChange={(evento) => aoMudar(evento.target.checked ? [nova()] : [])}
      />
      {parcelas.length > 0 && (
        <>
          <ul className="mt-3 flex flex-col gap-3">
            {parcelas.map((parcela, i) => (
              <li key={parcela.chave} className="flex flex-wrap items-start gap-3">
                <Campo
                  rotulo={`Vencimento ${i + 1}`}
                  type="date"
                  required
                  value={parcela.vencimento}
                  onChange={(evento) => mudar(parcela.chave, { vencimento: evento.target.value })}
                  erro={tentou && !parcela.vencimento ? 'Informe o vencimento.' : undefined}
                />
                <Campo
                  rotulo={`Valor ${i + 1} (R$)`}
                  type="number"
                  step="0.01"
                  min={0.01}
                  inputMode="decimal"
                  required
                  value={parcela.valor}
                  onChange={(evento) => mudar(parcela.chave, { valor: evento.target.value })}
                  erro={tentou && !(Number(parcela.valor) > 0) ? 'Informe o valor.' : undefined}
                />
                <div className="mt-6">
                  <BotaoIcone
                    icone={Trash2}
                    dica="Remover parcela"
                    alvo={String(i + 1)}
                    onClick={() => aoMudar(parcelas.filter(({ chave }) => chave !== parcela.chave))}
                  />
                </div>
              </li>
            ))}
          </ul>
          <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
            <Botao variante="secundario" onClick={() => aoMudar([...parcelas, nova()])}>
              <Plus aria-hidden className="size-4" /> Adicionar parcela
            </Botao>
            <p className="text-sm text-texto-suave tabular-nums">
              Parcelas: {formatarMoeda(soma)}. Itens: {formatarMoeda(total)}.
            </p>
          </div>
        </>
      )}
    </Cartao>
  )
}

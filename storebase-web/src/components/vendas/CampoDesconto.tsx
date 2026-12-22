import { atributosDeAjuda, CLASSE_CONTROLE } from '../ui/controle'

interface CampoDescontoProps {
  id: string
  /** Lido pelo leitor de tela, como "Desconto por unidade: Mouse". */
  nome: string
  valor: string
  emPercentual: boolean
  erro?: string
  dica?: string
  aoMudar: (valor: string) => void
  /** Quem usa limpa o valor: 10 reais não podem virar 10% sem a pessoa perceber. */
  aoMudarEmPercentual: (emPercentual: boolean) => void
}

/** Caixa acima do campo: marcada, o desconto é em percentual; desmarcada, em reais. */
export function CampoDesconto({
  id,
  nome,
  valor,
  emPercentual,
  erro,
  dica,
  aoMudar,
  aoMudarEmPercentual,
}: CampoDescontoProps) {
  return (
    <>
      <label className="inline-flex cursor-pointer items-center gap-1.5 text-sm">
        <input
          type="checkbox"
          className="size-4 shrink-0 accent-primaria"
          aria-label={`${nome}, em percentual`}
          checked={emPercentual}
          onChange={(evento) => aoMudarEmPercentual(evento.target.checked)}
        />
        <span aria-hidden>Em %</span>
      </label>
      <div className="relative">
        <span
          aria-hidden
          className="absolute inset-y-0 left-3 flex items-center text-sm text-texto-suave"
        >
          {emPercentual ? '%' : 'R$'}
        </span>
        <input
          id={id}
          type="number"
          min={0}
          max={emPercentual ? 100 : undefined}
          step={0.01}
          inputMode="decimal"
          aria-label={`${nome}, em ${emPercentual ? 'percentual' : 'reais'}`}
          // Em style porque a classe do controle já define o espaço interno.
          style={{ paddingLeft: '2.25rem' }}
          className={`${CLASSE_CONTROLE} text-right tabular-nums`}
          value={valor}
          onChange={(evento) => aoMudar(evento.target.value)}
          onKeyDown={(evento) => {
            // Dentro de um formulário, o Enter não pode enviar.
            if (evento.key === 'Enter') evento.preventDefault()
          }}
          {...atributosDeAjuda(id, { erro, dica })}
        />
      </div>
      {erro ? (
        <p id={`${id}-erro`} role="alert" className="text-sm text-erro-texto">
          {erro}
        </p>
      ) : (
        dica && (
          <p id={`${id}-dica`} className="text-sm text-texto-suave">
            {dica}
          </p>
        )
      )}
    </>
  )
}

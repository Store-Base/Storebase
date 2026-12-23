import type { AndamentoMeta } from '../../types'
import { formatarMoeda, formatarParticipacao } from '../../utils/formatadores'

/** Barra e texto de quanto falta. Passar da meta enche a barra e mostra o que passou. */
export function ProgressoMeta({ nome, valor, vendido }: AndamentoMeta & { nome: string }) {
  if (valor === null) return <span className="text-texto-suave">Sem meta</span>
  const falta = Math.round((valor - vendido) * 100) / 100
  const parte = formatarParticipacao(vendido, valor)
  return (
    <div className="flex min-w-40 flex-col gap-1">
      <div
        role="progressbar"
        aria-label={`Meta: ${nome}`}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.min(100, Math.max(0, Math.round((vendido / valor) * 100)))}
        aria-valuetext={parte}
        className="h-2 overflow-hidden rounded-full border border-borda-campo bg-rebaixado"
      >
        <div
          className={`h-full ${falta > 0 ? 'bg-destaque' : 'bg-sucesso-texto'}`}
          style={{ width: `${Math.min(100, Math.max(0, (vendido / valor) * 100))}%` }}
        />
      </div>
      <p className="text-sm">
        <span className="font-medium">{parte}</span>
        <span className={falta > 0 ? 'text-texto-suave' : 'text-sucesso-texto'}>
          {falta > 0
            ? ` · faltam ${formatarMoeda(falta)}`
            : falta === 0
              ? ' · meta batida'
              : ` · meta batida, ${formatarMoeda(-falta)} a mais`}
        </span>
      </p>
    </div>
  )
}

import { Building2 } from 'lucide-react'
import { useLocal } from '../../hooks/useLocal'
import { CLASSE_CONTROLE } from '../ui/controle'

/** No alto de todas as telas, só quando há mais de uma empresa para escolher. */
export function TrocaDeLocal() {
  const { empresas, empresaId, trocar } = useLocal()

  if (empresas.length < 2) return null

  return (
    // Em tela estreita desce para uma linha própria, senão o título da tela some.
    <div className="flex min-w-0 items-center gap-2 max-sm:order-last max-sm:w-full" title="Empresa">
      <Building2 aria-hidden className="size-4 shrink-0 text-texto-suave max-sm:hidden" />
      <select
        aria-label="Empresa"
        className={`${CLASSE_CONTROLE} truncate sm:max-w-44`}
        value={empresaId}
        onChange={(evento) => trocar(Number(evento.target.value))}
      >
        {empresas.map(({ id, nome }) => (
          <option key={id} value={id}>
            {nome}
          </option>
        ))}
      </select>
    </div>
  )
}

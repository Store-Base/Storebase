import { Building2, type LucideIcon, Store } from 'lucide-react'
import { useLocal } from '../../hooks/useLocal'
import { CLASSE_CONTROLE } from '../ui/controle'

/** No alto de todas as telas, só quando há mais de uma empresa ou mais de uma loja para escolher. */
export function TrocaDeLocal() {
  const { empresas, lojas, empresaId, lojaId, trocar } = useLocal()

  if (empresas.length < 2 && lojas.length < 2) return null

  return (
    // Em tela estreita desce para uma linha própria, senão o título da tela some.
    <div className="flex min-w-0 gap-3 max-sm:order-last max-sm:w-full">
      {empresas.length > 1 && (
        <Escolha
          rotulo="Empresa"
          icone={Building2}
          valor={empresaId}
          opcoes={empresas}
          aoMudar={(id) => trocar(id, 1)}
        />
      )}
      {lojas.length > 1 && (
        <Escolha
          rotulo="Loja"
          icone={Store}
          valor={lojaId}
          opcoes={lojas}
          aoMudar={(id) => trocar(empresaId, id)}
        />
      )}
    </div>
  )
}

function Escolha({
  rotulo,
  icone: Icone,
  valor,
  opcoes,
  aoMudar,
}: {
  rotulo: string
  icone: LucideIcon
  valor: number
  opcoes: { id: number; nome: string }[]
  aoMudar: (id: number) => void
}) {
  return (
    <div className="flex min-w-0 items-center gap-2 max-sm:flex-1" title={rotulo}>
      <Icone aria-hidden className="size-4 shrink-0 text-texto-suave max-sm:hidden" />
      <select
        aria-label={rotulo}
        className={`${CLASSE_CONTROLE} truncate sm:max-w-44`}
        value={valor}
        onChange={(evento) => aoMudar(Number(evento.target.value))}
      >
        {opcoes.map(({ id, nome }) => (
          <option key={id} value={id}>
            {nome}
          </option>
        ))}
      </select>
    </div>
  )
}

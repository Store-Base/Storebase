import { Building2, type LucideIcon, Store } from 'lucide-react'
import { useLocal } from '../../hooks/useLocal'
import { CLASSE_CONTROLE } from '../ui/controle'

/** No alto de todas as telas, só quando há mais de uma empresa ou mais de uma loja para escolher. */
export function TrocaDeLocal() {
  const { empresas, lojas, empresaId, lojaId, trocar } = useLocal()

  return (
    <>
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
    </>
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
    <label className="flex min-w-0 items-center gap-2">
      <Icone aria-hidden className="size-4 shrink-0 text-texto-suave max-sm:hidden" />
      <span className="sr-only">{rotulo}</span>
      <select
        className={`${CLASSE_CONTROLE} max-w-44 truncate max-sm:max-w-28`}
        value={valor}
        onChange={(evento) => aoMudar(Number(evento.target.value))}
      >
        {opcoes.map(({ id, nome }) => (
          <option key={id} value={id}>
            {nome}
          </option>
        ))}
      </select>
    </label>
  )
}

import type { CodigoTela } from '../../types'
import { GRUPOS_TELAS } from '../../utils/telas'
import { Botao, CaixaMarcar } from '../ui'

/** As telas que a pessoa pode abrir, marcadas uma a uma ou por grupo. */
export function TelasLiberadas({
  telas,
  aoMudar,
}: {
  telas: CodigoTela[]
  aoMudar: (telas: CodigoTela[]) => void
}) {
  return (
    <div className="flex flex-col gap-4">
      {GRUPOS_TELAS.map(({ titulo, telas: doGrupo }) => {
        const codigos = doGrupo.map(([codigo]) => codigo)
        const todas = codigos.every((codigo) => telas.includes(codigo))
        const semGrupo = telas.filter((codigo) => !codigos.includes(codigo))
        return (
          <fieldset key={titulo}>
            <legend className="sr-only">{titulo}</legend>
            <div className="flex items-center justify-between gap-2 border-b border-borda">
              <span aria-hidden className="text-sm font-semibold">
                {titulo}
              </span>
              <Botao
                variante="discreto"
                aria-label={`${todas ? 'Desmarcar' : 'Marcar'} todas: ${titulo}`}
                onClick={() => aoMudar(todas ? semGrupo : [...semGrupo, ...codigos])}
              >
                {todas ? 'Desmarcar todas' : 'Marcar todas'}
              </Botao>
            </div>
            <div className="grid gap-x-4 sm:grid-cols-2">
              {doGrupo.map(([codigo, nome]) => (
                <CaixaMarcar
                  key={codigo}
                  rotulo={nome}
                  checked={telas.includes(codigo)}
                  onChange={(evento) =>
                    aoMudar(
                      evento.target.checked
                        ? [...telas, codigo]
                        : telas.filter((outro) => outro !== codigo),
                    )
                  }
                />
              ))}
            </div>
          </fieldset>
        )
      })}
    </div>
  )
}

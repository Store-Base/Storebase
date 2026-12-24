import { Plus, Trash2 } from 'lucide-react'
import type { Divisao } from '../../hooks/useDivisao'
import type { FormaPagamento } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, BotaoIcone, Campo, Selecao } from '../ui'

/** As partes de uma venda paga em mais de uma forma. Só formas à vista. */
export function PagamentoDividido({
  divisao,
  formas,
  mostrarErros,
}: {
  divisao: Divisao
  formas: FormaPagamento[]
  mostrarErros: boolean
}) {
  const { partes = [], setPartes, falta, erro } = divisao
  const aVista = formas.filter(({ aPrazo, ativo }) => !aPrazo && ativo)
  const livre = aVista.find(({ codigo }) => !partes.some((parte) => parte.forma === codigo))

  function mudar(indice: number, mudanca: { forma?: string; valor?: string }) {
    setPartes(partes.map((parte, i) => (i === indice ? { ...parte, ...mudanca } : parte)))
  }

  return (
    <div className="flex flex-col gap-2">
      {partes.map((parte, i) => (
        <div key={i} className="flex items-end gap-2">
          <div className="min-w-0 flex-1">
            <Selecao
              rotulo={`Forma ${i + 1}`}
              opcoes={aVista.map(({ codigo, nome }) => ({ valor: codigo, texto: nome }))}
              value={parte.forma}
              onChange={(evento) => mudar(i, { forma: evento.target.value })}
            />
          </div>
          <div className="w-28">
            <Campo
              rotulo="Valor (R$)"
              type="number"
              min={0}
              step={0.01}
              inputMode="decimal"
              value={parte.valor}
              onChange={(evento) => mudar(i, { valor: evento.target.value })}
            />
          </div>
          {partes.length > 2 && (
            <BotaoIcone
              icone={Trash2}
              dica="Remover"
              alvo={`forma ${i + 1}`}
              onClick={() => setPartes(partes.filter((_, outro) => outro !== i))}
            />
          )}
        </div>
      ))}
      <div className="flex flex-wrap items-center gap-2">
        {livre && (
          <Botao
            variante="secundario"
            onClick={() => setPartes([...partes, { forma: livre.codigo, valor: '' }])}
          >
            <Plus aria-hidden className="size-4" /> Outra forma
          </Botao>
        )}
        {falta > 0 && (
          <Botao
            variante="discreto"
            onClick={() => {
              const ultima = partes.length - 1
              mudar(ultima, {
                valor: (Number(partes[ultima].valor) + falta).toFixed(2),
              })
            }}
          >
            Completar {formatarMoeda(falta)}
          </Botao>
        )}
      </div>
      {falta !== 0 && (
        <p role="status" className="text-sm font-medium">
          {falta > 0 ? `Faltam ${formatarMoeda(falta)}` : `Passou ${formatarMoeda(-falta)}`}
        </p>
      )}
      {mostrarErros && erro && (
        <p role="alert" className="text-sm font-medium text-erro-texto">
          {erro}
        </p>
      )}
    </div>
  )
}

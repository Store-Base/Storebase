import { ALargeSmall } from 'lucide-react'
import { useState } from 'react'
import { useTema } from '../../hooks/useTema'
import type { TamanhoLetra } from '../../utils/leitura'
import { CaixaMarcar, Modal, Selecao } from '../ui'

const TAMANHOS: { valor: TamanhoLetra; texto: string }[] = [
  { valor: 'normal', texto: 'Normal' },
  { valor: 'grande', texto: 'Grande' },
  { valor: 'maior', texto: 'Muito grande' },
]

/** Letras maiores e alto contraste, para quem enxerga menos. */
export function Leitura() {
  const { leitura, mudarLeitura } = useTema()
  const [aberta, setAberta] = useState(false)
  const rotulo = 'Letras e contraste'

  return (
    <>
      <button
        type="button"
        onClick={() => setAberta(true)}
        title={rotulo}
        aria-label={rotulo}
        className="rounded-md p-2 text-texto hover:bg-realce"
      >
        <ALargeSmall aria-hidden className="size-5" />
      </button>
      {aberta && (
        <Modal aberto titulo={rotulo} aoFechar={() => setAberta(false)} largura="pequena">
          <div className="flex flex-col gap-4">
            <Selecao
              rotulo="Tamanho das letras"
              opcoes={TAMANHOS}
              value={leitura.letra}
              onChange={(evento) =>
                mudarLeitura({ ...leitura, letra: evento.target.value as TamanhoLetra })
              }
            />
            <CaixaMarcar
              rotulo="Alto contraste"
              checked={leitura.contraste}
              onChange={(evento) =>
                mudarLeitura({ ...leitura, contraste: evento.target.checked })
              }
            />
            <p className="text-sm text-texto-suave">Vale para este navegador neste computador.</p>
          </div>
        </Modal>
      )}
    </>
  )
}

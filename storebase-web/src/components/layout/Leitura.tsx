import { ALargeSmall } from 'lucide-react'
import { useState } from 'react'
import { useIdioma } from '../../hooks/useIdioma'
import { LeituraFacil } from '../configuracoes/MinhasPreferencias'
import { Modal } from '../ui'

/** Atalho para a leitura fácil, sem sair da tela em que se está. */
export function Leitura() {
  const [aberta, setAberta] = useState(false)
  const { tForaFiscal } = useIdioma()
  const rotulo = tForaFiscal('Leitura fácil')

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
        <Modal aberto titulo="Leitura fácil" aoFechar={() => setAberta(false)} largura="pequena">
          <LeituraFacil />
          <p className="mt-4 text-sm text-texto-suave">
            {tForaFiscal('Segue o seu login em qualquer computador.')}
          </p>
        </Modal>
      )}
    </>
  )
}

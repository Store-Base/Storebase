import { X } from 'lucide-react'
import { type ReactNode, useLayoutEffect, useId, useRef } from 'react'
import { useIdioma } from '../../hooks/useIdioma'
import { trazerAvisosParaFrente } from '../../utils/avisos'

interface ModalProps {
  aberto: boolean
  titulo: string
  aoFechar: () => void
  children: ReactNode
  /** Botões de ação, alinhados à direita. */
  rodape?: ReactNode
  largura?: 'pequena' | 'media' | 'grande' | 'cheia'
}

const LARGURAS = { pequena: 'max-w-md', media: 'max-w-xl', grande: 'max-w-4xl', cheia: 'max-w-6xl' }

/** Usa o dialog do navegador, que prende o foco, fecha no Esc e devolve o foco ao sair. */
export function Modal({ aberto, titulo, aoFechar, children, rodape, largura = 'media' }: ModalProps) {
  const ref = useRef<HTMLDialogElement>(null)
  const refConteudo = useRef<HTMLDivElement>(null)
  const idTitulo = useId()
  const { t } = useIdioma()

  // Antes de sair da página, senão o close não devolve o foco.
  useLayoutEffect(() => {
    const dialog = ref.current
    if (!dialog || !aberto) return
    dialog.showModal()
    // O navegador escolheria o botão Fechar. O autoFocus do React age antes de a janela abrir.
    refConteudo.current?.querySelector<HTMLElement>('input, select, textarea')?.focus()
    trazerAvisosParaFrente()
    return () => dialog.close()
  }, [aberto])

  return (
    <dialog
      ref={ref}
      aria-labelledby={idTitulo}
      onClose={(evento) => {
        // O close de um Modal interno (Confirmacao dentro de um formulário) não é deste.
        if (evento.target === ref.current && !ref.current?.open && aberto) aoFechar()
      }}
      className={`m-auto w-[calc(100%-2rem)] ${LARGURAS[largura]} rounded-lg border border-borda bg-superficie p-0 text-texto shadow-xl backdrop:bg-black/50`}
    >
      {aberto && (
        <>
          <div className="flex items-center justify-between gap-4 border-b border-borda px-5 py-3">
            <h2 id={idTitulo} className="text-lg font-semibold">
              {t(titulo)}
            </h2>
            <button
              type="button"
              onClick={aoFechar}
              aria-label={t('Fechar')}
              className="rounded-md p-2 text-texto-suave hover:bg-realce"
            >
              <X aria-hidden className="size-5" />
            </button>
          </div>
          <div ref={refConteudo} className="px-5 py-4">
            {children}
          </div>
          {rodape && (
            <div className="flex flex-wrap justify-end gap-2 border-t border-borda bg-rebaixado px-5 py-3">
              {rodape}
            </div>
          )}
        </>
      )}
    </dialog>
  )
}

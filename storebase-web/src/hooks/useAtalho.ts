import { useEffect, useRef } from 'react'

/** Chama a ação quando a tecla é apertada em qualquer lugar da tela. Segurar a tecla não repete. */
export function useAtalho(tecla: string, acao: () => void) {
  const atual = useRef(acao)
  useEffect(() => {
    atual.current = acao
  })

  useEffect(() => {
    function aoTeclar(evento: KeyboardEvent) {
      if (evento.key !== tecla || evento.ctrlKey || evento.altKey || evento.metaKey) return
      evento.preventDefault()
      if (!evento.repeat) atual.current()
    }
    window.addEventListener('keydown', aoTeclar)
    return () => window.removeEventListener('keydown', aoTeclar)
  }, [tecla])
}

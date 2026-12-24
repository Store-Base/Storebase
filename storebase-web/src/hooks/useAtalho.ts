import { useEffect, useRef } from 'react'
import { teclaDoEvento } from '../utils/atalhos'

/**
 * Chama a ação quando a tecla, como "F2" ou "Alt+R", é apertada em qualquer lugar da tela. Segurar a tecla não
 * repete.
 */
export function useAtalho(tecla: string, acao: () => void) {
  const atual = useRef(acao)
  useEffect(() => {
    atual.current = acao
  })

  useEffect(() => {
    function aoTeclar(evento: KeyboardEvent) {
      if (!tecla || teclaDoEvento(evento) !== tecla) return
      evento.preventDefault()
      if (!evento.repeat) atual.current()
    }
    window.addEventListener('keydown', aoTeclar)
    return () => window.removeEventListener('keydown', aoTeclar)
  }, [tecla])
}

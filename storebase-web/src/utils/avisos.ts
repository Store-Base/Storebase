export const ID_AVISOS = 'avisos'

/**
 * Um dialog modal cobre a página inteira, inclusive os avisos. Reabrir a camada
 * dos avisos depois dele a coloca por cima, e o erro ao salvar continua visível.
 */
export function trazerAvisosParaFrente(): void {
  const camada = document.getElementById(ID_AVISOS)
  if (!camada) return
  if (camada.matches(':popover-open')) camada.hidePopover()
  camada.showPopover()
}

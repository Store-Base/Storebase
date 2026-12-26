import { useSearchParams } from 'react-router-dom'

/** O que a busca geral ou um alerta pediu para a tela mostrar, como ?busca=caneta. */
export function useParametro(nome: 'busca' | 'abrir' | 'cliente' | 'editar' | 'venda'): string {
  return useSearchParams()[0].get(nome) ?? ''
}

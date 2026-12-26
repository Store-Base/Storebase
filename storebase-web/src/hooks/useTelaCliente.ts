import { useEffect, useRef } from 'react'
import { CANAL_TELA_CLIENTE, PEDIR, type PedidoNaTela } from '../utils/telaCliente'
import { useRegimeCaixa } from './useRegimeCaixa'

/**
 * Espelha o pedido aberto na tela do cliente, que é outra janela do mesmo navegador. O canal é por empresa, para o
 * caixa de uma não aparecer na tela de outra.
 */
export function useTelaCliente(pedido: PedidoNaTela, empresaId: number | null | undefined) {
  const ligada = useRegimeCaixa().recursos?.telaCliente ?? false
  const texto = JSON.stringify(pedido)
  const atual = useRef(texto)
  const canal = useRef<BroadcastChannel>(null)

  useEffect(() => {
    if (!ligada || typeof BroadcastChannel === 'undefined') return
    const aberto = new BroadcastChannel(`${CANAL_TELA_CLIENTE}-${empresaId ?? 0}`)
    aberto.onmessage = ({ data }) => {
      if (data === PEDIR) aberto.postMessage(atual.current)
    }
    canal.current = aberto
    aberto.postMessage(atual.current)
    return () => {
      canal.current = null
      aberto.close()
    }
  }, [ligada, empresaId])

  useEffect(() => {
    atual.current = texto
    canal.current?.postMessage(texto)
  }, [texto])

  /** Avisa na hora: depois de registrar, a venda sai da tela do caixa antes de o efeito rodar. */
  return function concluir() {
    canal.current?.postMessage(JSON.stringify({ ...(JSON.parse(atual.current) as PedidoNaTela), concluido: true }))
  }
}

export function abrirTelaCliente() {
  window.open('/tela-cliente', 'storebase-tela-cliente', 'popup,width=900,height=700')
}

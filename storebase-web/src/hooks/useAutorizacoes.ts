import { buscarConfiguracaoAutorizacao } from '../services/autorizacoes'
import type { ConfiguracaoAutorizacao } from '../types'
import { useAuth } from './useAuth'
import { useConsulta } from './useConsulta'

/** Enquanto a configuração não chega, vale o padrão do servidor. */
const PADRAO: ConfiguracaoAutorizacao = {
  desconto: true,
  cancelarVenda: true,
  cancelarItem: false,
  descartarVenda: false,
  autorizadores: [],
}

export function useAutorizacoes() {
  const { dados } = useConsulta(buscarConfiguracaoAutorizacao)
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  return { configuracao: dados ?? PADRAO, administrador }
}

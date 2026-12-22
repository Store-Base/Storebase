import { type ReactNode, useMemo } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { listarFormasPagamento } from '../services/pagamento'
import { nomeFormaPagamento } from '../utils/pagamento'
import { FormasPagamentoContext } from './FormasPagamentoContext'

/** Nomes das formas de pagamento para todas as telas. Só dentro da área com login. */
export function FormasPagamentoProvider({ children }: { children: ReactNode }) {
  const { dados, recarregar } = useConsulta(listarFormasPagamento)
  const valor = useMemo(
    () => ({
      formas: dados ?? [],
      nomeForma: (codigo: string | null) => nomeFormaPagamento(codigo, dados ?? []),
      recarregar,
    }),
    [dados, recarregar],
  )
  return <FormasPagamentoContext value={valor}>{children}</FormasPagamentoContext>
}

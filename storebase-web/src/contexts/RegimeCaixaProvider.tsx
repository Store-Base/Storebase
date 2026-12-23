import { type ReactNode, useMemo } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { buscarConfiguracaoVenda } from '../services/configuracaoVenda'
import { RegimeCaixaContext } from './RegimeCaixaContext'

/** Diz ao menu e às rotas se a loja trabalha com caixa. Só dentro da área com login. */
export function RegimeCaixaProvider({ children }: { children: ReactNode }) {
  const { dados, carregando, recarregar } = useConsulta(buscarConfiguracaoVenda)
  const regimeCaixa = dados?.regimeCaixa ?? false
  const valor = useMemo(
    () => ({ regimeCaixa, carregando, recarregar }),
    [regimeCaixa, carregando, recarregar],
  )
  return <RegimeCaixaContext value={valor}>{children}</RegimeCaixaContext>
}

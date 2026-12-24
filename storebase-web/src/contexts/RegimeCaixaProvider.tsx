import { type ReactNode, useMemo } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { buscarConfiguracaoVenda } from '../services/configuracaoVenda'
import { RegimeCaixaContext } from './RegimeCaixaContext'

/** Diz ao menu e às rotas o que está ligado em Configurações: caixa e transferência. Só dentro da área com login. */
export function RegimeCaixaProvider({ children }: { children: ReactNode }) {
  const { dados, carregando, recarregar } = useConsulta(buscarConfiguracaoVenda)
  const regimeCaixa = dados?.regimeCaixa ?? false
  const transferenciaEmpresas = dados?.transferenciaEmpresas ?? false
  const valor = useMemo(
    () => ({ regimeCaixa, transferenciaEmpresas, carregando, recarregar }),
    [regimeCaixa, transferenciaEmpresas, carregando, recarregar],
  )
  return <RegimeCaixaContext value={valor}>{children}</RegimeCaixaContext>
}

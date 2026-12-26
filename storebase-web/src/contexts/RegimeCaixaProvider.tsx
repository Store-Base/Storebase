import { type ReactNode, useCallback, useMemo } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { buscarConfiguracaoVenda } from '../services/configuracaoVenda'
import { buscarRecursos } from '../services/recursos'
import { RegimeCaixaContext } from './RegimeCaixaContext'

/** Diz ao menu e às rotas o que está ligado em Configurações. Só dentro da área com login. */
export function RegimeCaixaProvider({ children }: { children: ReactNode }) {
  const consultar = useCallback(() => Promise.all([buscarConfiguracaoVenda(), buscarRecursos()]), [])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [configuracao, recursos] = dados ?? []
  const regimeCaixa = configuracao?.regimeCaixa ?? false
  const transferenciaEmpresas = configuracao?.transferenciaEmpresas ?? false
  const valor = useMemo(
    () => ({ regimeCaixa, transferenciaEmpresas, recursos, carregando, recarregar }),
    [regimeCaixa, transferenciaEmpresas, recursos, carregando, recarregar],
  )
  return <RegimeCaixaContext value={valor}>{children}</RegimeCaixaContext>
}

import { type ReactNode, useEffect, useMemo } from 'react'
import { Carregando } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarMinhasEmpresas } from '../services/empresas'
import { gravarSelecao, lerSelecao, SELECAO_PADRAO } from '../utils/selecao'
import { LocalContext } from './LocalContext'

function trocar(empresaId: number, destino = '/dashboard') {
  gravarSelecao({ empresaId })
  window.location.assign(destino)
}

/**
 * Em que empresa se está trabalhando. Só dentro da área com login, e antes de tudo o que consulta os dados: uma
 * escolha que deixou de valer é corrigida antes de as telas abrirem.
 */
export function LocalProvider({ children }: { children: ReactNode }) {
  const empresas = useConsulta(listarMinhasEmpresas)
  const escolhida = lerSelecao()?.empresaId
  // Sem escolha, o servidor usa a primeira empresa da pessoa.
  const empresaId = escolhida ?? empresas.dados?.[0]?.id ?? SELECAO_PADRAO.empresaId
  const empresaInvalida =
    escolhida !== undefined &&
    !!empresas.dados?.length &&
    !empresas.dados.some(({ id }) => id === escolhida)

  useEffect(() => {
    if (empresaInvalida) {
      gravarSelecao({ empresaId: empresas.dados![0].id })
      window.location.reload()
    }
  }, [empresaInvalida, empresas.dados])

  const { recarregar } = empresas
  const valor = useMemo(
    () => ({ empresas: empresas.dados ?? [], empresaId, trocar, recarregar }),
    [empresas.dados, empresaId, recarregar],
  )

  if (empresas.carregando || empresaInvalida) {
    return <Carregando />
  }
  return <LocalContext value={valor}>{children}</LocalContext>
}

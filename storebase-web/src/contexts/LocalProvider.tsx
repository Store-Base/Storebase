import { type ReactNode, useCallback, useEffect, useMemo } from 'react'
import { Carregando } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarLojasAtivas, listarMinhasEmpresas } from '../services/empresas'
import { gravarSelecao, lerSelecao, SELECAO_PADRAO } from '../utils/selecao'
import { LocalContext } from './LocalContext'

function trocar(empresaId: number, lojaId: number) {
  gravarSelecao({ empresaId, lojaId })
  window.location.assign('/dashboard')
}

/**
 * Em que empresa e loja se está trabalhando. Só dentro da área com login, e antes de tudo o que consulta os dados:
 * uma escolha que deixou de valer é corrigida antes de as telas abrirem.
 */
export function LocalProvider({ children }: { children: ReactNode }) {
  const empresas = useConsulta(listarMinhasEmpresas)
  const selecao = lerSelecao()
  const escolhida = selecao?.empresaId
  // Sem escolha, o servidor usa a primeira empresa da pessoa.
  const empresaId = escolhida ?? empresas.dados?.[0]?.id ?? SELECAO_PADRAO.empresaId
  const empresaInvalida =
    escolhida !== undefined &&
    !!empresas.dados?.length &&
    !empresas.dados.some(({ id }) => id === escolhida)

  const lojas = useConsulta(listarLojasAtivas)
  const lojaId = selecao?.lojaId ?? SELECAO_PADRAO.lojaId
  const lojaInvalida = !!lojas.dados?.length && !lojas.dados.some(({ id }) => id === lojaId)

  useEffect(() => {
    if (empresaInvalida) {
      gravarSelecao({ empresaId: empresas.dados![0].id, lojaId: SELECAO_PADRAO.lojaId })
      window.location.reload()
    } else if (lojaInvalida) {
      gravarSelecao({ empresaId, lojaId: SELECAO_PADRAO.lojaId })
      window.location.reload()
    }
  }, [empresaInvalida, lojaInvalida, empresaId, empresas.dados])

  const { recarregar: recarregarEmpresas } = empresas
  const { recarregar: recarregarLojas } = lojas
  const recarregar = useCallback(() => {
    recarregarEmpresas()
    recarregarLojas()
  }, [recarregarEmpresas, recarregarLojas])

  const valor = useMemo(
    () => ({
      empresas: empresas.dados ?? [],
      lojas: lojas.dados ?? [],
      empresaId,
      lojaId,
      trocar,
      recarregar,
    }),
    [empresas.dados, lojas.dados, empresaId, lojaId, recarregar],
  )

  // Com a empresa errada, a lista de lojas falha: espera a troca em vez de abrir as telas.
  if (empresas.carregando || empresaInvalida || lojas.carregando || lojaInvalida) {
    return <Carregando />
  }
  return <LocalContext value={valor}>{children}</LocalContext>
}

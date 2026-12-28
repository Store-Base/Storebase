import { podeAbrir, TELAS } from '../routes/telas'
import { useAuth } from './useAuth'
import { useLocal } from './useLocal'
import { useRegimeCaixa } from './useRegimeCaixa'

/** Telas que a pessoa pode abrir agora. */
export function useAcesso() {
  const { sessao } = useAuth()
  const { regimeCaixa, transferenciaEmpresas, recursos, carregando } = useRegimeCaixa()
  const { empresas, empresaId } = useLocal()
  const modulos = empresas.find(({ id }) => id === empresaId)?.modulos
  const ligado = { regimeCaixa, transferenciaEmpresas, recursos, modulos }
  const telas = sessao ? TELAS.filter((tela) => podeAbrir(tela, sessao, ligado)) : []
  return {
    telas,
    /** Os módulos ligados na empresa em uso. */
    modulos,
    pode: (caminho: string) => telas.some((tela) => tela.caminho === caminho),
    /** Até a configuração chegar, as telas de caixa e de transferência ainda não aparecem. */
    carregandoRegime: carregando,
  }
}

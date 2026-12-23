import { podeAbrir, TELAS } from '../routes/telas'
import { useAuth } from './useAuth'
import { useRegimeCaixa } from './useRegimeCaixa'

/** Telas que a pessoa pode abrir agora. */
export function useAcesso() {
  const { sessao } = useAuth()
  const { regimeCaixa, carregando } = useRegimeCaixa()
  const telas = sessao ? TELAS.filter((tela) => podeAbrir(tela, sessao, regimeCaixa)) : []
  return {
    telas,
    pode: (caminho: string) => telas.some((tela) => tela.caminho === caminho),
    /** Até a configuração chegar, as telas de caixa ainda não aparecem. */
    carregandoRegime: carregando,
  }
}

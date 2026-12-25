import { Sparkles, TriangleAlert } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarSaude, buscarVersaoVista } from '../../services/v45'
import { NOVIDADES } from '../../utils/novidades'

const AVISO = 'flex items-center gap-3 rounded-md px-3 py-2 text-sm font-medium hover:underline'

/** Versão nova ainda não vista e, para quem tem a tela, problema na saúde do sistema. */
export function AvisosDoSistema() {
  const { pode } = useAcesso()
  return (
    <>
      <NovidadeNaoVista />
      {pode('/saude') && <ProblemaDeSaude />}
    </>
  )
}

function NovidadeNaoVista() {
  const { dados, carregando, falhou } = useConsulta(buscarVersaoVista)
  if (carregando || falhou || dados === NOVIDADES[0].versao) return null
  return (
    <Link to="/novidades" className={`${AVISO} bg-rebaixado`}>
      <Sparkles aria-hidden className="size-5 shrink-0" />
      O sistema foi atualizado para a versão {NOVIDADES[0].versao}. Veja o que mudou.
    </Link>
  )
}

function ProblemaDeSaude() {
  const { dados } = useConsulta(buscarSaude)
  if (!dados || dados.geral === 'VERDE') return null
  const nomes = dados.itens.filter(({ sinal }) => sinal !== 'VERDE').map(({ nome }) => nome)
  return (
    <Link
      to="/saude"
      className={`${AVISO} ${dados.geral === 'VERMELHO' ? 'bg-erro-fundo text-erro-texto' : 'bg-aviso-fundo text-aviso-texto'}`}
    >
      <TriangleAlert aria-hidden className="size-5 shrink-0" />
      Saúde do sistema: confira {nomes.join(', ')}.
    </Link>
  )
}

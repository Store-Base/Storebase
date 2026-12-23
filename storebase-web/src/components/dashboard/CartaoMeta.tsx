import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarMetas, buscarMinhaMeta } from '../../services/metas'
import type { AndamentoMeta } from '../../types'
import { dataIso, nomeMes } from '../../utils/datas'
import { formatarMoeda } from '../../utils/formatadores'
import { ProgressoMeta } from '../metas/ProgressoMeta'
import { Cartao } from '../ui'

const consultarLoja = async () => {
  const { mes, loja } = await buscarMetas(dataIso(new Date()).slice(0, 7))
  return { mes, ...loja }
}

/** A meta da loja, para o administrador, ou só a da própria pessoa. Sem meta no mês, não aparece. */
export function CartaoMeta({ daLoja = false }: { daLoja?: boolean }) {
  const { pode } = useAcesso()
  const { dados } = useConsulta<AndamentoMeta & { mes: string }>(
    daLoja ? consultarLoja : buscarMinhaMeta,
  )
  if (!dados || dados.valor === null) return null
  const titulo = `${daLoja ? 'Meta da loja' : 'Minha meta'} em ${nomeMes(dados.mes)}`
  return (
    <Cartao
      titulo={titulo}
      acoes={
        pode('/metas') && (
          <Link to="/metas" className="text-sm font-medium text-destaque hover:underline">
            Ver metas
          </Link>
        )
      }
    >
      <p className="mb-2">
        <span className="text-2xl font-bold">{formatarMoeda(dados.vendido)}</span>{' '}
        <span className="text-texto-suave">de {formatarMoeda(dados.valor)}</span>
      </p>
      <ProgressoMeta nome={titulo} valor={dados.valor} vendido={dados.vendido} />
    </Cartao>
  )
}

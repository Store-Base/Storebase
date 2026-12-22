import { TriangleAlert } from 'lucide-react'
import type { useSimulacaoTributos } from '../../hooks/useSimulacaoTributos'
import { textoLegado } from '../../utils/fiscal'
import { Cartao, Vazio } from '../ui'
import { TabelaTributos, TotaisTributos } from './TabelaTributos'

export function ResumoTributos({
  simulacao,
  calculando,
  falhou,
}: ReturnType<typeof useSimulacaoTributos>) {
  const totais = simulacao?.totais

  return (
    <Cartao
      titulo="Tributos da venda"
      acoes={
        <span role="status" className="text-sm text-texto-suave">
          {calculando ? 'Calculando...' : 'Simulação'}
        </span>
      }
    >
      {!simulacao || !totais ? (
        <Vazio
          titulo={falhou ? 'Não foi possível calcular os tributos' : 'Nenhum tributo calculado'}
          descricao={
            falhou ? 'A venda pode ser finalizada assim mesmo.' : 'Adicione um produto para simular.'
          }
        />
      ) : (
        <div className={`flex flex-col gap-4 ${calculando ? 'opacity-60' : ''}`}>
          {simulacao.avisos.length > 0 && (
            <div className="flex gap-3 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
              <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
              <ul className="flex flex-col gap-1">
                {simulacao.avisos.map((aviso) => (
                  <li key={aviso}>{aviso}</li>
                ))}
              </ul>
            </div>
          )}
          <TabelaTributos itens={simulacao.itens} />
          <TotaisTributos
            totais={totais}
            nomeProdutos="Produtos, com desconto"
            nomeTotal="Total com tributos"
            valorTotal={totais.totalComReforma}
          />
          <p className="text-sm text-texto-suave">
            {textoLegado(totais)}
            Os tributos não mudam o total cobrado. Ao finalizar, eles ficam gravados na venda.
          </p>
        </div>
      )}
    </Cartao>
  )
}

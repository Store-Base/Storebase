import { TriangleAlert } from 'lucide-react'
import type { ItemCarrinho, useCarrinho } from '../../hooks/useCarrinho'
import type { ImpostosVenda } from '../../hooks/useImpostosVenda'
import { textoForaDoTotal } from '../../utils/fiscal'
import { Botao, Cartao, Vazio } from '../ui'
import { CodigosItens } from './CodigosItens'
import { TabelaTributos, TotaisTributos } from './TabelaTributos'

interface ImpostosDaVendaProps {
  impostos: ImpostosVenda
  itens: ItemCarrinho[]
  aoMudar: ReturnType<typeof useCarrinho>['mudarItem']
}

/** CFOP e CST de cada item e os impostos separados pelo que entra no total. */
export function ImpostosDaVenda({ impostos, itens, aoMudar }: ImpostosDaVendaProps) {
  const { simulacao, codigos, calculando, falhou, recalcular } = impostos
  // Loja sem os dados fiscais e com o cálculo desligado: não há o que mostrar.
  if (itens.length === 0 || (simulacao && !simulacao.reformaAtiva && !codigos?.disponivel)) {
    return null
  }

  return (
    <Cartao
      titulo="Impostos da venda"
      acoes={
        <span role="status" className="text-sm text-texto-suave">
          {calculando && 'Calculando...'}
        </span>
      }
    >
      {falhou ? (
        <Vazio
          titulo="Não foi possível calcular os impostos"
          descricao="Sem eles, a venda não pode ser finalizada."
          acao={
            <Botao variante="secundario" onClick={recalcular}>
              Tentar novamente
            </Botao>
          }
        />
      ) : (
        <div className="flex flex-col gap-4">
          {codigos?.disponivel && (
            <CodigosItens itens={itens} codigos={codigos} aoMudar={aoMudar} />
          )}
          {simulacao && simulacao.avisos.length > 0 && (
            <div className="flex gap-3 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
              <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
              <ul className="flex flex-col gap-1">
                {simulacao.avisos.map((aviso) => (
                  <li key={aviso}>{aviso}</li>
                ))}
              </ul>
            </div>
          )}
          {simulacao?.totais && (
            <div className={`flex flex-col gap-4 ${calculando ? 'opacity-60' : ''}`}>
              <TabelaTributos itens={simulacao.itens} />
              <TotaisTributos itens={simulacao.itens} />
              <p className="text-sm text-texto-suave">
                {textoForaDoTotal(simulacao.inicioCobranca)}
              </p>
            </div>
          )}
          {simulacao && !simulacao.reformaAtiva && (
            <p className="text-sm text-texto-suave">
              O cálculo dos impostos está desligado em Configurações. Só os códigos são gravados.
            </p>
          )}
        </div>
      )}
    </Cartao>
  )
}

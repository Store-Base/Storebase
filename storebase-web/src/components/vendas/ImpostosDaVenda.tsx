import type { ItemCarrinho, useCarrinho } from '../../hooks/useCarrinho'
import type { ImpostosVenda } from '../../hooks/useImpostosVenda'
import { Botao, Cartao, Vazio } from '../ui'
import { CodigosItens } from './CodigosItens'
import { DetalheImpostos } from './DetalheImpostos'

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
      titulo="Impostos do pedido de venda"
      acoes={
        <span role="status" className="text-sm text-texto-suave">
          {calculando && 'Calculando...'}
        </span>
      }
    >
      {falhou ? (
        <Vazio
          titulo="Não foi possível calcular os impostos"
          descricao="Sem eles, o pedido de venda não pode ser finalizado."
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
          {simulacao && <DetalheImpostos simulacao={simulacao} calculando={calculando} />}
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

import type { ItemCarrinho, useCarrinho } from '../../hooks/useCarrinho'
import type { CodigosVenda } from '../../types'
import { Selecao } from '../ui'

interface CodigosItensProps {
  itens: ItemCarrinho[]
  codigos: CodigosVenda
  aoMudar: ReturnType<typeof useCarrinho>['mudarItem']
}

/** Troca o CFOP e o CST de cada item só nesta venda. O cadastro do produto não muda. */
export function CodigosItens({ itens, codigos, aoMudar }: CodigosItensProps) {
  const nomeCst = codigos.usaCsosn ? 'CSOSN' : 'CST'
  return (
    <>
      <p className="mb-2 text-sm text-texto-suave">
        CFOP é o tipo da operação (5 dentro do estado, 6 para fora). {nomeCst} diz como o ICMS do item é tratado.
      </p>
      <ul className="flex flex-col divide-y divide-borda">
        {itens.map(({ produtoId, nome, cfop, cst }) => {
          // Produto recém-adicionado ainda não tem resposta.
          const conferido = codigos.itens.find((item) => item.produtoId === produtoId)
          const cfopEmUso = cfop || conferido?.cfop
          const permitidos = codigos.cfops.find(({ codigo }) => codigo === cfopEmUso)?.csts ?? []
          const opcoesCfop = codigos.cfops.map(({ codigo, descricao }) => ({
            valor: codigo,
            texto: `${codigo} - ${descricao}`,
          }))
          const opcoesCst = codigos.csts
            .filter(({ codigo }) => permitidos.includes(codigo))
            .map(({ codigo, descricao }) => ({ valor: codigo, texto: `${codigo} - ${descricao}` }))
          return (
            <li key={produtoId} className="py-3 first:pt-0 last:pb-0">
              <p className="mb-2 text-sm font-medium">{nome}</p>
              <div className="grid gap-3 sm:grid-cols-2">
                <Selecao
                  rotulo="CFOP"
                  aria-label={`CFOP: ${nome}`}
                  textoVazio={`Automático${!cfop && conferido ? `: ${conferido.cfop}` : ''}`}
                  opcoes={manterEscolhido(opcoesCfop, cfop, 'não serve neste pedido de venda')}
                  value={cfop}
                  onChange={(evento) => aoMudar(produtoId, { cfop: evento.target.value })}
                />
                <Selecao
                  rotulo={nomeCst}
                  aria-label={`${nomeCst}: ${nome}`}
                  textoVazio={`Automático${!cst && conferido ? `: ${conferido.cst}` : ''}`}
                  opcoes={manterEscolhido(opcoesCst, cst, 'não combina com o CFOP')}
                  value={cst}
                  onChange={(evento) => aoMudar(produtoId, { cst: evento.target.value })}
                />
              </div>
              {conferido?.erro && (
                <p role="alert" className="mt-2 text-sm font-medium text-erro-texto">
                  {conferido.erro}
                </p>
              )}
            </li>
          )
        })}
      </ul>
    </>
  )
}

/** O código escolhido antes continua na lista, para a pessoa ver o que precisa trocar. */
function manterEscolhido(
  opcoes: { valor: string; texto: string }[],
  escolhido: string,
  motivo: string,
) {
  if (!escolhido || opcoes.some(({ valor }) => valor === escolhido)) return opcoes
  return [{ valor: escolhido, texto: `${escolhido} (${motivo})` }, ...opcoes]
}

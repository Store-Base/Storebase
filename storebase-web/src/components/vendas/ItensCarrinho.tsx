import { Minus, Plus, Trash2 } from 'lucide-react'
import { useId, useState } from 'react'
import {
  type ItemCarrinho,
  passaDoEstoque,
  totalNoCarrinho,
  type useCarrinho,
} from '../../hooks/useCarrinho'
import { erroDescontoItem, type RegrasVenda } from '../../utils/desconto'
import { formatarMoeda } from '../../utils/formatadores'
import { DicaConversao } from '../produtos/DicaConversao'
import { BotaoIcone, type Coluna, Tabela, Vazio } from '../ui'
import { CLASSE_CONTROLE } from '../ui/controle'
import { CampoDesconto } from './CampoDesconto'
import { valorVezes, arredondarQuantidade, formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

interface ItensCarrinhoProps {
  itens: ItemCarrinho[]
  regras: RegrasVenda
  aoMudar: ReturnType<typeof useCarrinho>['mudarItem']
  aoRemover: (produtoId: number) => void
  /** Na venda. O orçamento pode passar do estoque. */
  avisarEstoque?: boolean
}

export function ItensCarrinho({
  itens,
  regras,
  aoMudar,
  aoRemover,
  avisarEstoque = false,
}: ItensCarrinhoProps) {
  const idBase = useId()
  const { descontoPorItem, limites } = regras
  const colunas: Coluna<ItemCarrinho>[] = [
    {
      titulo: 'Produto',
      celula: (item) => (
        <>
          <span className="font-medium">{item.nome}</span>
          {/* O campo de desconto toma o lugar da coluna de preço. */}
          {descontoPorItem && (
            <span className="block text-xs text-texto-suave tabular-nums">
              {formatarMoeda(item.precoUnitario)} por unidade
            </span>
          )}
          <DicaConversao
            produtoId={item.produtoId}
            aoSomar={(unidades) =>
              aoMudar(item.produtoId, {
                // O item recém-adicionado, com 1, passa a ser a caixa.
                quantidade: item.quantidade === 1 ? unidades : item.quantidade + unidades,
              })
            }
          />
          {avisarEstoque && passaDoEstoque(item) && (
            <span role="alert" className="block text-xs font-semibold text-erro-texto">
              Estoque insuficiente: {formatarQuantidade(item.estoque ?? 0)} {item.estoque === 1 ? 'disponível' : 'disponíveis'}
            </span>
          )}
        </>
      ),
    },
    ...(descontoPorItem
      ? []
      : [
          {
            titulo: 'Preço',
            numerica: true,
            celula: (item: ItemCarrinho) => formatarMoeda(item.precoUnitario),
          },
        ]),
    {
      titulo: 'Quantidade',
      celula: (item) => (
        <div className="flex items-center gap-1">
          <BotaoIcone
            icone={Minus}
            dica="Diminuir"
            alvo={item.nome}
            disabled={item.quantidade <= 1}
            onClick={() => aoMudar(item.produtoId, { quantidade: arredondarQuantidade(item.quantidade - 1) })}
          />
          <CampoQuantidade
            item={item}
            aoMudar={(quantidade) => aoMudar(item.produtoId, { quantidade })}
          />
          <BotaoIcone
            icone={Plus}
            dica="Aumentar"
            alvo={item.nome}
            onClick={() => aoMudar(item.produtoId, { quantidade: arredondarQuantidade(item.quantidade + 1) })}
          />
        </div>
      ),
    },
    ...(descontoPorItem
      ? [
          {
            titulo: 'Desconto por unidade',
            celula: (item: ItemCarrinho) => (
              <div className="flex w-28 flex-col gap-1">
                <CampoDesconto
                  id={`${idBase}-desconto-${item.produtoId}`}
                  nome={`Desconto por unidade: ${item.nome}`}
                  valor={item.desconto}
                  emPercentual={item.descontoEmPercentual}
                  erro={erroDescontoItem(item, limites)}
                  aoMudar={(desconto) => aoMudar(item.produtoId, { desconto })}
                  aoMudarEmPercentual={(descontoEmPercentual) =>
                    aoMudar(item.produtoId, { descontoEmPercentual, desconto: '' })
                  }
                />
              </div>
            ),
          },
        ]
      : []),
    {
      titulo: 'Total',
      numerica: true,
      celula: (item) =>
        formatarMoeda(
          descontoPorItem ? totalNoCarrinho(item) : valorVezes(item.precoUnitario, item.quantidade),
        ),
    },
    {
      titulo: 'Ações',
      celula: (item) => (
        <BotaoIcone
          icone={Trash2}
          dica="Remover"
          alvo={item.nome}
          onClick={() => aoRemover(item.produtoId)}
        />
      ),
    },
  ]

  return (
    <Tabela
      legenda="Itens"
      colunas={colunas}
      linhas={itens}
      chave={(item) => item.produtoId}
      vazio={<Vazio titulo="Nenhum item" descricao="Busque um produto para começar." />}
    />
  )
}

function CampoQuantidade({
  item,
  aoMudar,
}: {
  item: ItemCarrinho
  aoMudar: (quantidade: number) => void
}) {
  /** Só durante a digitação, para o campo poder ficar vazio. */
  const [rascunho, setRascunho] = useState<string>()

  return (
    <input
      type="text"
      inputMode="decimal"
      aria-label={`Quantidade: ${item.nome}`}
      // Em style porque a classe do controle já define a largura.
      style={{ width: '4.5rem' }}
      className={`${CLASSE_CONTROLE} text-right tabular-nums`}
      value={rascunho ?? formatarQuantidade(item.quantidade)}
      onChange={(evento) => {
        setRascunho(evento.target.value)
        const quantidade = lerQuantidade(evento.target.value)
        if (quantidade > 0) aoMudar(quantidade)
      }}
      onBlur={() => setRascunho(undefined)}
      onKeyDown={(evento) => {
        // Dentro de um formulário, o Enter não pode enviar.
        if (evento.key === 'Enter') evento.preventDefault()
      }}
    />
  )
}

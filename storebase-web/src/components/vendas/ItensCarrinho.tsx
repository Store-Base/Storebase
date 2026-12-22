import { Minus, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { type ItemCarrinho, passaDoEstoque } from '../../hooks/useCarrinho'
import { formatarMoeda } from '../../utils/formatadores'
import { somarItens } from '../../utils/pagamento'
import { BotaoIcone, type Coluna, Tabela, Vazio } from '../ui'
import { CLASSE_CONTROLE } from '../ui/controle'

interface ItensCarrinhoProps {
  itens: ItemCarrinho[]
  aoMudarQuantidade: (produtoId: number, quantidade: number) => void
  aoRemover: (produtoId: number) => void
  /** Na venda. O orçamento pode passar do estoque. */
  avisarEstoque?: boolean
}

export function ItensCarrinho({
  itens,
  aoMudarQuantidade,
  aoRemover,
  avisarEstoque = false,
}: ItensCarrinhoProps) {
  const colunas: Coluna<ItemCarrinho>[] = [
    {
      titulo: 'Produto',
      celula: (item) => (
        <>
          <span className="font-medium">{item.nome}</span>
          {avisarEstoque && passaDoEstoque(item) && (
            <span role="alert" className="block text-xs font-semibold text-erro-texto">
              Estoque insuficiente: {item.estoque} {item.estoque === 1 ? 'disponível' : 'disponíveis'}
            </span>
          )}
        </>
      ),
    },
    { titulo: 'Preço', numerica: true, celula: (item) => formatarMoeda(item.precoUnitario) },
    {
      titulo: 'Quantidade',
      celula: (item) => (
        <div className="flex items-center gap-1">
          <BotaoIcone
            icone={Minus}
            dica="Diminuir"
            alvo={item.nome}
            disabled={item.quantidade === 1}
            onClick={() => aoMudarQuantidade(item.produtoId, item.quantidade - 1)}
          />
          <CampoQuantidade
            item={item}
            aoMudar={(quantidade) => aoMudarQuantidade(item.produtoId, quantidade)}
          />
          <BotaoIcone
            icone={Plus}
            dica="Aumentar"
            alvo={item.nome}
            onClick={() => aoMudarQuantidade(item.produtoId, item.quantidade + 1)}
          />
        </div>
      ),
    },
    { titulo: 'Total', numerica: true, celula: (item) => formatarMoeda(somarItens([item])) },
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
      type="number"
      min={1}
      step={1}
      inputMode="numeric"
      aria-label={`Quantidade: ${item.nome}`}
      // Em style porque a classe do controle já define a largura.
      style={{ width: '5rem' }}
      className={`${CLASSE_CONTROLE} text-right tabular-nums`}
      value={rascunho ?? item.quantidade}
      onChange={(evento) => {
        setRascunho(evento.target.value)
        const quantidade = Number(evento.target.value)
        if (Number.isInteger(quantidade) && quantidade >= 1) aoMudar(quantidade)
      }}
      onBlur={() => setRascunho(undefined)}
      onKeyDown={(evento) => {
        // Dentro de um formulário, o Enter não pode enviar.
        if (evento.key === 'Enter') evento.preventDefault()
      }}
    />
  )
}

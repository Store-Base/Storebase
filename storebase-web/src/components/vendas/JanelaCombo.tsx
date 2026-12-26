import { useState } from 'react'
import type { ItemCarrinho } from '../../hooks/useCarrinho'
import { dividirCombo } from '../../utils/combo'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Modal } from '../ui'
import { valorVezes, formatarQuantidade } from '../../utils/quantidade'

export interface ComboEscolhido {
  linhas: { produtoId: number; descontoUnitario: number }[]
  descontoExato: number
}

/** Junta itens do carrinho num preço só. O limite de desconto e a senha do gerente continuam valendo. */
export function JanelaCombo({
  porItem,
  itens,
  aoAplicar,
  aoFechar,
}: {
  porItem: boolean
  itens: ItemCarrinho[]
  aoAplicar: (combo: ComboEscolhido) => void
  aoFechar: () => void
}) {
  const [marcados, setMarcados] = useState(itens.map((i) => i.produtoId))
  const [preco, setPreco] = useState('')
  const escolhidos = itens.filter((i) => marcados.includes(i.produtoId))
  const cheio = escolhidos.reduce((soma, i) => soma + valorVezes(i.precoUnitario, i.quantidade), 0)
  const combo = dividirCombo(escolhidos, Number(preco.replace(',', '.')))

  return (
    <Modal
      aberto
      titulo="Combo na hora"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao disabled={!combo || !preco} onClick={() => combo && aoAplicar(combo)}>
            Aplicar
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-3">
        {itens.map((item) => (
          <CaixaMarcar
            key={item.produtoId}
            rotulo={`${formatarQuantidade(item.quantidade)}x ${item.nome}`}
            dica={formatarMoeda(valorVezes(item.precoUnitario, item.quantidade))}
            checked={marcados.includes(item.produtoId)}
            onChange={(e) =>
              setMarcados((a) =>
                e.target.checked ? [...a, item.produtoId] : a.filter((id) => id !== item.produtoId),
              )
            }
          />
        ))}
        <p className="text-sm">
          Os marcados somam <strong>{formatarMoeda(cheio)}</strong>.
        </p>
        <Campo rotulo="Preço do combo (R$)" inputMode="decimal" value={preco} onChange={(e) => setPreco(e.target.value)} />
        {preco && (
          <p role="status" className="text-sm">
            {combo
              ? porItem
                ? `Fica ${formatarMoeda(combo.final)}, com ${formatarMoeda(combo.desconto)} de desconto.`
                : `Fica ${formatarMoeda(cheio - combo.descontoExato)}, com ${formatarMoeda(combo.descontoExato)} de desconto no total.`
              : 'O preço do combo precisa ser menor que a soma.'}
          </p>
        )}
      </div>
    </Modal>
  )
}

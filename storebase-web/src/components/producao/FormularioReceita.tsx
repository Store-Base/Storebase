import { Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { salvarReceita } from '../../services/v45'
import type { Receita } from '../../types/v45'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { AreaTexto, Botao, BotaoIcone, Campo, Modal } from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

export function FormularioReceita({
  receita,
  aoFechar,
  aoSalvar,
}: {
  receita: Receita | null
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [produto, setProduto] = useState(receita && { id: receita.produtoId, nome: receita.produto })
  const [rendimento, setRendimento] = useState(String(receita?.rendimento ?? 1))
  const [perda, setPerda] = useState(String(receita?.perdaPercentual ?? 0))
  const [outros, setOutros] = useState(String(receita?.outrosCustos ?? 0))
  const [observacao, setObservacao] = useState(receita?.observacao ?? '')
  const [itens, setItens] = useState(
    () => receita?.itens.map(({ produtoId, nome, quantidade }) => ({ produtoId, nome, quantidade: formatarQuantidade(quantidade) })) ?? [],
  )
  const [salvando, setSalvando] = useState(false)

  async function salvar() {
    if (!produto) return void toast.error('Escolha o produto que a receita faz.')
    setSalvando(true)
    try {
      await salvarReceita(receita?.id ?? null, {
        produtoId: produto.id,
        rendimento: Number(rendimento),
        perdaPercentual: Number(perda),
        outrosCustos: Number(outros),
        observacao: observacao.trim() || null,
        itens: itens.map(({ produtoId, quantidade }) => ({ produtoId, quantidade: lerQuantidade(quantidade) })),
      })
      toast.success('Receita salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={receita ? `Receita de ${receita.produto}` : 'Nova receita'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao carregando={salvando} onClick={() => void salvar()}>
            Salvar receita
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        {produto ? (
          <p className="flex flex-wrap items-center gap-2 text-sm">
            Faz: <strong>{produto.nome}</strong>
            <Botao variante="discreto" onClick={() => setProduto(null)}>
              Trocar produto
            </Botao>
          </p>
        ) : (
          <div>
            <p className="mb-1 text-sm font-medium">Produto que a receita faz</p>
            <BuscaProduto aoEscolher={({ id, nome }) => setProduto({ id, nome })} />
          </div>
        )}
        <div className="grid items-start gap-3 sm:grid-cols-3">
          <Campo rotulo="Unidades por lote" type="text" inputMode="decimal" value={rendimento} onChange={(e) => setRendimento(e.target.value)} />
          <Campo rotulo="Perda (%)" type="number" min={0} max={99} step="0.01" value={perda} onChange={(e) => setPerda(e.target.value)} />
          <Campo
            rotulo="Outros custos por lote (R$)"
            type="number"
            min={0}
            step="0.01"
            dica="Gás, energia, mão de obra. Se já lança como conta a pagar, o DRE conta duas vezes."
            value={outros}
            onChange={(e) => setOutros(e.target.value)}
          />
        </div>
        <div>
          <p className="mb-1 text-sm font-medium">Matérias-primas de um lote</p>
          <BuscaProduto
            aoEscolher={({ id, nome }) => {
              if (!itens.some((item) => item.produtoId === id)) {
                setItens((atuais) => [...atuais, { produtoId: id, nome, quantidade: '1' }])
              }
            }}
          />
          <ul className="mt-3 flex flex-col gap-2">
            {itens.map((item, i) => (
              <li key={item.produtoId} className="flex flex-wrap items-end gap-3 rounded-md border border-borda p-3">
                <p className="min-w-40 flex-1 pb-2 font-medium">{item.nome}</p>
                <div className="w-32">
                  <Campo
                    rotulo="Quantidade"
                    type="text" inputMode="decimal"
                    value={item.quantidade}
                    onChange={(e) => setItens(itens.with(i, { ...item, quantidade: e.target.value }))}
                  />
                </div>
                <BotaoIcone icone={Trash2} dica="Remover" alvo={item.nome} onClick={() => setItens(itens.toSpliced(i, 1))} />
              </li>
            ))}
          </ul>
        </div>
        <AreaTexto rotulo="Observação" maxLength={500} value={observacao} onChange={(e) => setObservacao(e.target.value)} />
      </div>
    </Modal>
  )
}

import { Trash2 } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { emitirNotaManual } from '../../services/notas'
import type { Produto } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, BotaoIcone, CaixaMarcar, Campo, Modal, Selecao } from '../ui'
import { formatarQuantidade, lerQuantidade, quantidadeValida } from '../../utils/quantidade'

interface Linha {
  produtoId: number
  nome: string
  quantidade: string
  precoUnitario: string
}

/** NF-e ou NFC-e preenchida à mão, sem pedido de venda. */
export function NotaManualModal({
  modelo,
  aoFechar,
  aoEmitir,
}: {
  modelo: 55 | 65
  aoFechar: () => void
  aoEmitir: () => void
}) {
  const idForm = useId()
  const { formas } = useFormasPagamento()
  const nome = modelo === 55 ? 'NF-e' : 'NFC-e'
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(null)
  const [linhas, setLinhas] = useState<Linha[]>([])
  const [forma, setForma] = useState('')
  const [baixarEstoque, setBaixarEstoque] = useState(true)
  const [gerarConta, setGerarConta] = useState(true)
  const [vencimento, setVencimento] = useState('')
  const [emitindo, setEmitindo] = useState(false)
  const precisaCliente = modelo === 55 || gerarConta
  const total = linhas.reduce((s, l) => s + (lerQuantidade(l.quantidade) || 0) * Number(l.precoUnitario || 0), 0)
  const pronta =
    linhas.length > 0 &&
    linhas.every((l) => quantidadeValida(l.quantidade) && Number(l.precoUnitario) > 0) &&
    !!forma &&
    (!precisaCliente || !!cliente)

  const mudar = (id: number, mudanca: Partial<Linha>) =>
    setLinhas((atuais) => atuais.map((l) => (l.produtoId === id ? { ...l, ...mudanca } : l)))

  function adicionar(produto: Produto) {
    setLinhas((atuais) =>
      atuais.some((l) => l.produtoId === produto.id)
        ? atuais.map((l) => (l.produtoId === produto.id ? { ...l, quantidade: formatarQuantidade((lerQuantidade(l.quantidade) || 0) + 1) } : l))
        : [...atuais, { produtoId: produto.id, nome: produto.nome, quantidade: '1', precoUnitario: String(produto.precoVigente) }],
    )
  }

  async function emitir(evento: FormEvent) {
    evento.preventDefault()
    if (!pronta) return
    setEmitindo(true)
    try {
      const nota = await emitirNotaManual({
        modelo,
        clienteId: cliente?.id ?? null,
        itens: linhas.map((l) => ({
          produtoId: l.produtoId,
          quantidade: lerQuantidade(l.quantidade),
          precoUnitario: Number(l.precoUnitario),
        })),
        formaPagamento: forma,
        baixarEstoque,
        gerarConta,
        vencimento: vencimento || null,
      })
      toast.success(`${nome} ${nota.numero} emitida em homologação simulada.`)
      aoEmitir()
    } catch {
      setEmitindo(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`${nome} manual`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={emitindo} disabled={!pronta}>
            Emitir {nome}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={emitir} className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          Nota simulada, sem valor fiscal e sem pedido de venda: não entra nos relatórios de vendas.
        </p>
        <CampoCliente cliente={cliente} aoMudar={setCliente} required={precisaCliente} />
        <BuscaProduto rotulo="Adicionar produto" aoEscolher={adicionar} />
        {linhas.map((l) => (
          <div key={l.produtoId} className="flex flex-wrap items-end gap-2 rounded-md border border-borda px-3 py-2">
            <p className="min-w-40 flex-1 text-sm font-medium">{l.nome}</p>
            <div className="w-20">
              <Campo rotulo="Qtd." inputMode="decimal" value={l.quantidade} onChange={(e) => mudar(l.produtoId, { quantidade: e.target.value })} />
            </div>
            <div className="w-28">
              <Campo rotulo="Preço (R$)" type="number" min={0} step="0.01" value={l.precoUnitario} onChange={(e) => mudar(l.produtoId, { precoUnitario: e.target.value })} />
            </div>
            <BotaoIcone icone={Trash2} dica="Remover" alvo={l.nome} onClick={() => setLinhas((a) => a.filter((o) => o.produtoId !== l.produtoId))} />
          </div>
        ))}
        <Selecao
          rotulo="Forma de pagamento"
          textoVazio="Escolha"
          required
          opcoes={formas.filter((f) => f.ativo).map((f) => ({ valor: f.codigo, texto: f.nome }))}
          value={forma}
          onChange={(e) => setForma(e.target.value)}
        />
        <CaixaMarcar
          rotulo="Baixar o estoque"
          dica="Desmarque se a mercadoria já saiu por um pedido de venda."
          checked={baixarEstoque}
          onChange={(e) => setBaixarEstoque(e.target.checked)}
        />
        <CaixaMarcar
          rotulo="Gerar conta a receber"
          dica="Desmarque se o dinheiro já foi lançado, para não contar duas vezes."
          checked={gerarConta}
          onChange={(e) => setGerarConta(e.target.checked)}
        />
        {gerarConta && (
          <Campo rotulo="Vencimento" type="date" dica="Sem data, vence hoje." value={vencimento} onChange={(e) => setVencimento(e.target.value)} />
        )}
        <p className="text-right text-lg font-semibold">Total {formatarMoeda(total)}</p>
      </form>
    </Modal>
  )
}

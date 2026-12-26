import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { LucroNaHora } from '../precos/LucroNaHora'
import { useSimulacaoEscolhida } from '../../utils/simulacao'
import { useCarrinho } from '../../hooks/useCarrinho'
import { useDesconto } from '../../hooks/useDesconto'
import { useImpostosVenda } from '../../hooks/useImpostosVenda'
import { usePagamento } from '../../hooks/usePagamento'
import { atualizarOrcamento, criarOrcamento } from '../../services/orcamentos'
import type { Orcamento } from '../../types'
import { documentoValido } from '../../utils/documento'
import { descontoUnitario, type RegrasVenda } from '../../utils/desconto'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, Campo, Modal } from '../ui'
import { CamposPagamento } from '../vendas/CamposPagamento'
import { DetalheImpostos } from '../vendas/DetalheImpostos'
import { ItensCarrinho } from '../vendas/ItensCarrinho'
import { ResumoPagamento } from '../vendas/ResumoPagamento'

interface FormularioOrcamentoProps {
  /** Sem orçamento, o formulário cria um novo. */
  orcamento: Orcamento | null
  regras: RegrasVenda
  aoFechar: () => void
  aoSalvar: () => void
}

const VALIDADE_MAXIMA = 365

export function FormularioOrcamento({
  orcamento,
  regras,
  aoFechar,
  aoSalvar,
}: FormularioOrcamentoProps) {
  const idForm = useId()
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    orcamento?.clienteId ? { id: orcamento.clienteId, nome: orcamento.clienteNome } : null,
  )
  const { itens, subtotal, adicionar, mudarItem, remover } = useCarrinho(
    orcamento?.itens.map(({ produto, precoUnitario, quantidade, descontoUnitario: desconto }) => ({
      produtoId: produto.id,
      nome: produto.nome,
      categoria: produto.categoria,
      precoUnitario,
      quantidade,
      desconto: desconto > 0 ? String(desconto) : '',
      descontoEmPercentual: false,
      cfop: '',
      cst: '',
    })),
  )
  const simulada = useSimulacaoEscolhida(!orcamento)
  const [validade, setValidade] = useState(String(orcamento?.validadeDias ?? 7))
  const itensDoOrcamento = itens.map((item) => ({
    produtoId: item.produtoId,
    quantidade: item.quantidade,
    precoUnitario: item.precoUnitario,
    descontoUnitario: regras.descontoPorItem ? descontoUnitario(item) : 0,
  }))
  const desconto = useDesconto(itens, subtotal, regras, orcamento?.desconto)
  const { simulacao, impostos, calculando, falhou, recalcular } = useImpostosVenda(
    itens.length > 0 && !desconto.erro
      ? {
          clienteId: cliente?.id ?? null,
          entrega: false,
          desconto: desconto.valor,
          itens: itensDoOrcamento,
        }
      : null,
  )
  const pagamento = usePagamento(
    subtotal,
    desconto,
    impostos,
    regras.formas,
    orcamento ?? undefined,
    0,
    simulada,
  )
  /** Dado antes de a loja trocar para o desconto por item. */
  const descontoAntigo =
    regras.descontoPorItem && !orcamento?.itens.some((item) => item.descontoUnitario > 0)
      ? (orcamento?.desconto ?? 0)
      : 0
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const dias = Number(validade)
  const erros = {
    cliente: cliente ? undefined : 'Escolha um cliente.',
    itens: itens.length > 0 ? undefined : 'Adicione ao menos um produto.',
    validade:
      Number.isInteger(dias) && dias >= 1 && dias <= VALIDADE_MAXIMA
        ? undefined
        : `Informe de 1 a ${VALIDADE_MAXIMA} dias.`,
    ...pagamento.erros,
  }
  const visiveis: Partial<typeof erros> = tentou ? erros : {}

  /** A validade conta do dia em que o orçamento foi criado, e não do dia da edição. */
  function vencimento(): string | undefined {
    if (erros.validade) return undefined
    const data = orcamento?.data ? new Date(`${orcamento.data}T12:00:00`) : new Date()
    data.setDate(data.getDate() + dias)
    const inicio = orcamento?.data ? `Criado em ${formatarData(orcamento.data)}. ` : ''
    return `${inicio}Vale até ${data.toLocaleDateString('pt-BR')}.`
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!cliente || Object.values(erros).some(Boolean)) return

    const entrada = {
      clienteId: cliente.id,
      clienteNome: cliente.nome,
      // Cadastro antigo pode ter documento inválido, que o servidor recusa.
      cpfCnpj: cliente.cpf && documentoValido(cliente.cpf) ? cliente.cpf : null,
      validadeDias: dias,
      ...pagamento.condicao,
      itens: itensDoOrcamento,
    }
    setSalvando(true)
    try {
      if (orcamento) await atualizarOrcamento(orcamento.id, entrada)
      else await criarOrcamento(entrada)
      toast.success(orcamento ? 'Orçamento atualizado.' : 'Orçamento criado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={orcamento ? `Editar orçamento ${formatarCodigo(orcamento.id)}` : 'Novo orçamento'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {orcamento ? 'Salvar alterações' : 'Criar orçamento'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <CampoCliente
          required
          autoFocus={!cliente}
          cliente={cliente}
          erro={visiveis.cliente}
          aoMudar={setCliente}
        />

        <BuscaProduto erro={visiveis.itens} aoEscolher={adicionar} />
        {descontoAntigo > 0 && (
          <p className="rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
            Este orçamento tinha {formatarMoeda(descontoAntigo)} de desconto no total. Agora o
            desconto da loja é por item: ao salvar, vale o que estiver em cada item abaixo.
          </p>
        )}
        <ItensCarrinho itens={itens} regras={regras} aoMudar={mudarItem} aoRemover={remover} />
        {falhou && (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
            <p role="alert">
              Os impostos não foram calculados, e o total abaixo está sem eles.
            </p>
            <Botao variante="secundario" onClick={recalcular}>
              Tentar novamente
            </Botao>
          </div>
        )}
        {simulacao?.reformaAtiva && (
          <section aria-label="Impostos do orçamento" className="flex flex-col gap-4">
            <h3 className="font-semibold">Impostos do orçamento</h3>
            <DetalheImpostos simulacao={simulacao} calculando={calculando} />
          </section>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <Campo
            rotulo="Validade (dias)"
            type="number"
            min={1}
            max={VALIDADE_MAXIMA}
            step={1}
            inputMode="numeric"
            required
            value={validade}
            onChange={(evento) => setValidade(evento.target.value)}
            erro={visiveis.validade}
            dica={vencimento()}
          />
          <CamposPagamento desconto={desconto} pagamento={pagamento} mostrarErros={tentou} />
        </div>

        <ResumoPagamento {...pagamento.resumo} />
        <LucroNaHora
          desconto={desconto.porItem ? 0 : desconto.valor}
          itens={itensDoOrcamento.map((item) => ({
            produtoId: item.produtoId,
            quantidade: item.quantidade,
            preco: item.precoUnitario,
            desconto: item.descontoUnitario,
          }))}
        />
        {impostos > 0 && (
          <p className="text-right text-sm text-texto-suave">
            Impostos estimados para retirada na loja. O pedido de venda calcula de novo ao converter.
          </p>
        )}
      </form>
    </Modal>
  )
}

import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { useCarrinho } from '../../hooks/useCarrinho'
import { usePagamento } from '../../hooks/usePagamento'
import { atualizarOrcamento, criarOrcamento } from '../../services/orcamentos'
import type { Orcamento } from '../../types'
import { documentoValido } from '../../utils/documento'
import { formatarCodigo, formatarData } from '../../utils/formatadores'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, Campo, Modal } from '../ui'
import { CamposPagamento } from '../vendas/CamposPagamento'
import { ItensCarrinho } from '../vendas/ItensCarrinho'
import { ResumoPagamento } from '../vendas/ResumoPagamento'

interface FormularioOrcamentoProps {
  /** Sem orçamento, o formulário cria um novo. */
  orcamento: Orcamento | null
  aoFechar: () => void
  aoSalvar: () => void
}

const VALIDADE_MAXIMA = 365

export function FormularioOrcamento({ orcamento, aoFechar, aoSalvar }: FormularioOrcamentoProps) {
  const idForm = useId()
  const { sessao } = useAuth()
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    orcamento?.clienteId ? { id: orcamento.clienteId, nome: orcamento.clienteNome } : null,
  )
  const { itens, subtotal, adicionar, mudarQuantidade, remover } = useCarrinho(
    orcamento?.itens.map(({ produto, precoUnitario, quantidade }) => ({
      produtoId: produto.id,
      nome: produto.nome,
      precoUnitario,
      quantidade,
    })),
  )
  const [validade, setValidade] = useState(String(orcamento?.validadeDias ?? 7))
  const pagamento = usePagamento(subtotal, orcamento ?? undefined)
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
    if (!cliente || !sessao || Object.values(erros).some(Boolean)) return

    const entrada = {
      clienteId: cliente.id,
      clienteNome: cliente.nome,
      // Cadastro antigo pode ter documento inválido, que o servidor recusa.
      cpfCnpj: cliente.cpf && documentoValido(cliente.cpf) ? cliente.cpf : null,
      // A venda convertida sai no nome de quem fez o orçamento, mesmo que outra pessoa edite.
      usuarioId: orcamento?.usuarioId ?? sessao.id,
      validadeDias: dias,
      ...pagamento.condicao,
      itens: itens.map(({ produtoId, quantidade, precoUnitario }) => ({
        produtoId,
        quantidade,
        precoUnitario,
      })),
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
        <ItensCarrinho itens={itens} aoMudarQuantidade={mudarQuantidade} aoRemover={remover} />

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
          <CamposPagamento pagamento={pagamento} mostrarErros={tentou} />
        </div>

        <ResumoPagamento {...pagamento.resumo} />
      </form>
    </Modal>
  )
}

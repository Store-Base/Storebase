import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { useCarrinho } from '../../hooks/useCarrinho'
import { atualizarOrcamento, criarOrcamento } from '../../services/orcamentos'
import type { FormaPagamento, Orcamento } from '../../types'
import { documentoValido } from '../../utils/documento'
import { formatarCodigo, formatarData } from '../../utils/formatadores'
import {
  aceitaParcelas,
  calcularPagamento,
  MAXIMO_PARCELAS,
  OPCOES_FORMA_PAGAMENTO,
} from '../../utils/pagamento'
import { BuscaCliente } from '../clientes/BuscaCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, Campo, Modal, Selecao } from '../ui'
import { ItensCarrinho } from '../vendas/ItensCarrinho'
import { ResumoPagamento } from '../vendas/ResumoPagamento'

interface FormularioOrcamentoProps {
  /** Sem orçamento, o formulário cria um novo. */
  orcamento: Orcamento | null
  aoFechar: () => void
  aoSalvar: () => void
}

interface ClienteEscolhido {
  id: number
  nome: string
  /** Só vem de uma escolha nova; sem ele o servidor mantém o que já estava gravado. */
  cpf?: string
}

const VALIDADE_MAXIMA = 365

const CONDICOES = Array.from({ length: MAXIMO_PARCELAS }, (_, i) => ({
  valor: String(i + 1),
  texto: i === 0 ? 'À vista' : `${i + 1}x`,
}))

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
  const [desconto, setDesconto] = useState(orcamento?.desconto ? String(orcamento.desconto) : '')
  const [forma, setForma] = useState<FormaPagamento>(orcamento?.formaPagamento ?? 'PIX')
  const [parcelas, setParcelas] = useState(orcamento?.parcelas ?? 1)
  const [taxa, setTaxa] = useState(orcamento?.taxaJuros ? String(orcamento.taxaJuros) : '')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const dias = Number(validade)
  const taxaJuros = parcelas > 1 ? Number(taxa) : 0
  const erros = {
    cliente: cliente ? undefined : 'Escolha um cliente.',
    itens: itens.length > 0 ? undefined : 'Adicione ao menos um produto.',
    validade:
      Number.isInteger(dias) && dias >= 1 && dias <= VALIDADE_MAXIMA
        ? undefined
        : `Informe de 1 a ${VALIDADE_MAXIMA} dias.`,
    desconto:
      Number(desconto) < 0
        ? 'O desconto não pode ser negativo.'
        : Number(desconto) > subtotal
          ? 'O desconto não pode ser maior que o subtotal.'
          : undefined,
    taxa: taxaJuros < 0 ? 'A taxa não pode ser negativa.' : undefined,
  }
  const visiveis: Partial<typeof erros> = tentou ? erros : {}
  const pagamento = calcularPagamento(subtotal, Number(desconto), parcelas, taxaJuros)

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
      desconto: Number(desconto),
      formaPagamento: forma,
      parcelas,
      taxaJuros,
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
        {cliente ? (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-borda px-3 py-2">
            <p className="text-sm">
              <span className="text-texto-suave">Cliente: </span>
              <span className="tabular-nums">{formatarCodigo(cliente.id)}</span>{' '}
              <span className="font-medium">{cliente.nome}</span>
            </p>
            <Botao variante="discreto" onClick={() => setCliente(null)}>
              Trocar cliente
            </Botao>
          </div>
        ) : (
          <BuscaCliente
            required
            autoFocus
            erro={visiveis.cliente}
            aoEscolher={({ id, nome, cpf }) => setCliente({ id, nome, cpf })}
          />
        )}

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
          <Campo
            rotulo="Desconto (R$)"
            type="number"
            min={0}
            step={0.01}
            inputMode="decimal"
            value={desconto}
            onChange={(evento) => setDesconto(evento.target.value)}
            erro={visiveis.desconto}
          />
          <Selecao
            rotulo="Forma de pagamento"
            opcoes={OPCOES_FORMA_PAGAMENTO}
            value={forma}
            onChange={(evento) => {
              const nova = evento.target.value as FormaPagamento
              setForma(nova)
              if (!aceitaParcelas(nova)) setParcelas(1)
            }}
          />
          <Selecao
            rotulo="Condição de pagamento"
            opcoes={CONDICOES}
            disabled={!aceitaParcelas(forma)}
            dica={aceitaParcelas(forma) ? undefined : 'Só cartão de crédito e boleto parcelam.'}
            value={String(parcelas)}
            onChange={(evento) => setParcelas(Number(evento.target.value))}
          />
          {parcelas > 1 && (
            <Campo
              rotulo="Juros por parcela (%)"
              type="number"
              min={0}
              step={0.01}
              inputMode="decimal"
              value={taxa}
              onChange={(evento) => setTaxa(evento.target.value)}
              erro={visiveis.taxa}
            />
          )}
        </div>

        <ResumoPagamento
          subtotal={subtotal}
          desconto={Number(desconto)}
          parcelas={parcelas}
          taxaJuros={taxaJuros}
          {...pagamento}
        />
      </form>
    </Modal>
  )
}

import { useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { type ItemCarrinho, passaDoEstoque, useCarrinho } from '../../hooks/useCarrinho'
import { useConsulta } from '../../hooks/useConsulta'
import { usePagamento } from '../../hooks/usePagamento'
import { useSimulacaoTributos } from '../../hooks/useSimulacaoTributos'
import { buscarConfiguracaoTributaria } from '../../services/tributos'
import { registrarVenda } from '../../services/vendas'
import { descontoUnitario, type RegrasVenda } from '../../utils/desconto'
import { formatarMoeda } from '../../utils/formatadores'
import { nomeFormaPagamento, textoPagamento } from '../../utils/pagamento'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { AreaTexto, Botao, CaixaMarcar, Cartao, Confirmacao } from '../ui'
import { CamposPagamento } from './CamposPagamento'
import { ItensCarrinho } from './ItensCarrinho'
import { ResumoPagamento } from './ResumoPagamento'
import { ResumoTributos } from './ResumoTributos'

/** Quem usa troca a key depois de aoRegistrar, para começar outra venda do zero. */
export function FormularioVenda({
  regras,
  aoRegistrar,
}: {
  regras: RegrasVenda
  aoRegistrar: (id: number) => void
}) {
  const { sessao } = useAuth()
  const { itens, subtotal, adicionar, mudarItem, remover } = useCarrinho()
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(null)
  const pagamento = usePagamento(itens, subtotal, regras, undefined, cliente?.saldoCredito)
  const [entrega, setEntrega] = useState(false)
  const [observacoes, setObservacoes] = useState('')
  const [tentou, setTentou] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const descontoDoItem = (item: ItemCarrinho) =>
    regras.descontoPorItem ? descontoUnitario(item) : 0

  const unidades = itens.reduce((soma, item) => soma + item.quantidade, 0)
  const semEstoque = itens.some(passaDoEstoque)
  const { total, parcelas, formaPagamento } = pagamento.resumo

  const { dados: configuracao } = useConsulta(buscarConfiguracaoTributaria)
  const reformaAtiva = configuracao?.reformaAtiva ?? false
  const tributos = useSimulacaoTributos(
    reformaAtiva && itens.length > 0 && !pagamento.erros.desconto
      ? {
          clienteId: cliente?.id ?? null,
          entrega,
          desconto: pagamento.condicao.desconto,
          itens: itens.map((item) => ({
            produtoId: item.produtoId,
            quantidade: item.quantidade,
            precoUnitario: item.precoUnitario,
            descontoUnitario: descontoDoItem(item),
          })),
        }
      : null,
  )

  function conferir() {
    setTentou(true)
    if (itens.length === 0) return
    if (semEstoque) return
    if (Object.values(pagamento.erros).some(Boolean)) return
    setConfirmando(true)
  }

  async function finalizar() {
    if (!sessao) return
    setSalvando(true)
    try {
      const venda = await registrarVenda({
        clienteId: cliente?.id ?? null,
        funcionarioId: sessao.id,
        ...pagamento.condicao,
        creditoUsado: pagamento.creditoUsado,
        entrega,
        observacoes: observacoes.trim() || null,
        itens: itens.map((item) => ({
          produtoId: item.produtoId,
          quantidade: item.quantidade,
          descontoUnitario: descontoDoItem(item),
        })),
      })
      toast.success('Venda registrada.')
      // O servidor usa o preço cadastrado, que pode ter mudado com o carrinho aberto.
      if (venda.total !== total) {
        toast.warning(
          `Um preço mudou no cadastro: a venda foi gravada com o total de ${formatarMoeda(venda.total)}.`,
          { duration: Infinity },
        )
      }
      aoRegistrar(venda.id)
    } catch {
      // Mantém o carrinho, para a pessoa corrigir e tentar de novo.
      setSalvando(false)
      setConfirmando(false)
    }
  }

  return (
    <div className="grid items-start gap-4 xl:grid-cols-[1fr_24rem]">
      <div className="flex min-w-0 flex-col gap-4">
        <Cartao>
          <BuscaProduto
            autoFocus
            erro={tentou && itens.length === 0 ? 'Adicione ao menos um produto.' : undefined}
            aoEscolher={adicionar}
          />
        </Cartao>
        <Cartao titulo="Carrinho">
          <ItensCarrinho
            avisarEstoque
            itens={itens}
            regras={regras}
            aoMudar={mudarItem}
            aoRemover={remover}
          />
          <p role="status" className="mt-4 text-right text-sm text-texto-suave">
            {unidades} {unidades === 1 ? 'unidade' : 'unidades'} no carrinho
          </p>
        </Cartao>
        {reformaAtiva && <ResumoTributos {...tributos} />}
      </div>

      <Cartao titulo="Fechamento">
        <div className="flex flex-col gap-4">
          <div>
            <CampoCliente
              cliente={cliente}
              aoMudar={(novo) => {
                setCliente(novo)
                // O crédito digitado era do cliente anterior.
                pagamento.setCredito('')
              }}
            />
            {!cliente && (
              <p className="mt-1 text-sm text-texto-suave">Sem cliente, a venda é avulsa.</p>
            )}
          </div>
          {reformaAtiva && (
            <CaixaMarcar
              rotulo="Venda com entrega"
              dica="Os tributos seguem o município do cliente. Sem entrega, o da loja."
              checked={entrega}
              onChange={(evento) => setEntrega(evento.target.checked)}
            />
          )}
          <CamposPagamento pagamento={pagamento} mostrarErros />
          <AreaTexto
            rotulo="Observações"
            rows={2}
            value={observacoes}
            onChange={(evento) => setObservacoes(evento.target.value)}
          />
          <div className="border-t border-borda pt-4">
            <ResumoPagamento {...pagamento.resumo} />
          </div>
          {tentou && regras.descontoPorItem && pagamento.erros.desconto && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com desconto acima do permitido.
            </p>
          )}
          {tentou && semEstoque && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com quantidade acima do estoque.
            </p>
          )}
          <Botao onClick={conferir}>Finalizar venda</Botao>
        </div>
      </Cartao>

      <Confirmacao
        aberto={confirmando}
        titulo="Finalizar venda"
        mensagem={`${cliente ? cliente.nome : 'Venda avulsa'}, ${formatarMoeda(total)} em ${textoPagamento({ formaPagamento, parcelas, creditoUsado: pagamento.creditoUsado }, (codigo) => nomeFormaPagamento(codigo, regras.formas))}. O estoque será baixado.`}
        textoConfirmar="Confirmar venda"
        carregando={salvando}
        aoConfirmar={() => void finalizar()}
        aoCancelar={() => setConfirmando(false)}
      />
    </div>
  )
}

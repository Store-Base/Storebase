import { useState } from 'react'
import { toast } from 'sonner'
import { useAtalho } from '../../hooks/useAtalho'
import { type ItemCarrinho, passaDoEstoque, useCarrinho } from '../../hooks/useCarrinho'
import { useDesconto } from '../../hooks/useDesconto'
import { useImpostosVenda } from '../../hooks/useImpostosVenda'
import { usePagamento } from '../../hooks/usePagamento'
import { registrarVenda } from '../../services/vendas'
import { guardarEspera } from '../../services/vendasEspera'
import { descontoUnitario, type RegrasVenda } from '../../utils/desconto'
import { formatarMoeda } from '../../utils/formatadores'
import { nomeFormaPagamento, textoPagamento } from '../../utils/pagamento'
import type { Retomada } from '../../utils/retomada'
import { AvisoCaixaFechado } from '../caixa/AvisoCaixaFechado'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { AreaTexto, Botao, CaixaMarcar, Campo, Cartao, Confirmacao } from '../ui'
import { CamposPagamento } from './CamposPagamento'
import { ImpostosDaVenda } from './ImpostosDaVenda'
import { ItensCarrinho } from './ItensCarrinho'
import { ResumoPagamento } from './ResumoPagamento'

/** Quem usa troca a key depois de aoRegistrar, para começar outra venda do zero. */
export function FormularioVenda({
  regras,
  aoRegistrar,
  retomada,
  aoGuardar,
}: {
  regras: RegrasVenda
  aoRegistrar: (id: number) => void
  /** A venda não finalizada que está sendo concluída. */
  retomada?: Retomada
  /** Só de quem tem a tela das não finalizadas: sem ela, não dá para retomar. */
  aoGuardar?: () => void
}) {
  const guardada = retomada?.venda.conteudo
  const { itens, subtotal, adicionar, mudarItem, remover } = useCarrinho(retomada?.itens)
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(retomada?.cliente ?? null)
  const [entrega, setEntrega] = useState(guardada?.entrega ?? false)
  const [observacoes, setObservacoes] = useState(guardada?.observacoes ?? '')
  const [identificacao, setIdentificacao] = useState(retomada?.venda.identificacao ?? '')
  const [guardando, setGuardando] = useState(false)
  const [tentou, setTentou] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  /** F2 com os impostos ainda em cálculo: a confirmação abre quando terminar. */
  const [esperando, setEsperando] = useState(false)

  const descontoDoItem = (item: ItemCarrinho) =>
    regras.descontoPorItem ? descontoUnitario(item) : 0

  const unidades = itens.reduce((soma, item) => soma + item.quantidade, 0)
  const semEstoque = itens.some(passaDoEstoque)
  const itensDaVenda = itens.map((item) => ({
    produtoId: item.produtoId,
    quantidade: item.quantidade,
    descontoUnitario: descontoDoItem(item),
    cfop: item.cfop || null,
    cst: item.cst || null,
  }))

  const desconto = useDesconto(itens, subtotal, regras, 0, guardada)
  const tributos = useImpostosVenda(
    itens.length > 0 && !desconto.erro
      ? { clienteId: cliente?.id ?? null, entrega, desconto: desconto.valor, itens: itensDaVenda }
      : null,
  )
  const pagamento = usePagamento(
    subtotal,
    desconto,
    tributos.impostos,
    regras.formas,
    undefined,
    cliente?.saldoCredito,
    guardada,
  )
  const { total, parcelas, formaPagamento } = pagamento.resumo
  const codigosErrados = tributos.codigos?.itens.some(({ erro }) => erro) ?? false
  // A venda a prazo gera contas a receber, e precisa de quem vai pagar.
  const semDevedor =
    !cliente &&
    !pagamento.soCredito &&
    regras.formas.some(({ codigo, aPrazo }) => codigo === formaPagamento && aPrazo)

  const podeFinalizar =
    itens.length > 0 &&
    !semEstoque &&
    !codigosErrados &&
    !tributos.falhou &&
    !semDevedor &&
    !Object.values(pagamento.erros).some(Boolean)

  if (esperando && !tributos.calculando) {
    setEsperando(false)
    if (podeFinalizar) setConfirmando(true)
  }

  function conferir() {
    setTentou(true)
    if (tributos.calculando) setEsperando(true)
    else if (podeFinalizar) setConfirmando(true)
  }

  // O Enter não confirma, porque o leitor de código de barras manda um Enter depois de cada código.
  useAtalho('F2', () => {
    if (confirmando) {
      if (!salvando && !tributos.calculando) void finalizar()
    } else if (!document.querySelector('dialog[open]')) {
      conferir()
    }
  })

  async function guardar() {
    if (!aoGuardar || itens.length === 0 || guardando) return
    setGuardando(true)
    try {
      await guardarEspera(
        {
          clienteId: cliente?.id ?? null,
          identificacao: identificacao.trim() || null,
          conteudo: {
            entrega,
            observacoes,
            formaPagamento: pagamento.campos.forma,
            parcelas: pagamento.campos.parcelas,
            taxaJuros: pagamento.campos.taxa,
            desconto: desconto.digitado,
            descontoEmPercentual: desconto.emPercentual,
            itens: itens.map((item) => ({
              produtoId: item.produtoId,
              quantidade: item.quantidade,
              desconto: item.desconto,
              descontoEmPercentual: item.descontoEmPercentual,
              cfop: item.cfop,
              cst: item.cst,
            })),
          },
        },
        retomada?.venda.id,
      )
      toast.success('Venda guardada em Vendas não finalizadas.')
      aoGuardar()
    } catch {
      // O http.ts já mostrou o aviso.
      setGuardando(false)
    }
  }

  useAtalho('F8', () => {
    if (!confirmando && !document.querySelector('dialog[open]')) void guardar()
  })

  async function finalizar() {
    setSalvando(true)
    try {
      const venda = await registrarVenda({
        esperaId: retomada?.venda.id,
        clienteId: cliente?.id ?? null,
        ...pagamento.condicao,
        creditoUsado: pagamento.creditoUsado,
        impostosSomados: tributos.impostos,
        entrega,
        observacoes: observacoes.trim() || null,
        itens: itensDaVenda,
      })
      toast.success('Venda registrada.')
      // O servidor usa o preço de hoje, que pode ter mudado com o carrinho aberto.
      if (venda.total !== total) {
        toast.warning(
          `Um preço mudou desde que o carrinho foi montado: a venda foi gravada com o total de ${formatarMoeda(venda.total)}.`,
          { duration: Infinity },
        )
      }
      aoRegistrar(venda.id)
    } catch {
      // Mantém o carrinho, para a pessoa corrigir e tentar de novo.
      setSalvando(false)
      setConfirmando(false)
      // Os impostos podem ter mudado com o carrinho aberto.
      tributos.recalcular()
    }
  }

  return (
    <div className="grid items-start gap-4 xl:grid-cols-[1fr_24rem]">
      <div className="flex min-w-0 flex-col gap-4">
        {regras.caixaFechado && <AvisoCaixaFechado />}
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
        <ImpostosDaVenda impostos={tributos} itens={itens} aoMudar={mudarItem} />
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
            {semDevedor ? (
              <p role="alert" className="mt-1 text-sm font-medium text-erro-texto">
                Escolha o cliente para vender a prazo.
              </p>
            ) : (
              !cliente && (
                <p className="mt-1 text-sm text-texto-suave">Sem cliente, a venda é avulsa.</p>
              )
            )}
          </div>
          <CaixaMarcar
            rotulo="Venda com entrega"
            dica="O CFOP e os impostos seguem o endereço do cliente. Sem entrega, o da loja."
            checked={entrega}
            onChange={(evento) => setEntrega(evento.target.checked)}
          />
          <CamposPagamento desconto={desconto} pagamento={pagamento} mostrarErros />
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
          {tentou && codigosErrados && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com CFOP e CST que não podem ser usados. Veja em Impostos da venda.
            </p>
          )}
          {tentou && tributos.falhou && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Os impostos não foram calculados. Tente de novo em Impostos da venda.
            </p>
          )}
          <Botao carregando={tributos.calculando} onClick={conferir}>
            Finalizar venda (F2)
          </Botao>
          {aoGuardar && (
            <>
              <Campo
                rotulo="Identificação para retomar (opcional)"
                placeholder="Ex.: moça da blusa azul"
                maxLength={80}
                value={identificacao}
                onChange={(evento) => setIdentificacao(evento.target.value)}
              />
              <Botao
                variante="secundario"
                carregando={guardando}
                disabled={itens.length === 0}
                onClick={() => void guardar()}
              >
                Deixar em espera (F8)
              </Botao>
            </>
          )}
        </div>
      </Cartao>

      <Confirmacao
        aberto={confirmando}
        titulo="Finalizar venda"
        mensagem={`${cliente ? cliente.nome : 'Venda avulsa'}, ${formatarMoeda(total)} em ${textoPagamento({ formaPagamento, parcelas, creditoUsado: pagamento.creditoUsado }, (codigo) => nomeFormaPagamento(codigo, regras.formas))}. O estoque será baixado.`}
        textoConfirmar="Confirmar venda (F2)"
        // O carrinho ainda muda com um produto lido logo antes do F2.
        carregando={salvando || tributos.calculando}
        aoConfirmar={() => void finalizar()}
        aoCancelar={() => setConfirmando(false)}
      />
    </div>
  )
}

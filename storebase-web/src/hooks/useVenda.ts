import { useState } from 'react'
import { toast } from 'sonner'
import type { ClienteEscolhido } from '../components/clientes/CampoCliente'
import { registrarVenda } from '../services/vendas'
import { descartarEspera, guardarEspera } from '../services/vendasEspera'
import type { AutorizacaoDada, PedidoAutorizacao } from '../types'
import { descontoUnitario, type RegrasVenda } from '../utils/desconto'
import { formatarMoeda } from '../utils/formatadores'
import { nomeFormaPagamento, textoPagamento } from '../utils/pagamento'
import type { Repetindo } from '../utils/repeticao'
import type { Retomada } from '../utils/retomada'
import type { ComboEscolhido } from '../components/vendas/JanelaCombo'
import { useSimulacaoEscolhida } from '../utils/simulacao'
import { useAtalho } from './useAtalho'
import { useAtalhos } from './useAtalhos'
import { useAutorizacoes } from './useAutorizacoes'
import { type ItemCarrinho, passaDoEstoque, totalNoCarrinho, useCarrinho } from './useCarrinho'
import { useLocal } from './useLocal'
import { useTelaCliente } from './useTelaCliente'
import { useDesconto } from './useDesconto'
import { useCartoes } from './useCartoes'
import { useDivisao } from './useDivisao'
import { useImpostosVenda } from './useImpostosVenda'
import { usePagamento } from './usePagamento'
import { formatarQuantidade, valorVezes, arredondarQuantidade } from '../utils/quantidade'

export interface OpcoesVenda {
  regras: RegrasVenda
  aoRegistrar: (id: number) => void
  /** A venda não finalizada que está sendo concluída. */
  retomada?: Retomada
  /** A venda que se repete que está virando pedido. */
  repeticao?: Repetindo
  /** O cliente escolhido antes de a venda abrir, como pela ficha dele. */
  clienteInicial?: ClienteEscolhido
  /** Só de quem tem a tela das não finalizadas: sem ela, não dá para retomar. */
  aoGuardar?: () => void
  /** O PDV abre a janela de pagamento no atalho de finalizar, no lugar da confirmação. */
  aoPedirFinalizar?: () => void
}

/** O que está esperando a senha do gerente. */
interface EsperandoSenha {
  pedido: PedidoAutorizacao
  descricao: string
  aoAutorizar: (autorizacao: AutorizacaoDada) => void
}

/** A venda aberta, da Nova Venda e do PDV: as duas telas só mudam o desenho. */
export function useVenda({
  regras,
  aoRegistrar,
  retomada,
  repeticao,
  clienteInicial,
  aoGuardar,
  aoPedirFinalizar,
}: OpcoesVenda) {
  const guardada = retomada?.venda.conteudo
  const simulada = useSimulacaoEscolhida(!retomada)
  const carrinho = useCarrinho(retomada?.itens ?? repeticao?.itens)
  const { itens, subtotal } = carrinho
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    retomada?.cliente ?? repeticao?.cliente ?? clienteInicial ?? null,
  )
  const [entrega, setEntrega] = useState(guardada?.entrega ?? false)
  const [observacoes, setObservacoes] = useState(guardada?.observacoes ?? '')
  const [retiradaPosterior, setRetiradaPosterior] = useState(false)
  const [dataEntrega, setDataEntrega] = useState('')
  const [sinalValor, setSinalValor] = useState('')
  const [sinalForma, setSinalForma] = useState('PIX')
  const [enderecoId, setEnderecoId] = useState<number | null>(null)
  const sinalNumero = Number(sinalValor.replace(',', '.'))
  const sinal = sinalValor.trim() !== '' && sinalNumero > 0 ? { valor: sinalNumero, formaPagamento: sinalForma } : undefined
  const [planoContaId, setPlanoContaId] = useState<number | null>(null)
  const [identificacao, setIdentificacao] = useState(retomada?.venda.identificacao ?? '')
  const [guardando, setGuardando] = useState(false)
  const [tentou, setTentou] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  /** F2 com os impostos ainda em cálculo: a confirmação abre quando terminar. */
  const [esperando, setEsperando] = useState(false)
  const [senha, setSenha] = useState<EsperandoSenha>()
  /** O desconto liberado pelo gerente, e a que carrinho ele vale. */
  const [liberado, setLiberado] = useState<AutorizacaoDada & { chave: string }>()
  const { configuracao, administrador } = useAutorizacoes()
  const { tecla } = useAtalhos()

  const descontoDoItem = (item: ItemCarrinho) =>
    regras.descontoPorItem ? descontoUnitario(item) : 0

  const unidades = arredondarQuantidade(itens.reduce((soma, item) => soma + item.quantidade, 0))
  const semEstoque = itens.some(passaDoEstoque)
  const itensDaVenda = itens.map((item) => ({
    produtoId: item.produtoId,
    quantidade: item.quantidade,
    descontoUnitario: descontoDoItem(item),
    cfop: item.cfop || null,
    cst: item.cst || null,
    incluidoEm: item.incluidoEm,
  }))

  const informado = useDesconto(itens, subtotal, regras, 0, guardada)
  const chaveDesconto = JSON.stringify([
    informado.valor,
    itensDaVenda.map((item) => [item.produtoId, item.quantidade, item.descontoUnitario]),
  ])
  const autorizacao = liberado?.chave === chaveDesconto ? liberado : undefined
  const acimaDoLimite = !informado.erroBasico && !!informado.erro
  const desconto = autorizacao && acimaDoLimite ? { ...informado, erro: undefined } : informado

  const tributos = useImpostosVenda(
    itens.length > 0 && !desconto.erro
      ? {
          clienteId: cliente?.id ?? null,
          enderecoId,
          entrega,
          desconto: desconto.valor,
          // O preço do carrinho, que pode ser o de um horário que já passou.
          itens: itensDaVenda.map((item, i) => ({ ...item, precoUnitario: itens[i].precoUnitario })),
        }
      : null,
  )
  const pagamento = usePagamento(
    subtotal,
    desconto,
    tributos.impostos,
    regras.formas,
    undefined,
    cliente?.saldoCredito,
    guardada ?? simulada,
  )
  const { total, parcelas, formaPagamento } = pagamento.resumo
  const aCobrar = Math.round((total - pagamento.creditoUsado) * 100) / 100
  const divisao = useDivisao(aCobrar, formaPagamento, parcelas)
  // O crédito que cobre tudo não deixa nada para dividir.
  const pagamentos = pagamento.soCredito ? undefined : divisao.pagamentos
  const cartoes = useCartoes(
    pagamento.soCredito ? [] : (pagamentos?.map((p) => p.formaPagamento) ?? [formaPagamento]),
  )
  const { empresaId } = useLocal()
  const concluirNaTela = useTelaCliente(
    {
      itens: itens.map((item) => ({
        produtoId: item.produtoId,
        nome: item.nome,
        quantidade: item.quantidade,
        preco: item.precoUnitario,
        total: regras.descontoPorItem ? totalNoCarrinho(item) : valorVezes(item.precoUnitario, item.quantidade),
      })),
      desconto: itens.length > 0 ? desconto.valor : 0,
      total: itens.length > 0 ? total : 0,
      troco: divisao.troco ?? 0,
      concluido: false,
    },
    empresaId,
  )
  const codigosErrados = tributos.codigos?.itens.some(({ erro }) => erro) ?? false
  // A venda a prazo gera contas a receber, e precisa de quem vai pagar.
  const semDevedor =
    !cliente &&
    (!!sinal ||
      (!pagamento.soCredito &&
        !pagamentos &&
        regras.formas.some(({ codigo, aPrazo }) => codigo === formaPagamento && aPrazo)))

  const podeFinalizar =
    itens.length > 0 &&
    !semEstoque &&
    !codigosErrados &&
    !tributos.falhou &&
    !semDevedor &&
    !(pagamentos && divisao.erro) &&
    !divisao.erroRecebido &&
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

  /** A janela de consulta de preço fica por cima: nada da venda reage enquanto ela está aberta. */
  const consultando = () => !!document.querySelector('[data-consulta-preco]')

  // O Enter não confirma, porque o leitor de código de barras manda um Enter depois de cada código.
  useAtalho(tecla('VENDA_FINALIZAR'), () => {
    if (consultando()) return
    if (aoPedirFinalizar) {
      aoPedirFinalizar()
    } else if (confirmando) {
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
            desconto: informado.digitado,
            descontoEmPercentual: informado.emPercentual,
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
      toast.success('Pedido de venda guardado em Vendas não finalizadas.')
      aoGuardar()
    } catch {
      // O http.ts já mostrou o aviso.
      setGuardando(false)
    }
  }

  useAtalho(tecla('VENDA_ESPERA'), () => {
    if (!confirmando && !document.querySelector('dialog[open]')) void guardar()
  })

  async function finalizar() {
    setSalvando(true)
    try {
      const venda = await registrarVenda({
        esperaId: retomada?.venda.id,
        clienteId: cliente?.id ?? null,
        ...pagamento.condicao,
        pagamentos,
        cartoes: cartoes.enviar,
        valorRecebido: divisao.valorRecebido,
        autorizacaoId: acimaDoLimite ? autorizacao?.id : undefined,
        creditoUsado: pagamento.creditoUsado,
        impostosSomados: tributos.impostos,
        entrega,
        observacoes: observacoes.trim() || null,
        planoContaId,
        itens: itensDaVenda,
        repeticaoId: repeticao?.id,
        repeticaoData: repeticao?.data,
        retiradaPosterior,
        dataEntrega: dataEntrega || undefined,
        sinal,
        enderecoId: enderecoId ?? undefined,
        // Com sinal, o restante fica a receber na entrega: a forma e a divisão da tela não valem.
        ...(sinal ? { pagamentos: undefined, cartoes: undefined, valorRecebido: undefined, parcelas: 1, taxaJuros: 0 } : {}),
      })
      concluirNaTela()
      toast.success('Pedido de venda registrado.')
      // O servidor usa o preço de hoje, que pode ter mudado com o carrinho aberto.
      if (venda.total !== total) {
        toast.warning(
          `Um preço mudou desde que o carrinho foi montado: o pedido de venda foi gravado com o total de ${formatarMoeda(venda.total)}.`,
          { duration: Infinity },
        )
      }
      aoRegistrar(venda.id)
    } catch {
      // Mantém o carrinho, para a pessoa corrigir e tentar de novo.
      setSalvando(false)
      setConfirmando(false)
      // A senha pode ter vencido: pede de novo.
      setLiberado(undefined)
      // Os impostos podem ter mudado com o carrinho aberto.
      tributos.recalcular()
    }
  }

  /** Com "Pedir a senha para retirar um item" ligada, quem não é administrador pede antes. */
  function comSenhaDeItem(descricao: string, acao: () => void) {
    if (!configuracao.cancelarItem || administrador) {
      acao()
      return
    }
    setSenha({ pedido: { acao: 'CANCELAR_ITEM' }, descricao, aoAutorizar: acao })
  }

  function remover(produtoId: number) {
    const item = itens.find((i) => i.produtoId === produtoId)
    if (!item) return
    comSenhaDeItem(`Retirar ${formatarQuantidade(item.quantidade)} x ${item.nome}`, () => carrinho.remover(produtoId))
  }

  function mudarItem(...[produtoId, mudanca]: Parameters<typeof carrinho.mudarItem>) {
    const item = itens.find((i) => i.produtoId === produtoId)
    // Diminuir também retira unidades da venda.
    if (item && mudanca.quantidade !== undefined && mudanca.quantidade < item.quantidade) {
      comSenhaDeItem(`Reduzir ${item.nome} de ${formatarQuantidade(item.quantidade)} para ${formatarQuantidade(mudanca.quantidade!)}`, () =>
        carrinho.mudarItem(produtoId, mudanca),
      )
    } else {
      carrinho.mudarItem(produtoId, mudanca)
    }
  }

  function pedirDesconto() {
    const chave = chaveDesconto
    setSenha({
      pedido: {
        acao: 'DESCONTO',
        desconto: informado.valor,
        itens: itensDaVenda.map(({ produtoId, quantidade, descontoUnitario }) => ({
          produtoId,
          quantidade,
          descontoUnitario,
        })),
      },
      descricao: `Desconto de ${formatarMoeda(informado.valor)} em um pedido de venda de ${formatarMoeda(subtotal)}, acima do limite`,
      aoAutorizar: (dada) => setLiberado({ ...dada, chave }),
    })
  }

  /** Joga fora a venda aberta. A que veio da espera também é descartada lá. */
  function cancelar(aoCancelar: () => void) {
    const esperaId = retomada?.venda.id
    async function descartar(autorizacaoId?: number) {
      try {
        if (esperaId !== undefined && aoGuardar) await descartarEspera(esperaId, autorizacaoId)
        aoCancelar()
      } catch {
        // O http.ts já mostrou o aviso.
      }
    }
    if (!configuracao.descartarVenda || administrador) {
      void descartar()
      return
    }
    setSenha({
      pedido: { acao: 'DESCARTAR_VENDA', esperaId },
      descricao: `Cancelar o pedido de venda aberto, de ${formatarMoeda(total)}`,
      aoAutorizar: (dada) => void descartar(dada.id),
    })
  }

  return {
    ...carrinho,
    remover,
    mudarItem,
    unidades,
    cliente,
    mudarCliente(novo: ClienteEscolhido | null) {
      setCliente(novo)
      setEnderecoId(null)
      // O crédito digitado era do cliente anterior.
      pagamento.setCredito('')
    },
    entrega,
    setEntrega,
    retiradaPosterior,
    setRetiradaPosterior,
    dataEntrega,
    setDataEntrega,
    sinalValor,
    setSinalValor,
    sinalForma,
    setSinalForma,
    sinal,
    enderecoId,
    setEnderecoId,
    aplicarCombo(combo: ComboEscolhido) {
      if (regras.descontoPorItem) carrinho.aplicarDescontos(combo.linhas)
      else {
        informado.mudarEmPercentual(false)
        informado.setDigitado(String(combo.descontoExato))
      }
    },
    observacoes,
    setObservacoes,
    planoContaId,
    setPlanoContaId,
    identificacao,
    setIdentificacao,
    desconto,
    tributos,
    pagamento,
    divisao,
    cartoes,
    total,
    tentou,
    semEstoque,
    codigosErrados,
    semDevedor,
    podeFinalizar,
    marcarTentativa: () => setTentou(true),
    conferir,
    confirmando,
    fecharConfirmacao: () => setConfirmando(false),
    textoConfirmacao: () =>
      sinal
        ? `${cliente?.nome}, ${formatarMoeda(total)}: sinal de ${formatarMoeda(sinal.valor)} agora e o restante a receber na entrega. O estoque será baixado.`
        : `${cliente ? cliente.nome : 'Pedido de venda avulso'}, ${formatarMoeda(total)} em ${textoPagamento(
        {
          formaPagamento,
          parcelas,
          creditoUsado: pagamento.creditoUsado,
          pagamentos,
        },
        (codigo) => nomeFormaPagamento(codigo, regras.formas),
      )}.${divisao.troco ? ` Troco: ${formatarMoeda(divisao.troco)}.` : ''} O estoque será baixado.`,
    finalizar,
    salvando,
    guardar,
    guardando,
    cancelar,
    /** Desconto acima do limite da categoria, que a senha do gerente libera. */
    limite: {
      pode: acimaDoLimite && configuracao.desconto,
      liberadoPor: acimaDoLimite ? autorizacao?.autorizador : undefined,
      pedir: pedirDesconto,
    },
    senha,
    fecharSenha: () => setSenha(undefined),
  }
}

export type VendaAberta = ReturnType<typeof useVenda>

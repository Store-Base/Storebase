import { Expand, LogOut } from 'lucide-react'
import { useCallback, useEffect, useState, use } from 'react'
import { useNavigate } from 'react-router-dom'
import { LucroNaHora } from '../precos/LucroNaHora'
import { descontoUnitario } from '../../utils/desconto'
import { AparenciaContext } from '../../contexts/AparenciaContext'
import { useAtalho } from '../../hooks/useAtalho'
import { useAtalhos } from '../../hooks/useAtalhos'
import { useAuth } from '../../hooks/useAuth'
import { useAcesso } from '../../hooks/useAcesso'
import { abrirTelaCliente } from '../../hooks/useTelaCliente'
import { JanelaCombo } from '../vendas/JanelaCombo'
import { SugestoesLeveJunto } from '../vendas/SugestoesLeveJunto'
import { type ItemCarrinho, passaDoEstoque, totalNoCarrinho } from '../../hooks/useCarrinho'
import { useConsulta } from '../../hooks/useConsulta'
import { useLocal } from '../../hooks/useLocal'
import { useVenda } from '../../hooks/useVenda'
import { cancelarCobranca, ligarCobrancaAVenda } from '../../services/externos'
import { buscarFotoProduto } from '../../services/produtos'
import type { AcaoAtalho, Produto } from '../../types'
import type { CobrancaStripe } from '../../types/externos'
import type { RegrasVenda } from '../../utils/desconto'
import { formatarMoeda } from '../../utils/formatadores'
import type { Retomada } from '../../utils/retomada'
import { ConsultaPreco } from '../layout/ConsultaPreco'
import { AvisoChat } from '../layout/AvisoChat'
import { Leitura } from '../layout/Leitura'
import { CobrancaStripeModal } from '../stripe/CobrancaStripeModal'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { Botao, Confirmacao } from '../ui'
import { JanelasDaVenda, LiberarDesconto } from '../vendas/JanelasDaVenda'
import {
  JanelaCliente,
  JanelaDesconto,
  JanelaPagamento,
  JanelaQuantidade,
  JanelaRetomar,
} from './Janelas'
import { CobrancaNoPdv } from './CobrancaNoPdv'
import { formatarQuantidade } from '../../utils/quantidade'

type Janela = 'quantidade' | 'desconto' | 'cliente' | 'pagamento' | 'retomar' | 'cancelar' | 'sair' | 'combo'

interface TelaPdvProps {
  regras: RegrasVenda
  retomada?: Retomada
  podeGuardar: boolean
  aoRecomecar: () => void
  aoRetomar: (id: number) => void
  aoRegistrar: (id: number) => void
}

const focarBusca = () => document.querySelector<HTMLInputElement>('#pdv-busca input')?.focus()
/** Nenhuma janela por cima: os atalhos da venda podem agir. */
const livre = () => !document.querySelector('dialog[open]')

export function TelaPdv({
  regras,
  retomada,
  podeGuardar,
  aoRecomecar,
  aoRetomar,
  aoRegistrar,
}: TelaPdvProps) {
  const [janela, setJanela] = useState<Janela>()
  const [selecionado, setSelecionado] = useState<number>()
  const [cobranca, setCobranca] = useState<CobrancaStripe>()
  const [vendoCobranca, setVendoCobranca] = useState(false)
  const venda = useVenda({
    regras,
    retomada,
    aoRegistrar: (id) => {
      // A venda já está gravada: falhar aqui só deixa a cobrança sem o número dela.
      if (cobranca && cobranca.situacao !== 'CANCELADA') {
        ligarCobrancaAVenda(cobranca.id, id).catch(() => {})
      }
      aoRegistrar(id)
    },
    aoGuardar: podeGuardar ? aoRecomecar : undefined,
    aoPedirFinalizar: () => {
      if (venda.senha || venda.confirmando || vendoCobranca) return
      if (janela === 'pagamento') confirmarPagamento()
      else if (livre()) abrirPagamento()
    },
  })
  const { itens } = venda
  const item = itens.find((i) => i.produtoId === selecionado) ?? itens.at(-1)
  const { tecla } = useAtalhos()
  const { sessao } = useAuth()
  const { empresas, empresaId } = useLocal()
  const empresa = empresas.find(({ id }) => id === empresaId)?.nome
  const { logo } = use(AparenciaContext)
  const navegar = useNavigate()
  const { pode } = useAcesso()

  function fechar() {
    setJanela(undefined)
    // Depois de a janela devolver o foco a quem a abriu.
    setTimeout(focarBusca)
  }

  function abrirPagamento() {
    if (itens.length > 0) setJanela('pagamento')
    else venda.marcarTentativa()
  }

  function confirmarPagamento() {
    if (venda.salvando || venda.tributos.calculando) return
    if (venda.podeFinalizar) void venda.finalizar()
    else venda.marcarTentativa()
  }

  /** A venda descartada não deixa um link aceitando pagamento. */
  function descartarCobranca() {
    if (cobranca?.situacao === 'PENDENTE') cancelarCobranca(cobranca.id).catch(() => {})
    setCobranca(undefined)
  }

  function adicionar(produto: Produto) {
    venda.adicionar(produto)
    setSelecionado(produto.id)
  }

  function remover() {
    if (item) venda.remover(item.produtoId)
  }

  const comando = (acao: () => void) => () => {
    if (livre()) acao()
  }
  const comItem = (acao: () => void) => comando(() => item && acao())

  const acoes: [AcaoAtalho, string, () => void, boolean][] = [
    ['PDV_BUSCAR', 'Buscar produto', comando(() => focarBusca()), false],
    ['PDV_QUANTIDADE', 'Quantidade', comItem(() => setJanela('quantidade')), !item],
    ['PDV_DESCONTO', 'Desconto', comItem(() => setJanela('desconto')), !item],
    ['PDV_CLIENTE', 'Cliente e entrega', comando(() => setJanela('cliente')), false],
    ['PDV_REMOVER_ITEM', 'Cancelar item', comItem(remover), !item],
    [
      'PDV_CANCELAR_VENDA',
      'Cancelar pedido de venda',
      comItem(() => setJanela('cancelar')),
      !item,
    ],
  ]
  if (podeGuardar) {
    acoes.push(
      ['VENDA_ESPERA', 'Deixar em espera', comando(() => void venda.guardar()), !item],
      ['PDV_RETOMAR', 'Retomar pedido de venda', comando(() => setJanela('retomar')), false],
    )
  }

  // O F8 já é tratado em useVenda.
  useAtalho(tecla('PDV_BUSCAR'), acoes[0][2])
  useAtalho(tecla('PDV_QUANTIDADE'), acoes[1][2])
  useAtalho(tecla('PDV_DESCONTO'), acoes[2][2])
  useAtalho(tecla('PDV_CLIENTE'), acoes[3][2])
  useAtalho(tecla('PDV_REMOVER_ITEM'), acoes[4][2])
  useAtalho(tecla('PDV_CANCELAR_VENDA'), acoes[5][2])
  useAtalho(tecla('PDV_RETOMAR'), comando(() => podeGuardar && setJanela('retomar')))

  useEffect(() => {
    function aoTeclar(evento: KeyboardEvent) {
      if (!livre() || evento.ctrlKey || evento.altKey || evento.metaKey) return
      const alvo = evento.target as HTMLElement
      if (evento.key === 'ArrowUp' || evento.key === 'ArrowDown') {
        if (!item) return
        evento.preventDefault()
        const passo = evento.key === 'ArrowUp' ? -1 : 1
        const indice = itens.indexOf(item) + passo
        setSelecionado(itens[Math.min(itens.length - 1, Math.max(0, indice))].produtoId)
      } else if (evento.key.length === 1 && evento.key !== ' ' && alvo.tagName !== 'INPUT') {
        // O leitor de código de barras digita onde o foco estiver: leva para a busca.
        focarBusca()
      }
    }
    window.addEventListener('keydown', aoTeclar)
    return () => window.removeEventListener('keydown', aoTeclar)
  }, [item, itens])

  return (
    <div className="flex h-dvh flex-col bg-fundo">
      <header className="flex flex-wrap items-center gap-x-4 gap-y-1 border-t-6 border-b border-t-barra border-b-borda bg-superficie px-4 py-2">
        {logo && (
          <span className="rounded-md bg-barra p-1">
            <img src={logo} alt="" className="max-h-8 max-w-32 object-contain" />
          </span>
        )}
        <h1 className="text-lg font-bold">PDV</h1>
        <p className="min-w-0 flex-1 truncate text-sm text-texto-suave">
          {[empresa, sessao?.nome].filter(Boolean).join(' · ')}
        </p>
        {regras.caixaFechado && (
          <p role="status" className="text-sm font-semibold text-aviso-texto">
            Caixa fechado: a venda fica fora do caixa.
          </p>
        )}
        <AvisoChat semLink />
        <ConsultaPreco grande />
        {pode('/tela-cliente') && (
          <Botao variante="discreto" onClick={abrirTelaCliente}>
            Tela do cliente
          </Botao>
        )}
        <Botao variante="discreto" disabled={itens.length === 0} onClick={() => setJanela('combo')}>
          Combo na hora
        </Botao>
        <Leitura />
        <Botao
          variante="discreto"
          onClick={() => {
            if (document.fullscreenElement) void document.exitFullscreen()
            else void document.documentElement.requestFullscreen()
          }}
        >
          <Expand aria-hidden className="size-4" /> Tela cheia
        </Botao>
        <Botao
          variante="secundario"
          onClick={() => (itens.length > 0 ? setJanela('sair') : navegar('/dashboard'))}
        >
          <LogOut aria-hidden className="size-4" /> Sair do PDV
        </Botao>
      </header>

      <main className="grid min-h-0 flex-1 gap-3 p-3 max-lg:overflow-y-auto lg:grid-cols-[1fr_28rem]">
        <section aria-label="Itens do pedido de venda" className="flex min-h-0 flex-col gap-3">
          <div id="pdv-busca" className="rounded-lg border border-borda bg-superficie p-3">
            <BuscaProduto rotulo={`Produto (${tecla('PDV_BUSCAR')})`} autoFocus aoEscolher={adicionar} />
          </div>
          {retomada && retomada.fora.length > 0 && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Ficaram de fora por estarem inativos: {retomada.fora.join(', ')}.
            </p>
          )}
          <ListaItens
            itens={itens}
            selecionado={item?.produtoId}
            aoSelecionar={(id) => {
              setSelecionado(id)
              focarBusca()
            }}
          />
          <SugestoesLeveJunto produtos={itens.map((i) => i.produtoId)} aoAdicionar={adicionar} />
        </section>

        <aside className="flex min-h-0 flex-col gap-3 overflow-y-auto rounded-lg border border-borda bg-superficie p-4">
          {item ? (
            <ItemEmDestaque key={item.produtoId} item={item} />
          ) : (
            <p className="py-10 text-center text-lg text-texto-suave">Caixa livre</p>
          )}
          <div className="border-t border-borda pt-3">
            <p className="text-sm text-texto-suave">
              {formatarQuantidade(venda.unidades)} {venda.unidades === 1 ? 'unidade' : 'unidades'}
              {venda.cliente && ` · ${venda.cliente.nome}`}
              {venda.entrega && ' · com entrega'}
            </p>
            {venda.desconto.valor > 0 && (
              <p className="text-base">Desconto {formatarMoeda(venda.desconto.valor)}</p>
            )}
            <p className="text-sm font-semibold uppercase">Total</p>
            <p role="status" className="text-6xl font-bold text-destaque tabular-nums">
              {formatarMoeda(itens.length > 0 ? venda.total : 0)}
            </p>
            {venda.desconto.erro && (
              <p role="alert" className="text-sm font-medium text-erro-texto">
                {venda.desconto.erro}
              </p>
            )}
          </div>
          <LiberarDesconto limite={venda.limite} />
          <LucroNaHora
            desconto={venda.desconto.porItem ? 0 : venda.desconto.valor}
            itens={itens.map((i) => ({
              produtoId: i.produtoId,
              quantidade: i.quantidade,
              preco: i.precoUnitario,
              desconto: venda.desconto.porItem ? descontoUnitario(i) : 0,
            }))}
          />
          <div className="mt-auto grid grid-cols-2 gap-2">
            {acoes.map(([acao, nome, executar, desligado]) => (
              <Botao
                key={acao}
                variante="secundario"
                className="min-h-14 flex-col gap-0"
                disabled={desligado}
                onClick={executar}
              >
                <span>{nome}</span>
                <span className="text-xs opacity-70">{tecla(acao)}</span>
              </Botao>
            ))}
          </div>
          {/* Com letras maiores a coluna rola, e o Finalizar fica à vista. */}
          <div className="sticky -bottom-4 -mt-1 -mb-4 bg-superficie pt-1 pb-4">
            <Botao
              className="min-h-16 w-full text-xl"
              disabled={itens.length === 0}
              onClick={abrirPagamento}
            >
              Finalizar ({tecla('VENDA_FINALIZAR')})
            </Botao>
          </div>
        </aside>
      </main>

      {janela === 'combo' && (
        <JanelaCombo
          itens={itens}
          porItem={venda.desconto.porItem}
          aoFechar={fechar}
          aoAplicar={(combo) => {
            venda.aplicarCombo(combo)
            fechar()
          }}
        />
      )}
      {janela === 'quantidade' && item && (
        <JanelaQuantidade
          item={item}
          aoFechar={fechar}
          aoMudar={(quantidade) => {
            fechar()
            venda.mudarItem(item.produtoId, { quantidade })
          }}
        />
      )}
      {janela === 'desconto' && item && (
        <JanelaDesconto venda={venda} regras={regras} item={item} aoFechar={fechar} />
      )}
      {janela === 'cliente' && (
        <JanelaCliente venda={venda} podeGuardar={podeGuardar} aoFechar={fechar} />
      )}
      {janela === 'pagamento' && (
        <JanelaPagamento
          venda={venda}
          aoConfirmar={confirmarPagamento}
          aoFechar={fechar}
          cobranca={
            <CobrancaNoPdv
              valor={Math.round((venda.total - venda.pagamento.creditoUsado) * 100) / 100}
              cobranca={cobranca}
              aoCobrar={(nova) => {
                setCobranca(nova)
                setVendoCobranca(true)
              }}
              aoVer={() => setVendoCobranca(true)}
            />
          }
        />
      )}
      {vendoCobranca && cobranca && (
        <CobrancaStripeModal cobranca={cobranca} aoMudar={setCobranca} aoFechar={() => setVendoCobranca(false)} />
      )}
      {janela === 'retomar' && (
        <JanelaRetomar
          temItens={itens.length > 0}
          aoFechar={fechar}
          aoRetomar={(id) => {
            fechar()
            aoRetomar(id)
          }}
        />
      )}
      <Confirmacao
        aberto={janela === 'cancelar'}
        titulo="Cancelar o pedido de venda aberto"
        mensagem="Os itens saem da tela. Nada foi vendido."
        textoConfirmar="Cancelar pedido de venda"
        perigo
        aoCancelar={fechar}
        aoConfirmar={() => {
          fechar()
          descartarCobranca()
          venda.cancelar(aoRecomecar)
        }}
      />
      <Confirmacao
        aberto={janela === 'sair'}
        titulo="Sair do PDV"
        mensagem={
          retomada
            ? 'O pedido de venda continua em espera como estava; o que mudou agora não é guardado.'
            : 'O pedido de venda aberto será perdido. Para guardá-lo, use Deixar em espera.'
        }
        textoConfirmar="Sair"
        perigo
        aoCancelar={fechar}
        aoConfirmar={() => {
          fechar()
          descartarCobranca()
          // A venda que veio da espera continua lá: sair não a descarta.
          if (retomada) navegar('/dashboard')
          else venda.cancelar(() => navegar('/dashboard'))
        }}
      />
      <JanelasDaVenda venda={venda} />
    </div>
  )
}

function ListaItens({
  itens,
  selecionado,
  aoSelecionar,
}: {
  itens: ItemCarrinho[]
  selecionado?: number
  aoSelecionar: (id: number) => void
}) {
  // O item escolhido continua à vista numa venda comprida.
  const mostrar = useCallback((linha: HTMLTableRowElement | null) => {
    linha?.scrollIntoView({ block: 'nearest' })
  }, [])

  return (
    <div className="min-h-40 flex-1 overflow-y-auto rounded-lg border border-borda bg-superficie">
      <table className="w-full text-base">
        <caption className="sr-only">Itens do pedido de venda aberto</caption>
        <thead className="sticky top-0 bg-rebaixado text-left text-sm">
          <tr>
            <th className="px-3 py-2">Produto</th>
            <th className="px-3 py-2 text-right">Qtd.</th>
            <th className="px-3 py-2 text-right">Preço</th>
            <th className="px-3 py-2 text-right">Total</th>
          </tr>
        </thead>
        <tbody>
          {itens.map((item) => {
            const escolhido = item.produtoId === selecionado
            return (
              <tr
                key={item.produtoId}
                ref={escolhido ? mostrar : undefined}
                aria-selected={escolhido}
                onClick={() => aoSelecionar(item.produtoId)}
                className={`cursor-pointer border-t border-borda ${escolhido ? 'bg-realce font-semibold' : ''}`}
              >
                <td className="px-3 py-2">
                  <button type="button" className="text-left">
                    {item.nome}
                  </button>
                  {passaDoEstoque(item) && (
                    <span role="alert" className="block text-sm font-semibold text-erro-texto">
                      Estoque insuficiente: {formatarQuantidade(item.estoque ?? 0)} em estoque
                    </span>
                  )}
                </td>
                <td className="px-3 py-2 text-right tabular-nums">{formatarQuantidade(item.quantidade)}</td>
                <td className="px-3 py-2 text-right tabular-nums">
                  {formatarMoeda(item.precoUnitario)}
                </td>
                <td className="px-3 py-2 text-right tabular-nums">
                  {formatarMoeda(totalNoCarrinho(item))}
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
      {itens.length === 0 && (
        <p className="p-6 text-center text-texto-suave">
          Leia o código de barras ou busque um produto para começar.
        </p>
      )}
    </div>
  )
}

function ItemEmDestaque({ item }: { item: ItemCarrinho }) {
  const consultar = useCallback(() => buscarFotoProduto(item.produtoId), [item.produtoId])
  const { dados: foto } = useConsulta(consultar)

  return (
    <div className="flex flex-col items-center gap-2 text-center">
      {foto ? (
        <img
          src={foto}
          alt={`Foto de ${item.nome}`}
          className="h-44 w-full rounded-md bg-white object-contain"
        />
      ) : (
        <div className="flex h-24 w-full items-center justify-center rounded-md bg-rebaixado text-sm text-texto-suave">
          Sem foto
        </div>
      )}
      <p className="text-2xl font-semibold">{item.nome}</p>
      <p className="text-xl tabular-nums">
        {formatarQuantidade(item.quantidade)} x {formatarMoeda(item.precoUnitario)}
      </p>
    </div>
  )
}

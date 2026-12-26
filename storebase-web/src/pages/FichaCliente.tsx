import { BotaoHistorico } from '../components/historico/BotaoHistorico'
import { useRecente } from '../hooks/useRecente'
import { Contact, HandCoins, MessageCircle, Pencil, ShoppingCart, Wallet } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { BuscaCliente } from '../components/clientes/BuscaCliente'
import { CreditoModal } from '../components/clientes/CreditoModal'
import { FormularioCliente } from '../components/clientes/FormularioCliente'
import { ResumoCliente } from '../components/clientes/ResumoCliente'
import {
  AreaTexto,
  Botao,
  Cartao,
  Carregando,
  type Coluna,
  Etiqueta,
  type TomEtiqueta,
  type Indicador,
  Indicadores,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { LinksEndereco } from '../components/integracoes/LinksEndereco'
import { useAcesso } from '../hooks/useAcesso'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { baixarContato } from '../services/integracoes'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { useParametro } from '../hooks/useParametro'
import { buscarFicha, salvarObservacoes } from '../services/fichaClientes'
import type { ContaReceber, FichaCliente as Ficha, MovimentoCredito, Venda } from '../types'
import { origemCredito } from '../utils/credito'
import { formatarDocumento } from '../utils/documento'
import { descreverConta, etiquetaConta } from '../utils/financeiro'
import {
  formatarCodigo,
  formatarData,
  formatarDataHora,
  formatarMoeda,
  formatarTelefone,
} from '../utils/formatadores'
import { SITUACOES_ORDEM } from '../utils/ordem'
import { textoPagamento } from '../utils/pagamento'
import { numeroWhatsApp } from '../utils/whatsapp'
import { formatarQuantidade } from '../utils/quantidade'

const CLASSE_LINK = 'font-medium underline'

/** O status do orçamento como está no banco. */
const SITUACAO_ORCAMENTO: Record<string, { tom: TomEtiqueta; texto: string }> = {
  aberto: { tom: 'info', texto: 'Aberto' },
  convertido: { tom: 'sucesso', texto: 'Convertido em pedido de venda' },
  perdido: { tom: 'neutro', texto: 'Não fechou' },
}

/** Tudo sobre um cliente numa tela só. */
export function FichaCliente() {
  const id = Number(useParametro('cliente'))
  useRecente('CLIENTE', id || null)
  const [, setParametros] = useSearchParams()
  const navegar = useNavigate()

  if (!id) {
    return (
      <Cartao titulo="Escolha o cliente">
        <BuscaCliente autoFocus aoEscolher={(cliente) => setParametros({ cliente: String(cliente.id) })} />
        <p className="mt-3 text-sm">
          <button type="button" className={CLASSE_LINK} onClick={() => navegar('/clientes')}>
            Ver a lista de clientes
          </button>
        </p>
      </Cartao>
    )
  }
  return <Conteudo key={id} id={id} />
}

function Conteudo({ id }: { id: number }) {
  const consultar = useCallback(() => buscarFicha(id), [id])
  const { dados, falhou, recarregar } = useConsulta(consultar)

  if (!dados) {
    if (!falhou) return <Carregando />
    return (
      <Vazio
        titulo="Não foi possível abrir a ficha"
        acao={
          <Botao variante="secundario" onClick={recarregar}>
            Tentar novamente
          </Botao>
        }
      />
    )
  }
  return <Dados ficha={dados} recarregar={recarregar} />
}

function Dados({ ficha, recarregar }: { ficha: Ficha; recarregar: () => void }) {
  const { cliente, resumo, compras, contas, credito, orcamentos, ordens } = ficha
  const { pode } = useAcesso()
  const { nomeForma } = useFormasPagamento()
  const [editando, setEditando] = useState(false)
  const [creditoAberto, setCreditoAberto] = useState(false)
  const [venda, setVenda] = useState<number>()
  const [observacoes, setObservacoes] = useState(cliente.observacoes ?? '')
  const [salvando, setSalvando] = useState(false)
  const whatsapp = numeroWhatsApp(cliente)
  const integracoes = useIntegracoes()
  const abertas = contas?.filter((conta) => conta.saldo > 0 && !conta.cancelada)

  async function anotar() {
    setSalvando(true)
    try {
      await salvarObservacoes(cliente.id, observacoes)
      toast.success('Observações salvas.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const indicadores: Indicador[] = [
    {
      nome: 'Total comprado',
      valor: formatarMoeda(resumo.totalComprado),
      detalhe:
        `${resumo.compras} ${resumo.compras === 1 ? 'compra' : 'compras'}` +
        (resumo.ultimaCompra ? `, a última em ${formatarData(resumo.ultimaCompra)}` : ''),
    },
    ...(resumo.emAberto === null || resumo.vencido === null
      ? []
      : [
          {
            nome: 'Deve',
            valor: formatarMoeda(resumo.emAberto),
            tom: resumo.emAberto > 0 ? ('aviso' as const) : undefined,
          },
          {
            nome: 'Vencido',
            valor: formatarMoeda(resumo.vencido),
            tom: resumo.vencido > 0 ? ('erro' as const) : undefined,
          },
        ]),
    {
      nome: 'Crédito na loja',
      valor: formatarMoeda(resumo.saldoCredito),
      detalhe:
        resumo.limiteCredito === null
          ? 'Sem limite definido'
          : `Limite de ${formatarMoeda(resumo.limiteCredito)}`,
    },
  ]

  const colunasCompras: Coluna<Venda>[] = [
    {
      titulo: 'Pedido de venda',
      celula: (linha) =>
        pode('/vendas') ? (
          <button type="button" className={CLASSE_LINK} onClick={() => setVenda(linha.id)}>
            {formatarCodigo(linha.id)}
          </button>
        ) : (
          formatarCodigo(linha.id)
        ),
    },
    { titulo: 'Data', celula: (linha) => formatarData(linha.data) },
    {
      titulo: 'Itens',
      celula: (linha) => linha.itens.map((item) => `${formatarQuantidade(item.quantidade)}x ${item.nomeProduto}`).join(', '),
    },
    { titulo: 'Pagamento', celula: (linha) => textoPagamento(linha, nomeForma) },
    {
      titulo: 'Total',
      numerica: true,
      celula: (linha) =>
        linha.cancelada ? <Etiqueta tom="erro">Cancelada</Etiqueta> : formatarMoeda(linha.total),
    },
    {
      titulo: 'Devolvido',
      numerica: true,
      celula: (linha) => (linha.valorDevolvido > 0 ? formatarMoeda(linha.valorDevolvido) : '-'),
    },
  ]

  const colunasContas: Coluna<ContaReceber>[] = [
    { titulo: 'Conta', celula: descreverConta },
    { titulo: 'Vencimento', celula: (conta) => formatarData(conta.vencimento) },
    {
      titulo: 'Situação',
      celula: (conta) => {
        const { texto, tom } = etiquetaConta(conta)
        return <Etiqueta tom={tom}>{texto}</Etiqueta>
      },
    },
    { titulo: 'Valor', numerica: true, celula: (conta) => formatarMoeda(conta.valor) },
    { titulo: 'Falta', numerica: true, celula: (conta) => formatarMoeda(conta.saldo) },
  ]

  const colunasCredito: Coluna<MovimentoCredito>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
    { titulo: 'Movimento', celula: origemCredito },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
  ]

  const contato = [
    cliente.celular && formatarTelefone(cliente.celular),
    cliente.telefone && formatarTelefone(cliente.telefone),
    cliente.email,
  ].filter(Boolean)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h2 className="text-xl font-bold">
              <span className="tabular-nums text-texto-suave">{formatarCodigo(cliente.id)}</span>{' '}
              {cliente.nome}
              {!cliente.ativo && <span className="ml-2 text-sm text-erro-texto">(excluído)</span>}
            </h2>
            <p className="text-sm text-texto-suave">
              {[cliente.cpf && formatarDocumento(cliente.cpf), ...contato].filter(Boolean).join(' · ')}
            </p>
            {cliente.endereco && (
              <p className="flex flex-wrap items-center gap-1 text-sm text-texto-suave">
                {cliente.endereco}
                {integracoes?.mapas && <LinksEndereco endereco={cliente.endereco} alvo={cliente.nome} />}
              </p>
            )}
            {cliente.dataNascimento && (
              <p className="text-sm text-texto-suave">Nascimento: {formatarData(cliente.dataNascimento)}</p>
            )}
            <div className="mt-1">
              <ResumoCliente id={cliente.id} />
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            {cliente.ativo && pode('/vendas/nova') && (
              <Link
                to={`/vendas/nova?cliente=${cliente.id}`}
                className="inline-flex min-h-10 items-center gap-2 rounded-md bg-primaria px-4 py-2 text-sm font-medium text-white hover:bg-primaria-forte"
              >
                <ShoppingCart aria-hidden className="size-4" /> Novo pedido de venda
              </Link>
            )}
            {pode('/receber') && !!abertas?.length && (
              <Link
                to={`/receber?busca=${encodeURIComponent(cliente.nome)}`}
                className="inline-flex min-h-10 items-center gap-2 rounded-md border border-borda-campo px-4 py-2 text-sm font-medium hover:bg-realce"
              >
                <HandCoins aria-hidden className="size-4" /> Receber
              </Link>
            )}
            {integracoes?.contatos && (
              <Botao variante="secundario" onClick={() => void baixarContato('cliente', cliente.id)}>
                <Contact aria-hidden className="size-4" /> Salvar contato
              </Botao>
            )}
            {whatsapp && (
              <a
                href={`https://wa.me/${whatsapp}`}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex min-h-10 items-center gap-2 rounded-md border border-borda-campo px-4 py-2 text-sm font-medium hover:bg-realce"
              >
                <MessageCircle aria-hidden className="size-4" /> WhatsApp
              </a>
            )}
            <Botao variante="secundario" onClick={() => setCreditoAberto(true)}>
              <Wallet aria-hidden className="size-4" /> Crédito
            </Botao>
            <BotaoHistorico tipo="CLIENTE" id={cliente.id} nome={cliente.nome} />
            <Botao variante="secundario" onClick={() => setEditando(true)}>
              <Pencil aria-hidden className="size-4" /> Editar
            </Botao>
          </div>
        </div>
      </Cartao>

      <Indicadores itens={indicadores} />

      <Cartao titulo="Observações">
        <AreaTexto
          rotulo="Anotações internas"
          dica="Só quem usa o sistema vê. Não saem no comprovante."
          rows={3}
          maxLength={4000}
          value={observacoes}
          onChange={(evento) => setObservacoes(evento.target.value)}
        />
        <div className="mt-2 flex justify-end">
          <Botao
            variante="secundario"
            carregando={salvando}
            disabled={observacoes === (cliente.observacoes ?? '')}
            onClick={anotar}
          >
            Salvar observações
          </Botao>
        </div>
      </Cartao>

      <Cartao titulo="Compras">
        <TabelaPaginada
          legenda="Compras do cliente"
          colunas={colunasCompras}
          linhas={compras}
          chave={(linha) => linha.id}
          vazio={<Vazio titulo="Nenhuma compra registrada" />}
        />
      </Cartao>

      {abertas && (
        <Cartao titulo="Contas em aberto">
          <TabelaPaginada
            legenda="Contas em aberto"
            colunas={colunasContas}
            linhas={abertas}
            chave={(conta) => conta.id}
            vazio={<Vazio titulo="Não deve nada" />}
          />
        </Cartao>
      )}

      {ordens && (
        <Cartao titulo="Ordens de serviço">
          <TabelaPaginada
            legenda="Ordens de serviço do cliente"
            colunas={[
              {
                titulo: 'Ordem',
                celula: (ordem) =>
                  pode('/ordens-servico') ? (
                    <Link className={CLASSE_LINK} to={`/ordens-servico?abrir=${ordem.id}`}>
                      {formatarCodigo(ordem.id)}
                    </Link>
                  ) : (
                    formatarCodigo(ordem.id)
                  ),
              },
              { titulo: 'Aberta em', celula: (ordem) => formatarData(ordem.abertaEm) },
              { titulo: 'Equipamento', celula: (ordem) => ordem.equipamento },
              {
                titulo: 'Situação',
                celula: (ordem) => (
                  <Etiqueta tom={SITUACOES_ORDEM[ordem.status].tom}>
                    {SITUACOES_ORDEM[ordem.status].texto}
                  </Etiqueta>
                ),
              },
              { titulo: 'Total', numerica: true, celula: (ordem) => formatarMoeda(ordem.total) },
            ]}
            linhas={ordens}
            chave={(ordem) => ordem.id}
            vazio={<Vazio titulo="Nenhuma ordem de serviço" />}
          />
        </Cartao>
      )}

      {orcamentos && (
        <Cartao titulo="Orçamentos">
          <TabelaPaginada
            legenda="Orçamentos do cliente"
            colunas={[
              {
                titulo: 'Orçamento',
                celula: (orcamento) =>
                  pode('/orcamentos') ? (
                    <Link className={CLASSE_LINK} to={`/orcamentos?busca=${formatarCodigo(orcamento.id)}`}>
                      {formatarCodigo(orcamento.id)}
                    </Link>
                  ) : (
                    formatarCodigo(orcamento.id)
                  ),
              },
              { titulo: 'Data', celula: (orcamento) => formatarData(orcamento.data) },
              {
                titulo: 'Situação',
                celula: (orcamento) => (
                  <Etiqueta tom={SITUACAO_ORCAMENTO[orcamento.status]?.tom ?? 'neutro'}>
                    {SITUACAO_ORCAMENTO[orcamento.status]?.texto ?? orcamento.status}
                  </Etiqueta>
                ),
              },
              { titulo: 'Total', numerica: true, celula: (orcamento) => formatarMoeda(orcamento.total) },
            ]}
            linhas={orcamentos}
            chave={(orcamento) => orcamento.id}
            vazio={<Vazio titulo="Nenhum orçamento" />}
          />
        </Cartao>
      )}

      <Cartao titulo="Movimentos de crédito">
        <TabelaPaginada
          legenda="Movimentos de crédito"
          colunas={colunasCredito}
          linhas={credito}
          chave={(movimento) => movimento.id}
          vazio={<Vazio titulo="Nenhum movimento de crédito" />}
        />
      </Cartao>

      {editando && (
        <FormularioCliente
          cliente={cliente}
          aoFechar={() => setEditando(false)}
          aoSalvar={() => {
            setEditando(false)
            recarregar()
          }}
        />
      )}
      {creditoAberto && (
        <CreditoModal cliente={cliente} aoFechar={() => setCreditoAberto(false)} aoMudar={recarregar} />
      )}
      {venda !== undefined && (
        <DetalheVendaModal
          id={venda}
          aoFechar={() => setVenda(undefined)}
          aoCancelarVenda={recarregar}
        />
      )}
    </div>
  )
}

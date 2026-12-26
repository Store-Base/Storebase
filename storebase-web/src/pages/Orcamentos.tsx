import { BotaoHistorico } from '../components/historico/BotaoHistorico'
import { useRecente } from '../hooks/useRecente'
import { registrarRecente } from '../services/recentes'
import { GitCompare,
  FileText,
  Pencil,
  Plus,
  Printer,
  RotateCcw,
  Send,
  ShoppingCart,
  ThumbsDown,
  Trash2,
} from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { OpcoesImpressao } from '../components/documentos/OpcoesImpressao'
import { EnviarModal } from '../components/envio/EnviarModal'
import { ConverterOrcamento, type OpcoesConversao } from '../components/orcamentos/ConverterOrcamento'
import { FormularioOrcamento } from '../components/orcamentos/FormularioOrcamento'
import { NaoFechouModal } from '../components/orcamentos/NaoFechouModal'
import { VersoesModal } from '../components/orcamentos/VersoesModal'
import { useRegimeCaixa } from '../hooks/useRegimeCaixa'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useParametro } from '../hooks/useParametro'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { conteudoDoOrcamento } from '../utils/pdf/documentos'
import { buscarCliente } from '../services/clientes'
import { buscarRegrasVenda } from '../services/configuracaoVenda'
import {
  buscarOrcamento,
  converterOrcamento,
  excluirOrcamento,
  listarOrcamentos,
} from '../services/orcamentos'
import { reabrirOrcamento } from '../services/vendaPerdida'
import type { Orcamento } from '../types'
import { combinaComBusca } from '../utils/busca'
import type { RegrasVenda } from '../utils/desconto'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { paginar } from '../utils/pagina'

type Situacao = 'aberto' | 'vencido' | 'convertido' | 'perdido'

/** Depois de convertido, o vencimento não importa mais. */
function situacaoDe(orcamento: Orcamento): Situacao {
  if (orcamento.status === 'FECHADO') return 'convertido'
  if (orcamento.status === 'PERDIDO') return 'perdido'
  return orcamento.vencido ? 'vencido' : 'aberto'
}

const ETIQUETAS = {
  aberto: <Etiqueta tom="info">Aberto</Etiqueta>,
  vencido: <Etiqueta tom="erro">Vencido</Etiqueta>,
  convertido: <Etiqueta tom="sucesso">Convertido</Etiqueta>,
  perdido: <Etiqueta tom="neutro">Não fechou</Etiqueta>,
}

const buscarTodos = () => listarOrcamentos()

export function Orcamentos() {
  const [busca, setBusca] = useState(useParametro('busca'))
  const [situacao, setSituacao] = useState<Situacao | ''>('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  /** Sem orçamento, o formulário cria um novo. */
  const [formulario, setFormulario] = useState<{
    orcamento: Orcamento | null
    regras: RegrasVenda
  }>()
  const { pode } = useAcesso()
  const { nomeForma } = useFormasPagamento()
  const [aConverter, setAConverter] = useState<Orcamento>()
  const [saldoCredito, setSaldoCredito] = useState(0)
  const [aExcluir, setAExcluir] = useState<Orcamento>()
  const [aPerder, setAPerder] = useState<Orcamento>()
  const [comparando, setComparando] = useState<Orcamento>()
  const versoes = useRegimeCaixa().recursos?.versoesOrcamento ?? false
  const [aEnviar, setAEnviar] = useState<Orcamento>()
  const [aImprimir, setAImprimir] = useState<Orcamento>()
  useRecente('ORCAMENTO', aImprimir?.id ?? aEnviar?.id)
  const [ocupado, setOcupado] = useState(false)
  const { dados, carregando, falhou, recarregar } = useConsulta(buscarTodos)

  const encontrados = (dados ?? []).filter(
    (orcamento) =>
      (!situacao || situacaoDe(orcamento) === situacao) &&
      combinaComBusca(busca, orcamento.id, [orcamento.clienteNome]),
  )
  const { linhas, pagina, totalPaginas } = paginar(encontrados, paginaPedida)

  async function abrirFormulario(id?: number) {
    if (id) registrarRecente('ORCAMENTO', id).catch(() => {})
    try {
      const [orcamento, regras] = await Promise.all([
        id === undefined ? null : buscarOrcamento(id),
        buscarRegrasVenda(),
      ])
      setFormulario({ orcamento, regras })
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function executar(acao: () => Promise<string>, fechar: () => void) {
    setOcupado(true)
    try {
      toast.success(await acao())
      fechar()
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  /** O cliente do orçamento pode ter crédito para abater na venda. */
  async function abrirConversao(orcamento: Orcamento) {
    setSaldoCredito(0)
    try {
      if (orcamento.clienteId > 0) {
        setSaldoCredito((await buscarCliente(orcamento.clienteId)).saldoCredito)
      }
    } catch {
      // O http.ts já mostrou o aviso. A conversão segue sem o crédito.
    }
    setAConverter(orcamento)
  }

  function converter({ id }: Orcamento, { entrega, credito, impostosSomados }: OpcoesConversao) {
    return executar(async () => {
      const venda = await converterOrcamento(id, entrega, credito, impostosSomados)
      return `Orçamento convertido no pedido de venda ${formatarCodigo(venda.id)}.`
    }, () => setAConverter(undefined))
  }

  function reabrir({ id }: Orcamento) {
    return executar(async () => {
      await reabrirOrcamento(id)
      return 'Orçamento reaberto.'
    }, () => undefined)
  }

  function excluir({ id }: Orcamento) {
    return executar(async () => {
      await excluirOrcamento(id)
      return 'Orçamento excluído.'
    }, () => setAExcluir(undefined))
  }

  const colunas: Coluna<Orcamento>[] = [
    {
      titulo: 'Código',
      celula: (orcamento) => <span className="tabular-nums">{formatarCodigo(orcamento.id)}</span>,
    },
    {
      titulo: 'Data',
      celula: (orcamento) => orcamento.data && formatarData(orcamento.data),
    },
    {
      titulo: 'Cliente',
      celula: (orcamento) => <span className="font-medium">{orcamento.clienteNome}</span>,
    },
    { titulo: 'Itens', numerica: true, celula: (orcamento) => orcamento.itens.length },
    {
      titulo: 'Pagamento',
      celula: (orcamento) =>
        nomeForma(orcamento.formaPagamento) +
        (orcamento.parcelas > 1 ? ` em ${orcamento.parcelas}x` : ''),
    },
    { titulo: 'Total', numerica: true, celula: (orcamento) => formatarMoeda(orcamento.total) },
    {
      titulo: 'Vence em',
      celula: (orcamento) => orcamento.venceEm && formatarData(orcamento.venceEm),
    },
    {
      titulo: 'Situação',
      celula: (orcamento) => (
        <>
          {ETIQUETAS[situacaoDe(orcamento)]}
          {orcamento.motivoPerda && (
            <span className="mt-1 block text-xs text-texto-suave">
              {orcamento.motivoPerda}
              {orcamento.observacaoPerda && `: ${orcamento.observacaoPerda}`}
            </span>
          )}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: (orcamento) => {
        const atual = situacaoDe(orcamento)
        const alvo = `orçamento ${formatarCodigo(orcamento.id)}`
        const enviar = (
          <>
          <BotaoIcone
            icone={Printer}
            dica="Imprimir"
            alvo={alvo}
            onClick={() => setAImprimir(orcamento)}
          />
          <BotaoIcone
            icone={Send}
            dica="Imprimir ou enviar"
            alvo={alvo}
            onClick={() => setAEnviar(orcamento)}
          />
          </>
        )
        if (atual === 'convertido') return <div className="flex gap-1">{enviar}</div>
        const excluirBotao = (
          <BotaoIcone
            icone={Trash2}
            dica="Excluir"
            alvo={alvo}
            onClick={() => setAExcluir(orcamento)}
          />
        )
        if (atual === 'perdido') {
          return (
            <div className="flex gap-1">
              {enviar}
              <BotaoIcone
                icone={RotateCcw}
                dica="Reabrir"
                alvo={alvo}
                disabled={ocupado}
                onClick={() => void reabrir(orcamento)}
              />
              {excluirBotao}
            </div>
          )
        }
        return (
          <div className="flex gap-1">
            {enviar}
            {pode('/vendas') && (
              <BotaoIcone
                icone={ShoppingCart}
                dica={
                  atual === 'vencido'
                    ? 'Orçamento vencido: edite a validade para converter em pedido de venda'
                    : 'Converter em pedido de venda'
                }
                alvo={alvo}
                disabled={atual === 'vencido'}
                onClick={() => void abrirConversao(orcamento)}
              />
            )}
            {versoes && (
              <BotaoIcone
                icone={GitCompare}
                dica={`Versões (vale a ${orcamento.versao})`}
                alvo={alvo}
                onClick={() => setComparando(orcamento)}
              />
            )}
            <BotaoHistorico tipo="ORCAMENTO" id={orcamento.id} nome={alvo} icone />
            <BotaoIcone
              icone={Pencil}
              dica="Editar"
              alvo={alvo}
              onClick={() => void abrirFormulario(orcamento.id)}
            />
            <BotaoIcone
              icone={ThumbsDown}
              dica="Não fechou"
              alvo={alvo}
              onClick={() => setAPerder(orcamento)}
            />
            {excluirBotao}
          </div>
        )
      },
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Código ou cliente"
            value={busca}
            onChange={(evento) => {
              setBusca(evento.target.value)
              setPaginaPedida(0)
            }}
          />
        </div>
        <Selecao
          rotulo="Situação"
          textoVazio="Todas"
          opcoes={[
            { valor: 'aberto', texto: 'Abertos' },
            { valor: 'vencido', texto: 'Vencidos' },
            { valor: 'convertido', texto: 'Convertidos' },
            { valor: 'perdido', texto: 'Não fecharam' },
          ]}
          value={situacao}
          onChange={(evento) => {
            setSituacao(evento.target.value as Situacao | '')
            setPaginaPedida(0)
          }}
        />
        <Botao onClick={() => void abrirFormulario()}>
          <Plus aria-hidden className="size-4" /> Novo orçamento
        </Botao>
      </div>

      <Tabela
        ajustavel
        legenda="Orçamentos"
        colunas={colunas}
        linhas={linhas}
        chave={(orcamento) => orcamento.id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os orçamentos"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={FileText} titulo="Nenhum orçamento encontrado" />
          )
        }
      />
      {encontrados.some((orcamento) => situacaoDe(orcamento) === 'vencido') && (
        <p className="mt-3 text-sm text-texto-suave">
          Orçamento vencido não vira pedido de venda. Para converter, edite e aumente a validade.
        </p>
      )}
      {encontrados.length > 0 && (
        <Paginacao
          pagina={pagina}
          totalPaginas={totalPaginas}
          totalItens={encontrados.length}
          aoMudar={setPaginaPedida}
        />
      )}

      {formulario && (
        <FormularioOrcamento
          {...formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      {aPerder && (
        <NaoFechouModal
          orcamento={aPerder}
          aoFechar={() => setAPerder(undefined)}
          aoMarcar={() => {
            setAPerder(undefined)
            recarregar()
          }}
        />
      )}
      {comparando && (
        <VersoesModal
          orcamento={comparando}
          nomeForma={nomeForma}
          aoFechar={() => setComparando(undefined)}
          aoAprovar={() => {
            setComparando(undefined)
            recarregar()
          }}
        />
      )}
      {aConverter && (
        <ConverterOrcamento
          orcamento={aConverter}
          saldoCredito={saldoCredito}
          nomeForma={nomeForma}
          carregando={ocupado}
          aoCancelar={() => setAConverter(undefined)}
          aoConverter={(opcoes) => converter(aConverter, opcoes)}
        />
      )}
      {aImprimir && (
        <Modal
          aberto
          titulo={`Imprimir orçamento ${formatarCodigo(aImprimir.id)}`}
          aoFechar={() => setAImprimir(undefined)}
        >
          <OpcoesImpressao
            documento="orcamento"
            arquivo={`orcamento-${formatarCodigo(aImprimir.id)}`}
            personalizar="orcamento"
            conteudo={(modelo) =>
              conteudoDoOrcamento(aImprimir, nomeForma(aImprimir.formaPagamento), modelo.orcamento)
            }
          />
        </Modal>
      )}
      {aEnviar && (
        <EnviarModal
          tipo="orcamentos"
          id={aEnviar.id}
          clienteId={aEnviar.clienteId || null}
          total={aEnviar.total}
          gerar={async () =>
            (await import('../utils/pdf/montar')).montarDocumento((modelo) =>
              conteudoDoOrcamento(aEnviar, nomeForma(aEnviar.formaPagamento), modelo.orcamento),
            )
          }
          aoFechar={() => setAEnviar(undefined)}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir orçamento"
        mensagem={`O orçamento ${aExcluir ? formatarCodigo(aExcluir.id) : ''} de ${aExcluir?.clienteNome} é apagado e não volta.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && excluir(aExcluir)}
      />
    </Cartao>
  )
}

import { FileText, Pencil, Plus, ShoppingCart, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { FormularioOrcamento } from '../components/orcamentos/FormularioOrcamento'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Paginacao,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { buscarCliente } from '../services/clientes'
import { buscarRegrasVenda } from '../services/configuracaoVenda'
import {
  buscarOrcamento,
  converterOrcamento,
  excluirOrcamento,
  listarOrcamentos,
} from '../services/orcamentos'
import { buscarConfiguracaoTributaria } from '../services/tributos'
import type { Orcamento } from '../types'
import { combinaComBusca } from '../utils/busca'
import type { RegrasVenda } from '../utils/desconto'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { calcularPagamento, somarItens } from '../utils/pagamento'
import { paginar } from '../utils/pagina'

type Situacao = 'aberto' | 'vencido' | 'convertido'

/** Depois de convertido, o vencimento não importa mais. */
function situacaoDe(orcamento: Orcamento): Situacao {
  if (orcamento.status === 'FECHADO') return 'convertido'
  return orcamento.vencido ? 'vencido' : 'aberto'
}

const ETIQUETAS = {
  aberto: <Etiqueta tom="info">Aberto</Etiqueta>,
  vencido: <Etiqueta tom="erro">Vencido</Etiqueta>,
  convertido: <Etiqueta tom="sucesso">Convertido</Etiqueta>,
}

const buscarTodos = () => listarOrcamentos()

export function Orcamentos() {
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState<Situacao | ''>('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  /** Sem orçamento, o formulário cria um novo. */
  const [formulario, setFormulario] = useState<{
    orcamento: Orcamento | null
    regras: RegrasVenda
  }>()
  const { nomeForma } = useFormasPagamento()
  const [aConverter, setAConverter] = useState<Orcamento>()
  const [entrega, setEntrega] = useState(false)
  const [saldoCredito, setSaldoCredito] = useState(0)
  const [usarCredito, setUsarCredito] = useState(false)
  const [aExcluir, setAExcluir] = useState<Orcamento>()
  const [ocupado, setOcupado] = useState(false)
  const { dados, carregando, falhou, recarregar } = useConsulta(buscarTodos)
  const { dados: configuracao } = useConsulta(buscarConfiguracaoTributaria)

  const encontrados = (dados ?? []).filter(
    (orcamento) =>
      (!situacao || situacaoDe(orcamento) === situacao) &&
      combinaComBusca(busca, orcamento.id, [orcamento.clienteNome]),
  )
  const { linhas, pagina, totalPaginas } = paginar(encontrados, paginaPedida)

  async function abrirFormulario(id?: number) {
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
    setEntrega(false)
    setUsarCredito(false)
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

  const semJuros = aConverter ? somarItens(aConverter.itens) - (aConverter.desconto ?? 0) : 0
  const credito = Math.round(Math.min(saldoCredito, semJuros) * 100) / 100
  const comCredito =
    aConverter &&
    calcularPagamento(
      somarItens(aConverter.itens),
      aConverter.desconto ?? 0,
      aConverter.parcelas,
      aConverter.taxaJuros,
      credito,
    )

  function converter({ id }: Orcamento) {
    return executar(async () => {
      const venda = await converterOrcamento(id, entrega, usarCredito ? credito : 0)
      return `Orçamento convertido na venda ${formatarCodigo(venda.id)}.`
    }, () => setAConverter(undefined))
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
    { titulo: 'Situação', celula: (orcamento) => ETIQUETAS[situacaoDe(orcamento)] },
    {
      titulo: 'Ações',
      celula: (orcamento) => {
        const atual = situacaoDe(orcamento)
        if (atual === 'convertido') return null
        const alvo = `orçamento ${formatarCodigo(orcamento.id)}`
        return (
          <div className="flex gap-1">
            <BotaoIcone
              icone={ShoppingCart}
              dica={
                atual === 'vencido'
                  ? 'Orçamento vencido: edite a validade para converter em venda'
                  : 'Converter em venda'
              }
              alvo={alvo}
              disabled={atual === 'vencido'}
              onClick={() => void abrirConversao(orcamento)}
            />
            <BotaoIcone
              icone={Pencil}
              dica="Editar"
              alvo={alvo}
              onClick={() => void abrirFormulario(orcamento.id)}
            />
            <BotaoIcone
              icone={Trash2}
              dica="Excluir"
              alvo={alvo}
              onClick={() => setAExcluir(orcamento)}
            />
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
          Orçamento vencido não vira venda. Para converter, edite e aumente a validade.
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
      <Confirmacao
        aberto={aConverter !== undefined}
        titulo="Converter em venda"
        mensagem={
          aConverter
            ? `A venda para ${aConverter.clienteNome} sai com o total de ${formatarMoeda(aConverter.total)} em ${nomeForma(aConverter.formaPagamento)}${aConverter.parcelas > 1 ? `, ${aConverter.parcelas}x de ${formatarMoeda(aConverter.valorParcela)}` : ''}. O estoque é baixado e o orçamento não pode mais ser alterado.`
            : ''
        }
        textoConfirmar="Converter"
        carregando={ocupado}
        aoCancelar={() => setAConverter(undefined)}
        aoConfirmar={() => aConverter && converter(aConverter)}
      >
        {credito > 0 && comCredito && (
          <CaixaMarcar
            rotulo={`Usar ${formatarMoeda(credito)} do crédito do cliente`}
            dica={`A venda fica em ${formatarMoeda(comCredito.total)}, e faltam ${formatarMoeda(comCredito.total - credito)} para pagar.`}
            checked={usarCredito}
            onChange={(evento) => setUsarCredito(evento.target.checked)}
          />
        )}
        {configuracao?.reformaAtiva && (
          <CaixaMarcar
            rotulo="Venda com entrega"
            dica="Os tributos gravados seguem o município do cliente. Sem entrega, o da loja."
            checked={entrega}
            onChange={(evento) => setEntrega(evento.target.checked)}
          />
        )}
      </Confirmacao>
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

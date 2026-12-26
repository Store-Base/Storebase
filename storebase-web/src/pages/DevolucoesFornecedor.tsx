import { Eye, Plus, Undo2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { NfeDaDevolucao } from '../components/notas/NfeDaDevolucao'
import {
  AreaTexto,
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Modal,
  ResultadoConsulta,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { DicaConversao } from '../components/produtos/DicaConversao'
import { useConsulta } from '../hooks/useConsulta'
import { listarEntradas } from '../services/entradas'
import {
  disponivelDaEntrada,
  listarCreditosFornecedor,
  listarDevolucoesFornecedor,
  registrarDevolucaoFornecedor,
} from '../services/notas'
import type { DevolucaoFornecedor, DisponivelFornecedor, EntradaNota } from '../types'
import { combinaComBusca } from '../utils/busca'
import {
  formatarCodigo,
  formatarData,
  formatarDataHora,
  formatarMoeda,
} from '../utils/formatadores'
import { formatarQuantidade, lerQuantidade } from '../utils/quantidade'

/** O passo fica no endereço: ?nova escolhe a entrada, e ?entrada=12 abre a devolução dela. */
export function DevolucoesFornecedor() {
  const [parametros, setParametros] = useSearchParams()
  const [detalhe, setDetalhe] = useState<DevolucaoFornecedor>()
  const entradaId = Number(parametros.get('entrada'))
  const voltar = () => setParametros({})

  return (
    <>
      {entradaId > 0 ? (
        <Formulario
          key={entradaId}
          entradaId={entradaId}
          aoVoltar={voltar}
          aoRegistrar={(devolucao) => {
            setDetalhe(devolucao)
            voltar()
          }}
        />
      ) : parametros.has('nova') ? (
        <EscolhaEntrada
          aoEscolher={(id) => setParametros({ entrada: String(id) })}
          aoVoltar={voltar}
        />
      ) : (
        <Lista aoAbrir={setDetalhe} aoCriar={() => setParametros({ nova: '' })} />
      )}
      {detalhe && <Detalhe devolucao={detalhe} aoFechar={() => setDetalhe(undefined)} />}
    </>
  )
}

function EscolhaEntrada({
  aoEscolher,
  aoVoltar,
}: {
  aoEscolher: (id: number) => void
  aoVoltar: () => void
}) {
  const [busca, setBusca] = useState('')
  const { dados, carregando, falhou } = useConsulta(listarEntradas)
  const encontradas = (dados ?? []).filter((entrada) =>
    combinaComBusca(busca, entrada.id, [
      entrada.numero,
      entrada.fornecedor,
      entrada.chaveAcesso,
      ...entrada.itens.map(({ nome }) => nome),
    ]),
  )

  const colunas: Coluna<EntradaNota>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Entrada', celula: ({ dataEntrada }) => formatarData(dataEntrada) },
    { titulo: 'Nota', celula: ({ numero }) => numero },
    {
      titulo: 'Fornecedor',
      celula: ({ fornecedor }) => <span className="font-medium">{fornecedor}</span>,
    },
    { titulo: 'Total', numerica: true, celula: ({ valorTotal }) => formatarMoeda(valorTotal) },
    {
      titulo: 'Ações',
      celula: ({ id }) => (
        <Botao
          variante="secundario"
          aria-label={`Devolver: entrada ${formatarCodigo(id)}`}
          onClick={() => aoEscolher(id)}
        >
          <Undo2 aria-hidden className="size-4" /> Devolver
        </Botao>
      ),
    },
  ]

  return (
    <Cartao
      titulo="De qual entrada é a mercadoria?"
      acoes={
        <Botao variante="secundario" onClick={aoVoltar}>
          Voltar
        </Botao>
      }
    >
      <div className="mb-4 max-w-md">
        <Campo
          rotulo="Procurar entrada"
          type="search"
          autoFocus
          placeholder="Fornecedor, número, chave ou produto"
          value={busca}
          onChange={(evento) => setBusca(evento.target.value)}
        />
      </div>
      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Entradas para devolver"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio
            titulo={falhou ? 'Não foi possível carregar as entradas' : 'Nenhuma entrada encontrada'}
          />
        }
      />
    </Cartao>
  )
}

interface Acoes {
  aoVoltar: () => void
  aoRegistrar: (devolucao: DevolucaoFornecedor) => void
}

function Formulario({ entradaId, ...acoes }: Acoes & { entradaId: number }) {
  const consultar = useCallback(() => disponivelDaEntrada(entradaId), [entradaId])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(disponivel) => <ItensADevolver disponivel={disponivel} {...acoes} />}
    </ResultadoConsulta>
  )
}

type Item = DisponivelFornecedor['itens'][number]

const restante = (item: Item) =>
  Math.max(0, Math.min(item.quantidade - item.quantidadeDevolvida, item.estoque))

function ItensADevolver({
  disponivel,
  aoVoltar,
  aoRegistrar,
}: Acoes & { disponivel: DisponivelFornecedor }) {
  const [quantidades, setQuantidades] = useState<Record<number, string>>({})
  const [motivo, setMotivo] = useState('')
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const escolhidos = disponivel.itens.map((item) => {
    const quantidade = lerQuantidade(quantidades[item.itemEntradaId] || 0)
    return { item, quantidade }
  })
  const invalido = escolhidos.some(
    ({ item, quantidade }) =>
      !(quantidade >= 0) || quantidade > restante(item),
  )
  const pedidos = escolhidos.filter(({ quantidade }) => quantidade > 0)
  // Estimativa: o servidor é quem calcula o valor, pelo custo da entrada.
  const total = pedidos.reduce(
    (soma, { item, quantidade }) => soma + (item.valorTotal / item.quantidade) * quantidade,
    0,
  )

  async function registrar() {
    setSalvando(true)
    try {
      const devolucao = await registrarDevolucaoFornecedor({
        entradaId: disponivel.entradaId,
        motivo: motivo.trim(),
        itens: pedidos.map(({ item, quantidade }) => ({
          itemEntradaId: item.itemEntradaId,
          quantidade,
        })),
      })
      toast.success('Devolução ao fornecedor registrada.')
      aoRegistrar(devolucao)
    } catch {
      setSalvando(false)
      setConfirmando(false)
    }
  }

  const colunas: Coluna<(typeof escolhidos)[number]>[] = [
    {
      titulo: 'Produto',
      celula: ({ item }) => (
        <>
          <span className="font-medium">{item.nome}</span>
          <span className="block text-texto-suave">{item.codigo}</span>
          <DicaConversao produtoId={item.produtoId} />
        </>
      ),
    },
    {
      titulo: 'Recebidos',
      numerica: true,
      celula: ({ item }) => (
        <>
          {formatarQuantidade(item.quantidade)}
          {item.quantidadeDevolvida > 0 && (
            <span className="block text-xs text-texto-suave">
              {formatarQuantidade(item.quantidadeDevolvida)} já devolvidos
            </span>
          )}
        </>
      ),
    },
    { titulo: 'Em estoque', numerica: true, celula: ({ item }) => item.estoque },
    {
      titulo: 'Devolver',
      celula: ({ item, quantidade }) =>
        restante(item) === 0 ? (
          <span className="text-texto-suave">Nada a devolver</span>
        ) : (
          <div className="w-28">
            <Campo
              rotulo="Quantidade"
              aria-label={`Quantidade a devolver: ${item.nome}`}
              type="text" inputMode="decimal"
              placeholder="0"
              value={quantidades[item.itemEntradaId] ?? ''}
              erro={quantidade > restante(item) ? `No máximo ${formatarQuantidade(restante(item))}.` : undefined}
              onChange={(evento) =>
                setQuantidades({ ...quantidades, [item.itemEntradaId]: evento.target.value })
              }
            />
          </div>
        ),
    },
  ]

  return (
    <Cartao
      titulo={`Nota ${disponivel.numeroNota} de ${disponivel.fornecedor}`}
      acoes={
        <div className="flex gap-2">
          <Botao
            variante="secundario"
            onClick={() =>
              setQuantidades(
                Object.fromEntries(
                  disponivel.itens.map((item) => [
                    item.itemEntradaId,
                    String(restante(item) || ''),
                  ]),
                ),
              )
            }
          >
            Devolver tudo
          </Botao>
          <Botao variante="secundario" onClick={aoVoltar}>
            Voltar
          </Botao>
        </div>
      }
    >
      <p className="mb-4 text-sm text-texto-suave">
        Os produtos saem do estoque. O valor abate o que falta pagar desta entrada (
        {formatarMoeda(disponivel.aPagar)}) e a sobra vira crédito com o fornecedor.
      </p>
      <Tabela
        legenda="Itens da entrada"
        colunas={colunas}
        linhas={escolhidos}
        chave={({ item }) => item.itemEntradaId}
      />
      <div className="mt-4 flex flex-col gap-3">
        <AreaTexto
          rotulo="Motivo"
          maxLength={500}
          value={motivo}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
        <p className="text-right font-semibold tabular-nums">
          Total aproximado {formatarMoeda(total)}
        </p>
        <div className="flex justify-end">
          <Botao disabled={pedidos.length === 0 || invalido} onClick={() => setConfirmando(true)}>
            <Undo2 aria-hidden className="size-4" /> Registrar devolução
          </Botao>
        </div>
      </div>
      <Confirmacao
        aberto={confirmando}
        titulo="Registrar a devolução"
        mensagem="Os produtos saem do estoque e a conta a pagar muda. Não dá para desfazer."
        textoConfirmar="Registrar"
        carregando={salvando}
        aoConfirmar={() => void registrar()}
        aoCancelar={() => setConfirmando(false)}
      />
    </Cartao>
  )
}

function Lista({
  aoAbrir,
  aoCriar,
}: {
  aoAbrir: (devolucao: DevolucaoFornecedor) => void
  aoCriar: () => void
}) {
  const [busca, setBusca] = useState('')
  const { dados, carregando, falhou, recarregar } = useConsulta(listarDevolucoesFornecedor)
  const { dados: creditos } = useConsulta(listarCreditosFornecedor)
  const encontradas = (dados ?? []).filter((devolucao) =>
    combinaComBusca(busca, devolucao.id, [devolucao.fornecedor, devolucao.numeroNota]),
  )

  const colunas: Coluna<DevolucaoFornecedor>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
    {
      titulo: 'Fornecedor',
      celula: ({ fornecedor }) => <span className="font-medium">{fornecedor}</span>,
    },
    { titulo: 'Nota', celula: ({ numeroNota }) => numeroNota },
    {
      titulo: 'Abatido',
      numerica: true,
      celula: ({ valorAbatido }) => formatarMoeda(valorAbatido),
    },
    {
      titulo: 'Em crédito',
      numerica: true,
      celula: ({ valorCredito }) => formatarMoeda(valorCredito),
    },
    { titulo: 'Total', numerica: true, celula: ({ valorTotal }) => formatarMoeda(valorTotal) },
    {
      titulo: 'Ações',
      celula: (devolucao) => (
        <BotaoIcone
          icone={Eye}
          dica="Ver detalhes"
          alvo={`devolução ${formatarCodigo(devolucao.id)}`}
          onClick={() => aoAbrir(devolucao)}
        />
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Código, fornecedor ou número da nota"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao onClick={aoCriar}>
          <Plus aria-hidden className="size-4" /> Nova devolução
        </Botao>
      </div>
      {creditos && creditos.length > 0 && (
        <p className="mb-3 text-sm">
          Crédito a usar:{' '}
          {creditos.map((c) => `${c.fornecedor} ${formatarMoeda(c.saldo)}`).join('; ')}. Use em
          Baixa a pagar.
        </p>
      )}
      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Devoluções a fornecedor"
        colunas={colunas}
        linhas={encontradas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as devoluções"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Undo2} titulo="Nenhuma devolução encontrada" />
          )
        }
      />
    </Cartao>
  )
}

function Detalhe({
  devolucao,
  aoFechar,
}: {
  devolucao: DevolucaoFornecedor
  aoFechar: () => void
}) {
  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Devolução ao fornecedor ${formatarCodigo(devolucao.id)}`}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      <div className="flex flex-col gap-3">
        <p className="text-sm">
          {devolucao.fornecedor}, nota {devolucao.numeroNota}, {formatarDataHora(devolucao.data)},
          por {devolucao.funcionario}.{devolucao.motivo && ` Motivo: ${devolucao.motivo}`}
        </p>
        <Tabela
          legenda="Itens devolvidos"
          colunas={[
            { titulo: 'Produto', celula: (item) => item.nome },
            { titulo: 'Quantidade', numerica: true, celula: (item) => item.quantidade },
            { titulo: 'Valor', numerica: true, celula: (item) => formatarMoeda(item.valor) },
          ]}
          linhas={devolucao.itens}
          chave={(item) => item.itemEntradaId}
        />
        <p className="text-right font-semibold tabular-nums">
          Total {formatarMoeda(devolucao.valorTotal)}
        </p>
        <NfeDaDevolucao origem="devolucoes-fornecedor" id={devolucao.id} />
      </div>
    </Modal>
  )
}

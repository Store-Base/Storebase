import { ArrowLeftRight, Landmark, Pencil, Plus, Settings2, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { CamposAparencia } from '../components/bancos/CamposAparencia'
import { CartaoVisual } from '../components/bancos/Selo'
import { SeletorBanco } from '../components/bancos/SeletorBanco'
import { SelecaoTipo } from '../components/plano/SelecaoTipo'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  DatasPeriodo,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  buscarExtrato,
  excluirLancamento,
  lancarNaConta,
  listarContas,
  listarDestinos,
  salvarContaBancaria,
  salvarDestinos,
  transferirValor,
} from '../services/bancos'
import type { Periodo } from '../types'
import type { ContaBancaria, Destino, Movimento, TipoConta } from '../types/banco'
import { dataIso, erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const TIPOS: { valor: TipoConta; texto: string }[] = [
  { valor: 'CORRENTE', texto: 'Conta corrente' },
  { valor: 'POUPANCA', texto: 'Poupança' },
  { valor: 'PAGAMENTO', texto: 'Conta de pagamento' },
  { valor: 'APLICACAO', texto: 'Aplicação' },
]

type Janela = { conta?: ContaBancaria } | 'transferir' | 'lancar' | 'formas'

export function ContasBancarias() {
  const { dados: contas, carregando, falhou, recarregar } = useConsulta(listarContas)
  const [parametros, setParametros] = useSearchParams()
  const [janela, setJanela] = useState<Janela>()
  const [versao, setVersao] = useState(0)
  const escolhida =
    contas?.find((c) => String(c.id) === parametros.get('conta')) ?? contas?.find((c) => c.ativo)

  function gravado() {
    setJanela(undefined)
    recarregar()
    setVersao((v) => v + 1)
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="mb-4 flex flex-wrap justify-end gap-2">
          <Botao variante="secundario" onClick={() => setJanela('formas')}>
            <Settings2 aria-hidden className="size-4" /> Onde cai cada forma
          </Botao>
          <Botao variante="secundario" onClick={() => setJanela('transferir')} disabled={!contas?.length}>
            <ArrowLeftRight aria-hidden className="size-4" /> Transferir
          </Botao>
          <Botao onClick={() => setJanela({})}>
            <Plus aria-hidden className="size-4" /> Nova conta
          </Botao>
        </div>
        {!contas?.length ? (
          !carregando && (
            <Vazio
              icone={Landmark}
              titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma conta bancária'}
              descricao="Cadastre a conta e diga, em “Onde cai cada forma”, para onde vão o PIX, o boleto e o cartão."
            />
          )
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {contas.map((conta) => (
              <li key={conta.id} className="flex flex-col gap-1">
                <button
                  type="button"
                  aria-pressed={conta.id === escolhida?.id}
                  onClick={() => setParametros({ conta: String(conta.id) })}
                  className={`w-full max-w-72 rounded-xl text-left ${
                    conta.id === escolhida?.id ? 'ring-2 ring-destaque ring-offset-2' : ''
                  }`}
                >
                  <CartaoVisual
                    nome={conta.apelido}
                    banco={conta.bancoNome}
                    cor={conta.cor}
                    imagem={conta.imagem}
                    inativo={!conta.ativo}
                    rodape={formatarMoeda(conta.saldo)}
                  />
                </button>
                <div className="flex max-w-72 items-center justify-between gap-2 text-xs text-texto-suave">
                  <span>
                    {conta.ultimaConciliacao
                      ? `Conciliada em ${formatarData(conta.ultimaConciliacao)}`
                      : 'Nunca conciliada'}
                  </span>
                  <BotaoIcone
                    icone={Pencil}
                    dica="Editar"
                    alvo={conta.apelido}
                    onClick={() => setJanela({ conta })}
                  />
                </div>
              </li>
            ))}
          </ul>
        )}
      </Cartao>
      {escolhida && (
        <Extrato
          key={`${escolhida.id}-${versao}`}
          conta={escolhida}
          aoLancar={() => setJanela('lancar')}
          aoMudar={recarregar}
        />
      )}
      {janela === 'transferir' && (
        <Transferencia contas={contas ?? []} aoFechar={() => setJanela(undefined)} aoSalvar={gravado} />
      )}
      {janela === 'lancar' && escolhida && (
        <Lancamento conta={escolhida} aoFechar={() => setJanela(undefined)} aoSalvar={gravado} />
      )}
      {janela === 'formas' && (
        <Formas contas={contas ?? []} aoFechar={() => setJanela(undefined)} aoSalvar={gravado} />
      )}
      {typeof janela === 'object' && (
        <Formulario conta={janela.conta} aoFechar={() => setJanela(undefined)} aoSalvar={gravado} />
      )}
    </div>
  )
}

function Extrato({
  conta,
  aoLancar,
  aoMudar,
}: {
  conta: ContaBancaria
  aoLancar: () => void
  aoMudar: () => void
}) {
  const [periodo, setPeriodo] = useState<Periodo>(() => ultimosDias(30))
  const erro = erroPeriodo(periodo)
  const [pedido, setPedido] = useState(periodo)
  const consultar = useCallback(() => buscarExtrato(conta.id, pedido), [conta.id, pedido])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [excluir, setExcluir] = useState<Movimento>()

  function mudar(novo: Periodo) {
    setPeriodo(novo)
    if (!erroPeriodo(novo)) setPedido(novo)
  }

  const colunas: Coluna<Movimento>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    { titulo: 'Descrição', celula: ({ descricao }) => descricao },
    { titulo: 'Conciliado', celula: ({ extratoId }) => (extratoId ? 'Sim' : 'Não') },
    {
      titulo: 'Valor',
      numerica: true,
      celula: ({ valor }) => (
        <span className={valor < 0 ? 'text-erro-texto' : ''}>{formatarMoeda(valor)}</span>
      ),
    },
    {
      titulo: 'Ações',
      celula: (movimento) =>
        ['LANCAMENTO', 'TRANSFERENCIA'].includes(movimento.tipo) &&
        !movimento.extratoId && (
          <BotaoIcone
            icone={Trash2}
            dica="Excluir"
            alvo={movimento.descricao}
            onClick={() => setExcluir(movimento)}
          />
        ),
    },
  ]

  return (
    <Cartao
      titulo={`Extrato de ${conta.apelido}`}
      acoes={
        conta.ativo && (
          <Botao variante="secundario" onClick={aoLancar}>
            <Plus aria-hidden className="size-4" /> Lançamento
          </Botao>
        )
      }
    >
      <div className="mb-4">
        <DatasPeriodo periodo={periodo} aoMudar={mudar} />
        {erro && <p className="mt-1 text-sm text-erro-texto">{erro}</p>}
      </div>
      {dados && (
        <dl className="mb-4 grid gap-2 text-sm sm:grid-cols-4">
          {[
            ['Saldo anterior', dados.saldoAnterior],
            ['Entradas', dados.entradas],
            ['Saídas', dados.saidas],
            ['Saldo no fim', dados.saldoFinal],
          ].map(([rotulo, valor]) => (
            <div key={rotulo} className="rounded-md bg-rebaixado px-3 py-2">
              <dt className="text-texto-suave">{rotulo}</dt>
              <dd className="text-base font-semibold tabular-nums">{formatarMoeda(Number(valor))}</dd>
            </div>
          ))}
        </dl>
      )}
      <TabelaPaginada
        ajustavel
        legenda="Extrato da conta"
        colunas={colunas}
        linhas={dados?.movimentos ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={<Vazio titulo="Nada neste período" />}
      />
      {excluir && (
        <Confirmacao
          aberto
          perigo
          titulo="Excluir lançamento"
          mensagem={
            excluir.transferencia
              ? 'Os dois lados da transferência são excluídos. O caixa, se fez parte, não é ajustado sozinho.'
              : 'O lançamento sai do saldo e fica registrado como cancelado.'
          }
          textoConfirmar="Excluir"
          aoCancelar={() => setExcluir(undefined)}
          aoConfirmar={() => {
            excluirLancamento(excluir.id).then(
              () => {
                setExcluir(undefined)
                recarregar()
                aoMudar()
              },
              () => setExcluir(undefined),
            )
          }}
        />
      )}
    </Cartao>
  )
}

interface JanelaProps {
  aoFechar: () => void
  aoSalvar: () => void
}

function Rodape({ form, salvando, aoFechar }: { form: string; salvando: boolean; aoFechar: () => void }) {
  return (
    <>
      <Botao variante="secundario" onClick={aoFechar}>
        Cancelar
      </Botao>
      <Botao type="submit" form={form} carregando={salvando}>
        Salvar
      </Botao>
    </>
  )
}

/** Grava e fecha; no erro, o http.ts já mostrou o aviso e a janela fica aberta. */
function useEnvio(aoSalvar: () => void, mensagem: string) {
  const [salvando, setSalvando] = useState(false)
  return {
    salvando,
    async enviar(gravar: () => Promise<void>) {
      setSalvando(true)
      try {
        await gravar()
        toast.success(mensagem)
        aoSalvar()
      } catch {
        setSalvando(false)
      }
    },
  }
}

function Formulario({ conta, aoFechar, aoSalvar }: JanelaProps & { conta?: ContaBancaria }) {
  const id = useId()
  const [apelido, setApelido] = useState(conta?.apelido ?? '')
  const [tipo, setTipo] = useState<TipoConta>(conta?.tipo ?? 'CORRENTE')
  const [bancoCodigo, setBancoCodigo] = useState(conta?.bancoCodigo ?? null)
  const [bancoNome, setBancoNome] = useState(conta?.bancoNome ?? '')
  const [agencia, setAgencia] = useState(conta?.agencia ?? '')
  const [numero, setNumero] = useState(conta?.numero ?? '')
  const [saldoInicial, setSaldoInicial] = useState(String(conta?.saldoInicial ?? '0'))
  const [dataSaldo, setDataSaldo] = useState(() => conta?.dataSaldo ?? dataIso(new Date()))
  const [cor, setCor] = useState(conta?.cor ?? '#1d4ed8')
  const [imagem, setImagem] = useState(conta?.imagem ?? null)
  const [ativo, setAtivo] = useState(conta?.ativo ?? true)
  const { salvando, enviar } = useEnvio(aoSalvar, 'Conta gravada.')

  function aoEnviar(evento: FormEvent) {
    evento.preventDefault()
    if (!apelido.trim() || !dataSaldo) {
      toast.error('Preencha o nome da conta e a data do saldo.')
      return
    }
    void enviar(() =>
      salvarContaBancaria(
        {
          apelido,
          tipo,
          bancoCodigo,
          bancoNome: bancoNome || null,
          agencia: agencia || null,
          numero: numero || null,
          saldoInicial: Number(saldoInicial) || 0,
          dataSaldo,
          cor,
          imagem,
          ativo,
        },
        conta?.id,
      ),
    )
  }

  return (
    <Modal
      aberto
      titulo={conta ? 'Editar conta' : 'Nova conta'}
      aoFechar={aoFechar}
      rodape={<Rodape form={id} salvando={salvando} aoFechar={aoFechar} />}
    >
      <form id={id} onSubmit={aoEnviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <Campo
          rotulo="Nome da conta"
          required
          maxLength={60}
          value={apelido}
          onChange={(e) => setApelido(e.target.value)}
        />
        <Selecao
          rotulo="Tipo"
          opcoes={TIPOS}
          value={tipo}
          onChange={(e) => setTipo(e.target.value as TipoConta)}
        />
        <div className="sm:col-span-2">
          <SeletorBanco
            nome={bancoNome}
            aoMudar={(banco) => {
              setBancoCodigo(banco.codigo)
              setBancoNome(banco.nome)
            }}
          />
        </div>
        <Campo rotulo="Agência" maxLength={20} value={agencia} onChange={(e) => setAgencia(e.target.value)} />
        <Campo rotulo="Número da conta" maxLength={30} value={numero} onChange={(e) => setNumero(e.target.value)} />
        <Campo
          rotulo="Saldo inicial (R$)"
          type="number"
          step="0.01"
          inputMode="decimal"
          value={saldoInicial}
          onChange={(e) => setSaldoInicial(e.target.value)}
        />
        <Campo
          rotulo="Data deste saldo"
          required
          type="date"
          dica="Só contam os lançamentos deste dia em diante."
          value={dataSaldo}
          onChange={(e) => setDataSaldo(e.target.value)}
        />
        <CamposAparencia cor={cor} aoMudarCor={setCor} imagem={imagem} aoMudarImagem={setImagem} />
        {conta && (
          <CaixaMarcar rotulo="Ativa" checked={ativo} onChange={(e) => setAtivo(e.target.checked)} />
        )}
      </form>
    </Modal>
  )
}

function Transferencia({ contas, aoFechar, aoSalvar }: JanelaProps & { contas: ContaBancaria[] }) {
  const id = useId()
  const ativas = contas.filter((c) => c.ativo)
  const opcoes = [
    { valor: '', texto: 'Caixa (dinheiro)' },
    ...ativas.map((c) => ({ valor: String(c.id), texto: c.apelido })),
  ]
  const [origem, setOrigem] = useState('')
  const [destino, setDestino] = useState(String(ativas[0]?.id ?? ''))
  const [valor, setValor] = useState('')
  const [data, setData] = useState(() => dataIso(new Date()))
  const [descricao, setDescricao] = useState('')
  const { salvando, enviar } = useEnvio(aoSalvar, 'Transferência registrada.')

  function aoEnviar(evento: FormEvent) {
    evento.preventDefault()
    if (origem === destino || !(Number(valor) > 0)) {
      toast.error('Escolha origem e destino diferentes e informe o valor.')
      return
    }
    void enviar(() =>
      transferirValor({
        origem: Number(origem) || null,
        destino: Number(destino) || null,
        valor: Number(valor),
        data,
        descricao,
      }),
    )
  }

  return (
    <Modal
      aberto
      titulo="Transferir"
      aoFechar={aoFechar}
      rodape={<Rodape form={id} salvando={salvando} aoFechar={aoFechar} />}
    >
      <form id={id} onSubmit={aoEnviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <Selecao rotulo="De" opcoes={opcoes} value={origem} onChange={(e) => setOrigem(e.target.value)} />
        <Selecao rotulo="Para" opcoes={opcoes} value={destino} onChange={(e) => setDestino(e.target.value)} />
        <Campo
          rotulo="Valor (R$)"
          required
          type="number"
          step="0.01"
          min={0.01}
          inputMode="decimal"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
        <Campo
          rotulo="Data"
          required
          type="date"
          value={data}
          dica={!origem || !destino ? 'Com o caixa, só a data de hoje.' : undefined}
          onChange={(e) => setData(e.target.value)}
        />
        <div className="sm:col-span-2">
          <Campo rotulo="Observação" maxLength={160} value={descricao} onChange={(e) => setDescricao(e.target.value)} />
        </div>
      </form>
    </Modal>
  )
}

function Lancamento({ conta, aoFechar, aoSalvar }: JanelaProps & { conta: ContaBancaria }) {
  const id = useId()
  const [sentido, setSentido] = useState('-1')
  const [valor, setValor] = useState('')
  const [data, setData] = useState(() => dataIso(new Date()))
  const [descricao, setDescricao] = useState('')
  const [planoContaId, setPlanoContaId] = useState<number | null>(null)
  const { salvando, enviar } = useEnvio(aoSalvar, 'Lançamento registrado.')

  function aoEnviar(evento: FormEvent) {
    evento.preventDefault()
    if (!descricao.trim() || !(Number(valor) > 0)) {
      toast.error('Preencha a descrição e o valor.')
      return
    }
    void enviar(() =>
      lancarNaConta(conta.id, { data, valor: Number(sentido) * Number(valor), descricao, planoContaId }),
    )
  }

  return (
    <Modal
      aberto
      titulo={`Lançamento em ${conta.apelido}`}
      aoFechar={aoFechar}
      rodape={<Rodape form={id} salvando={salvando} aoFechar={aoFechar} />}
    >
      <form id={id} onSubmit={aoEnviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <p className="text-sm text-texto-suave sm:col-span-2">
          Para o que não vem de pedido de venda nem de conta a pagar ou receber, como tarifa e rendimento. Entra
          no DRE.
        </p>
        <Selecao
          rotulo="Sentido"
          opcoes={[
            { valor: '-1', texto: 'Saída' },
            { valor: '1', texto: 'Entrada' },
          ]}
          value={sentido}
          onChange={(e) => setSentido(e.target.value)}
        />
        <Campo
          rotulo="Valor (R$)"
          required
          type="number"
          step="0.01"
          min={0.01}
          inputMode="decimal"
          value={valor}
          onChange={(e) => setValor(e.target.value)}
        />
        <Campo rotulo="Data" required type="date" value={data} onChange={(e) => setData(e.target.value)} />
        <SelecaoTipo valor={planoContaId} aoMudar={setPlanoContaId} />
        <div className="sm:col-span-2">
          <Campo
            rotulo="Descrição"
            required
            maxLength={255}
            value={descricao}
            onChange={(e) => setDescricao(e.target.value)}
          />
        </div>
      </form>
    </Modal>
  )
}

/** Para qual conta vai cada forma de pagamento, e quais passam na maquininha. */
function Formas({ contas, aoFechar, aoSalvar }: JanelaProps & { contas: ContaBancaria[] }) {
  const id = useId()
  const { dados } = useConsulta(listarDestinos)
  const [mudancas, setMudancas] = useState<Record<string, Destino>>({})
  const { salvando, enviar } = useEnvio(aoSalvar, 'Formas de pagamento atualizadas.')
  const destinos = (dados ?? []).map((d) => mudancas[d.formaPagamento] ?? d)
  const mudar = (destino: Destino) => setMudancas({ ...mudancas, [destino.formaPagamento]: destino })

  return (
    <Modal
      aberto
      titulo="Onde cai cada forma de pagamento"
      aoFechar={aoFechar}
      largura="grande"
      rodape={<Rodape form={id} salvando={salvando} aoFechar={aoFechar} />}
    >
      <form
        id={id}
        onSubmit={(evento) => {
          evento.preventDefault()
          void enviar(() => salvarDestinos(Object.values(mudancas)))
        }}
        className="flex flex-col gap-3"
      >
        <p className="text-sm text-texto-suave">
          O dinheiro fica no caixa; para levar ao banco, use “Transferir”. Vale para o que for
          registrado daqui em diante.
        </p>
        {destinos
          .filter((d) => d.formaPagamento !== 'DINHEIRO')
          .map((destino) => (
            <fieldset key={destino.formaPagamento} className="grid items-end gap-3 sm:grid-cols-3">
              <legend className="sr-only">{destino.nome}</legend>
              <span className="pb-2 font-medium">{destino.nome}</span>
              <Selecao
                rotulo="Conta"
                textoVazio="Nenhuma"
                opcoes={contas
                  .filter((c) => c.ativo || c.id === destino.contaId)
                  .map((c) => ({ valor: String(c.id), texto: c.apelido }))}
                value={String(destino.contaId ?? '')}
                onChange={(e) => mudar({ ...destino, contaId: Number(e.target.value) || null })}
              />
              <Selecao
                rotulo="Maquininha"
                opcoes={[
                  { valor: 'NAO', texto: 'Não passa' },
                  { valor: 'DEBITO', texto: 'Como débito' },
                  { valor: 'CREDITO', texto: 'Como crédito' },
                ]}
                value={destino.cartao}
                onChange={(e) => mudar({ ...destino, cartao: e.target.value as Destino['cartao'] })}
              />
            </fieldset>
          ))}
      </form>
    </Modal>
  )
}

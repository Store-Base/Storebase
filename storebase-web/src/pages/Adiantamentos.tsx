import { HandCoins } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { BuscaCliente } from '../components/clientes/BuscaCliente'
import { Abas, Botao, Campo, Carregando, Cartao, type Coluna, Modal, Selecao, Tabela, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import {
  buscarAdiantamentos,
  lancarAdiantamento,
  type LadoAdiantamento,
  type SaldoAdiantado,
  type SituacaoAdiantamentos,
} from '../services/adiantamentos'
import { listarFornecedores } from '../services/fornecedores'
import { formatarDataHora, formatarMoeda } from '../utils/formatadores'

const TEXTOS = {
  clientes: {
    pessoa: 'Cliente',
    saldo: 'Adiantado pelo cliente',
    novo: 'Receber adiantamento',
    ajuda: 'O dinheiro entra no caixa ou no banco e vira crédito do cliente. Só conta no DRE quando ele comprar.',
  },
  fornecedores: {
    pessoa: 'Fornecedor',
    saldo: 'Adiantado ao fornecedor',
    novo: 'Pagar adiantamento',
    ajuda: 'O dinheiro sai e vira crédito com o fornecedor, para abater nas próximas contas. Fica fora do DRE até lá.',
  },
}

interface Lancando {
  devolver: boolean
  pessoa?: { id: number; nome: string }
  maximo?: number
}

export function Adiantamentos() {
  const [lado, setLado] = useState<LadoAdiantamento>('clientes')
  return (
    <Abas
      rotulo="De quem é o adiantamento"
      ativa={lado}
      aoMudar={(id) => setLado(id as LadoAdiantamento)}
      abas={[
        { id: 'clientes', titulo: 'De clientes', conteudo: lado === 'clientes' && <Lado lado="clientes" /> },
        { id: 'fornecedores', titulo: 'A fornecedores', conteudo: lado === 'fornecedores' && <Lado lado="fornecedores" /> },
      ]}
    />
  )
}

function Lado({ lado }: { lado: LadoAdiantamento }) {
  const consultar = useCallback(() => buscarAdiantamentos(lado), [lado])
  const { dados, recarregar } = useConsulta(consultar)
  const [lancando, setLancando] = useState<Lancando>()
  const textos = TEXTOS[lado]
  if (!dados) return <Carregando />

  const saldos: Coluna<SaldoAdiantado>[] = [
    { titulo: textos.pessoa, celula: (s) => s.nome },
    { titulo: 'Saldo disponível', numerica: true, celula: (s) => formatarMoeda(s.saldo) },
    { titulo: 'Pode devolver', numerica: true, celula: (s) => formatarMoeda(s.devolvivel) },
    {
      titulo: 'Ações',
      celula: (s) => (
        <Botao
          variante="secundario"
          disabled={s.devolvivel <= 0}
          onClick={() => setLancando({ devolver: true, pessoa: s, maximo: s.devolvivel })}
        >
          Devolver
        </Botao>
      ),
    },
  ]
  const lancamentos: Coluna<SituacaoAdiantamentos['lancamentos'][number]>[] = [
    { titulo: 'Data', celula: (l) => formatarDataHora(l.data) },
    { titulo: textos.pessoa, celula: (l) => l.nome },
    { titulo: 'Movimento', celula: (l) => (l.valor > 0 ? 'Adiantamento' : 'Devolução do saldo') },
    { titulo: 'Funcionário', celula: (l) => l.funcionario },
    { titulo: 'Valor', numerica: true, celula: (l) => formatarMoeda(l.valor) },
  ]

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm text-texto-suave">{textos.ajuda}</p>
        <Botao onClick={() => setLancando({ devolver: false })}>{textos.novo}</Botao>
      </div>
      <Cartao titulo="Saldos">
        <Tabela
          legenda={textos.saldo}
          colunas={saldos}
          linhas={dados.saldos}
          chave={(s) => s.id}
          vazio={<Vazio titulo="Nenhum saldo adiantado" icone={HandCoins} />}
        />
      </Cartao>
      <Cartao titulo="Lançamentos">
        <TabelaPaginada
          legenda="Adiantamentos e devoluções"
          colunas={lancamentos}
          linhas={dados.lancamentos}
          chave={(l) => `${l.data}-${l.id}-${l.valor}`}
          vazio={<Vazio titulo="Nenhum lançamento ainda" />}
        />
      </Cartao>
      {lancando && (
        <Lancamento
          lado={lado}
          lancando={lancando}
          aoFechar={() => setLancando(undefined)}
          aoGravar={() => {
            setLancando(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}

function Lancamento({
  lado,
  lancando,
  aoFechar,
  aoGravar,
}: {
  lado: LadoAdiantamento
  lancando: Lancando
  aoFechar: () => void
  aoGravar: () => void
}) {
  const { formas } = useFormasPagamento()
  const [pessoa, setPessoa] = useState(lancando.pessoa)
  const [valor, setValor] = useState('')
  const [forma, setForma] = useState('PIX')
  const [salvando, setSalvando] = useState(false)
  const numero = Number(valor.replace(',', '.'))

  async function gravar(evento: FormEvent) {
    evento.preventDefault()
    if (!pessoa || !(numero > 0)) return
    setSalvando(true)
    try {
      await lancarAdiantamento(lado, pessoa.id, lancando.devolver, { valor: numero, formaPagamento: forma })
      toast.success(lancando.devolver ? 'Saldo devolvido.' : 'Adiantamento registrado.')
      aoGravar()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={lancando.devolver ? `Devolver saldo: ${pessoa?.nome}` : TEXTOS[lado].novo}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form="adiantamento" carregando={salvando} disabled={!pessoa || !(numero > 0)}>
            Gravar
          </Botao>
        </>
      }
    >
      <form id="adiantamento" onSubmit={gravar} className="flex flex-col gap-4">
        {!lancando.devolver &&
          (lado === 'fornecedores' ? (
            <Fornecedores pessoa={pessoa} aoMudar={setPessoa} />
          ) : pessoa ? (
            <p className="flex items-center justify-between gap-2 text-sm">
              <span className="font-medium">{pessoa.nome}</span>
              <Botao variante="discreto" onClick={() => setPessoa(undefined)}>
                Trocar cliente
              </Botao>
            </p>
          ) : (
            <BuscaCliente autoFocus aoEscolher={({ id, nome }) => setPessoa({ id, nome })} />
          ))}
        <Campo
          rotulo="Valor"
          inputMode="decimal"
          required
          value={valor}
          dica={lancando.maximo === undefined ? undefined : `Até ${formatarMoeda(lancando.maximo)}.`}
          onChange={(evento) => setValor(evento.target.value)}
        />
        <Selecao
          rotulo="Forma de pagamento"
          value={forma}
          onChange={(evento) => setForma(evento.target.value)}
          opcoes={formas.filter((f) => f.ativo && !f.aPrazo).map((f) => ({ valor: f.codigo, texto: f.nome }))}
        />
      </form>
    </Modal>
  )
}

function Fornecedores({
  pessoa,
  aoMudar,
}: {
  pessoa?: { id: number; nome: string }
  aoMudar: (pessoa?: { id: number; nome: string }) => void
}) {
  const { dados } = useConsulta(listarFornecedores)
  return (
    <Selecao
      rotulo="Fornecedor"
      textoVazio="Escolha um fornecedor"
      required
      value={pessoa?.id ?? ''}
      onChange={(evento) => aoMudar(dados?.find((f) => f.id === Number(evento.target.value)))}
      opcoes={(dados ?? []).map((f) => ({ valor: String(f.id), texto: f.nome }))}
    />
  )
}

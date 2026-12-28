import { Ban, HandCoins } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { Percentuais } from '../components/comissoes/Percentuais'
import {
  Abas,
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  DatasPeriodo,
  Etiqueta,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { cancelarComissao, listarComissoes, pagarComissoes } from '../services/comissoes'
import type { Comissao } from '../types'
import { dataIso, erroPeriodo } from '../utils/datas'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'

type Aba = 'comissoes' | 'percentuais'

/** O que cada profissional ganha pelas ordens entregues. */
export function Comissoes() {
  const [aba, setAba] = useState<Aba>('comissoes')
  return (
    <Abas
      rotulo="Comissões"
      ativa={aba}
      aoMudar={setAba}
      abas={[
        { id: 'comissoes', titulo: 'Comissões', conteudo: aba === 'comissoes' && <Lista /> },
        { id: 'percentuais', titulo: 'Percentuais', conteudo: aba === 'percentuais' && <Percentuais /> },
      ]}
    />
  )
}

const aberta = (c: Comissao) => !c.canceladaEm && c.contaPagarId === null

function situacao(c: Comissao) {
  if (c.canceladaEm) return <Etiqueta tom="neutro">Cancelada: {c.motivo}</Etiqueta>
  if (c.pago) return <Etiqueta tom="sucesso">Paga</Etiqueta>
  if (c.contaPagarId !== null) return <Etiqueta tom="info">Em Contas a pagar</Etiqueta>
  return <Etiqueta tom="aviso">Aberta</Etiqueta>
}

function Lista() {
  const [periodo, setPeriodo] = useState(() => {
    const hoje = dataIso(new Date())
    return { dataInicio: `${hoje.slice(0, 8)}01`, dataFim: hoje }
  })
  const erro = erroPeriodo(periodo)
  const consultar = useCallback(() => (erro ? Promise.resolve([]) : listarComissoes(periodo)), [periodo, erro])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)
  const [profissional, setProfissional] = useState('')
  const [marcadas, setMarcadas] = useState<number[]>([])
  const [pagando, setPagando] = useState(false)
  const [aCancelar, setACancelar] = useState<Comissao>()

  const todas = dados ?? []
  const linhas = todas.filter((c) => !profissional || String(c.usuarioId) === profissional)
  const abertas = linhas.filter(aberta)
  const escolhidas = abertas.filter((c) => marcadas.includes(c.id))
  const soma = (lista: Comissao[]) => lista.reduce((total, c) => total + c.total, 0)
  const profissionais = [...new Map(todas.map((c) => [c.usuarioId, c.profissional]))]

  const colunas: Coluna<Comissao>[] = [
    {
      titulo: 'Escolher',
      celula: (c) =>
        aberta(c) && (
          <input
            type="checkbox"
            className="size-4"
            aria-label={`Escolher a comissão da ordem ${formatarCodigo(c.ordemId)}`}
            checked={marcadas.includes(c.id)}
            onChange={(e) =>
              setMarcadas((a) => (e.target.checked ? [...a, c.id] : a.filter((id) => id !== c.id)))
            }
          />
        ),
    },
    { titulo: 'Entrega', celula: (c) => formatarData(c.criadaEm.slice(0, 10)) },
    { titulo: 'Ordem', celula: (c) => `${formatarCodigo(c.ordemId)}, ${c.cliente}` },
    { titulo: 'Profissional', celula: (c) => c.profissional },
    { titulo: 'Sobre serviços', celula: (c) => formatarMoeda(c.valorServico) },
    { titulo: 'Sobre peças', celula: (c) => formatarMoeda(c.valorPeca) },
    { titulo: 'Total', celula: (c) => <span className="font-medium">{formatarMoeda(c.total)}</span> },
    { titulo: 'Situação', celula: situacao },
    {
      titulo: 'Ações',
      celula: (c) =>
        aberta(c) && (
          <BotaoIcone
            icone={Ban}
            dica="Cancelar comissão"
            alvo={`ordem ${formatarCodigo(c.ordemId)}`}
            onClick={() => setACancelar(c)}
          />
        ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        <Selecao
          rotulo="Profissional"
          textoVazio="Todos"
          opcoes={profissionais.map(([id, nome]) => ({ valor: String(id), texto: nome }))}
          value={profissional}
          onChange={(e) => setProfissional(e.target.value)}
        />
        <div className="ml-auto flex flex-wrap items-center gap-2">
          {abertas.length > 0 && (
            <Botao variante="secundario" onClick={() => setMarcadas(abertas.map((c) => c.id))}>
              Marcar as abertas
            </Botao>
          )}
          <Botao disabled={!escolhidas.length} onClick={() => setPagando(true)}>
            <HandCoins aria-hidden className="size-4" /> Lançar em Contas a pagar
          </Botao>
        </div>
      </div>
      {erro && <p className="mb-2 text-sm text-erro-texto">{erro}</p>}
      <p className="mb-3 text-sm">
        Abertas: <strong>{formatarMoeda(soma(abertas))}</strong>. Escolhidas:{' '}
        <strong>{formatarMoeda(soma(escolhidas))}</strong>.
      </p>
      <TabelaPaginada
        ajustavel
        key={profissional}
        legenda="Comissões"
        colunas={colunas}
        linhas={linhas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio icone={HandCoins} titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma comissão no período'} />
        }
      />
      {pagando && (
        <Pagamento
          comissoes={escolhidas}
          total={soma(escolhidas)}
          aoFechar={() => setPagando(false)}
          aoSalvar={() => {
            setPagando(false)
            setMarcadas([])
            recarregar()
          }}
        />
      )}
      {aCancelar && (
        <Cancelamento
          comissao={aCancelar}
          aoFechar={() => setACancelar(undefined)}
          aoSalvar={() => {
            setACancelar(undefined)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

function Pagamento({
  comissoes,
  total,
  aoFechar,
  aoSalvar,
}: {
  comissoes: Comissao[]
  total: number
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [vencimento, setVencimento] = useState(() => dataIso(new Date()))
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      const contas = await pagarComissoes(
        comissoes.map((c) => c.id),
        vencimento,
      )
      toast.success(contas === 1 ? 'Conta a pagar criada.' : `${contas} contas a pagar criadas.`)
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Lançar em Contas a pagar"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Lançar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} className="flex flex-col gap-4">
        <p className="text-sm">
          {formatarMoeda(total)} em comissões, uma conta por profissional. A baixa é feita em Contas a pagar.
        </p>
        <Campo
          rotulo="Vencimento"
          type="date"
          required
          value={vencimento}
          onChange={(e) => setVencimento(e.target.value)}
        />
      </form>
    </Modal>
  )
}

function Cancelamento({
  comissao,
  aoFechar,
  aoSalvar,
}: {
  comissao: Comissao
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [motivo, setMotivo] = useState('')

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    try {
      await cancelarComissao(comissao.id, motivo)
      toast.success('Comissão cancelada.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <Modal
      aberto
      titulo={`Cancelar a comissão da ordem ${formatarCodigo(comissao.ordemId)}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Voltar
          </Botao>
          <Botao type="submit" form={idForm}>
            Cancelar comissão
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar}>
        <Campo rotulo="Motivo" required maxLength={200} value={motivo} onChange={(e) => setMotivo(e.target.value)} />
      </form>
    </Modal>
  )
}

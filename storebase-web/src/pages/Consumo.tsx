import { Plus } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { Botao, CaixaMarcar, Campo, Carregando, Cartao, Confirmacao, Etiqueta, Modal, Selecao, Tabela, Vazio } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { excluirLeitura, lancarLeitura, listarConsumo, listarContasLivres, salvarContaDeConsumo } from '../services/avisos'
import type { ContaDeConsumo, LeituraConsumo } from '../types/avisos'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { mesAtual } from '../utils/plano'

const mes = (iso: string) => `${iso.slice(5, 7)}/${iso.slice(0, 4)}`
const quantidade = (valor: number, unidade: string) => `${valor.toLocaleString('pt-BR')} ${unidade}`.trim()

function comparar(atual: number | null, anterior: number | null): string {
  if (atual === null || anterior === null || anterior === 0) return '-'
  const variacao = Math.round((atual / anterior - 1) * 100)
  return `${variacao > 0 ? '+' : ''}${variacao}%`
}

/** Luz, água, telefone e afins: valor e consumo de cada mês, ligados ao contas a pagar. */
export function Consumo() {
  const { dados, recarregar } = useConsulta(listarConsumo)
  const [editando, setEditando] = useState<ContaDeConsumo | null>(null)
  const [lancando, setLancando] = useState<ContaDeConsumo | null>(null)
  const [excluindo, setExcluindo] = useState<LeituraConsumo | null>(null)
  if (!dados) return <Carregando />

  const nova: ContaDeConsumo = { id: 0, nome: '', unidade: '', limiteValor: null, limiteConsumo: null, ativa: true, leituras: [] }
  const fechar = () => {
    setEditando(null)
    setLancando(null)
    recarregar()
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex justify-end">
        <Botao onClick={() => setEditando(nova)}>
          <Plus aria-hidden className="size-4" /> Nova conta de consumo
        </Botao>
      </div>
      {dados.length === 0 && <Vazio titulo="Nenhuma conta de consumo" descricao="Cadastre Luz, Água, Internet ou outra." />}
      {dados.map((conta) => (
        <Cartao
          key={conta.id}
          titulo={conta.ativa ? conta.nome : `${conta.nome} (parada)`}
          acoes={
            <div className="flex gap-2">
              <Botao variante="secundario" onClick={() => setEditando(conta)}>
                Alterar
              </Botao>
              {conta.ativa && <Botao onClick={() => setLancando(conta)}>Lançar mês</Botao>}
            </div>
          }
        >
          {(conta.limiteValor !== null || conta.limiteConsumo !== null) && (
            <p className="mb-2 text-sm text-texto-suave">
              Avisa acima de{' '}
              {[
                conta.limiteValor !== null && formatarMoeda(conta.limiteValor),
                conta.limiteConsumo !== null && quantidade(conta.limiteConsumo, conta.unidade),
              ]
                .filter(Boolean)
                .join(' ou ')}
              .
            </p>
          )}
          <Tabela
            legenda={`Meses de ${conta.nome}`}
            linhas={conta.leituras}
            chave={(l) => l.id}
            vazio={<Vazio titulo="Nenhum mês lançado" />}
            colunas={[
              { titulo: 'Mês', celula: (l) => mes(l.competencia) },
              {
                titulo: 'Valor',
                numerica: true,
                celula: (l) => (
                  <>
                    {formatarMoeda(l.valor)}{' '}
                    {conta.limiteValor !== null && l.valor > conta.limiteValor && <Etiqueta tom="aviso">acima</Etiqueta>}
                  </>
                ),
              },
              {
                titulo: 'Consumo',
                numerica: true,
                celula: (l) => (l.consumo === null ? '-' : quantidade(l.consumo, conta.unidade)),
              },
              {
                titulo: 'Contra o ano anterior',
                numerica: true,
                celula: (l) =>
                  `Valor ${comparar(l.valor, l.anteriorValor)} · consumo ${comparar(l.consumo, l.anteriorConsumo)}`,
              },
              {
                titulo: 'Conta a pagar',
                celula: (l) =>
                  l.contaPagarId === null
                    ? 'Sem conta'
                    : l.cancelada
                      ? 'Cancelada'
                      : l.paga
                        ? 'Paga'
                        : `Vence em ${formatarData(l.vencimento!)}`,
              },
              { titulo: 'Observação', celula: (l) => l.observacao },
              {
                titulo: 'Ações',
                celula: (l) => (
                  <Botao variante="discreto" onClick={() => setExcluindo(l)}>
                    Excluir
                  </Botao>
                ),
              },
            ]}
          />
        </Cartao>
      ))}
      {editando && <Formulario inicial={editando} aoFechar={() => setEditando(null)} aoSalvar={fechar} />}
      {lancando && <Lancamento conta={lancando} aoFechar={() => setLancando(null)} aoSalvar={fechar} />}
      <Confirmacao
        aberto={excluindo !== null}
        titulo="Excluir lançamento"
        mensagem="Excluir este mês? A conta a pagar ligada continua: se precisar, cancele em Contas a pagar."
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(null)}
        aoConfirmar={() => {
          excluirLeitura(excluindo!.id).then(
            () => {
              toast.success('Lançamento excluído.')
              setExcluindo(null)
              recarregar()
            },
            () => setExcluindo(null),
          )
        }}
      />
    </div>
  )
}

function Formulario({ inicial, aoFechar, aoSalvar }: { inicial: ContaDeConsumo; aoFechar: () => void; aoSalvar: () => void }) {
  const [conta, setConta] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const mudar = (parte: Partial<ContaDeConsumo>) => setConta((atual) => ({ ...atual, ...parte }))
  const numero = (texto: string) => (texto ? Number(texto) : null)

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await salvarContaDeConsumo({ ...conta, leituras: [] })
      toast.success('Conta salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={conta.id ? 'Alterar conta de consumo' : 'Nova conta de consumo'} aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo rotulo="Nome" dica="Como Luz, Água ou Internet." required maxLength={60} value={conta.nome} onChange={(e) => mudar({ nome: e.target.value })} />
        <Campo rotulo="Unidade do consumo (opcional)" dica="Como kWh ou m³." maxLength={10} value={conta.unidade} onChange={(e) => mudar({ unidade: e.target.value })} />
        <Campo rotulo="Avisar quando o valor passar de (R$)" type="number" min={0} step="0.01" value={conta.limiteValor ?? ''} onChange={(e) => mudar({ limiteValor: numero(e.target.value) })} />
        <Campo rotulo="Avisar quando o consumo passar de" type="number" min={0} step="0.001" value={conta.limiteConsumo ?? ''} onChange={(e) => mudar({ limiteConsumo: numero(e.target.value) })} />
        {conta.id > 0 && (
          <CaixaMarcar rotulo="Em uso" checked={conta.ativa} onChange={(e) => mudar({ ativa: e.target.checked })} />
        )}
        <div className="flex justify-end">
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}

type Destino = 'nova' | 'ligar' | 'nenhuma'

function Lancamento({ conta, aoFechar, aoSalvar }: { conta: ContaDeConsumo; aoFechar: () => void; aoSalvar: () => void }) {
  const { pode } = useAcesso()
  const financeiro = pode('/pagar')
  const [competencia, setCompetencia] = useState(mesAtual)
  const [valor, setValor] = useState('')
  const [consumo, setConsumo] = useState('')
  const [destino, setDestino] = useState<Destino>(financeiro ? 'nova' : 'nenhuma')
  const [vencimento, setVencimento] = useState('')
  const [contaPagarId, setContaPagarId] = useState('')
  const [observacao, setObservacao] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await lancarLeitura(conta.id, {
        competencia,
        valor: destino === 'ligar' ? null : Number(valor),
        consumo: consumo ? Number(consumo) : null,
        contaPagarId: destino === 'ligar' ? Number(contaPagarId) : null,
        vencimento: destino === 'nova' ? vencimento : null,
        observacao,
      })
      toast.success('Mês lançado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={`Lançar mês de ${conta.nome}`} aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo rotulo="Mês" type="month" required value={competencia} onChange={(e) => setCompetencia(e.target.value)} />
        {financeiro && (
          <Selecao
            rotulo="No contas a pagar"
            opcoes={[
              { valor: 'nova', texto: 'Lançar uma conta nova' },
              { valor: 'ligar', texto: 'Já está lançada: escolher qual' },
              { valor: 'nenhuma', texto: 'Não lançar' },
            ]}
            value={destino}
            onChange={(e) => setDestino(e.target.value as Destino)}
          />
        )}
        {destino === 'ligar' ? (
          <ContasLivres valor={contaPagarId} aoMudar={setContaPagarId} />
        ) : (
          <Campo rotulo="Valor (R$)" type="number" min="0.01" step="0.01" required value={valor} onChange={(e) => setValor(e.target.value)} />
        )}
        {destino === 'nova' && (
          <Campo rotulo="Vencimento" type="date" required value={vencimento} onChange={(e) => setVencimento(e.target.value)} />
        )}
        <Campo
          rotulo={`Consumo${conta.unidade ? ` (${conta.unidade})` : ''} (opcional)`}
          type="number"
          min={0}
          step="0.001"
          value={consumo}
          onChange={(e) => setConsumo(e.target.value)}
        />
        <Campo rotulo="Observação" maxLength={200} value={observacao} onChange={(e) => setObservacao(e.target.value)} />
        <div className="flex justify-end">
          <Botao type="submit" carregando={salvando}>
            Lançar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}

function ContasLivres({ valor, aoMudar }: { valor: string; aoMudar: (id: string) => void }) {
  const contas = useConsulta(listarContasLivres).dados
  if (!contas) return <Carregando />
  return (
    <Selecao
      rotulo="Conta já lançada"
      required
      textoVazio="Escolha"
      opcoes={contas.map((c) => ({
        valor: String(c.id),
        texto: `${c.descricao} · ${formatarMoeda(c.valor)} · vence ${formatarData(c.vencimento)}`,
      }))}
      value={valor}
      onChange={(e) => aoMudar(e.target.value)}
    />
  )
}

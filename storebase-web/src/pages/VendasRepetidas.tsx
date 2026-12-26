import { Pause, Pencil, Play, Plus, Repeat, SkipForward, Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { CampoCliente, type ClienteEscolhido } from '../components/clientes/CampoCliente'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import {
  AreaTexto,
  Botao,
  BotaoIcone,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useParametro } from '../hooks/useParametro'
import {
  excluirRepeticao,
  listarRepeticoes,
  pularRepeticao,
  salvarRepeticao,
} from '../services/recursos'
import { buscarVenda } from '../services/vendas'
import type { UnidadeRepeticao, VendaRepetida, VendaRepetidaEntrada } from '../types/recursos'
import { formatarData } from '../utils/formatadores'
import { formatarQuantidade } from '../utils/quantidade'

const UNIDADES: Record<UnidadeRepeticao, [string, string]> = {
  DIAS: ['dia', 'dias'],
  SEMANAS: ['semana', 'semanas'],
  MESES: ['mês', 'meses'],
}

const frequencia = ({ intervalo, unidade }: VendaRepetida) =>
  intervalo === 1 ? `Todo ${UNIDADES[unidade][0]}`.replace('Todo semana', 'Toda semana')
    : `A cada ${intervalo} ${UNIDADES[unidade][1]}`

/** Data local, sem o salto de fuso do toISOString. */
const hoje = () => new Date().toLocaleDateString('sv-SE')

const entradaDe = (r: VendaRepetida): VendaRepetidaEntrada => ({
  clienteId: r.clienteId,
  nome: r.nome,
  unidade: r.unidade,
  intervalo: r.intervalo,
  proximaData: r.proximaData,
  observacoes: r.observacoes,
  ativa: r.ativa,
  itens: r.itens,
})

export function VendasRepetidas() {
  const { dados, recarregar } = useConsulta(listarRepeticoes)
  const vendaBase = Number(useParametro('venda')) || undefined
  const [, setParametros] = useSearchParams()
  const [formulario, setFormulario] = useState<{ repeticao?: VendaRepetida }>()
  const [excluindo, setExcluindo] = useState<VendaRepetida>()
  const { pode } = useAcesso()
  const navegar = useNavigate()
  if (!dados) return <Carregando />

  async function executar(acao: Promise<void>, aviso: string) {
    try {
      await acao
      toast.success(aviso)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  function fechar() {
    setFormulario(undefined)
    if (vendaBase) setParametros({}, { replace: true })
  }

  const colunas: Coluna<VendaRepetida>[] = [
    {
      titulo: 'Venda',
      celula: (r) => (
        <>
          <span className="font-medium">{r.nome}</span>
          <span className="block text-texto-suave">
            {r.itens.map((i) => `${formatarQuantidade(i.quantidade)}x ${i.nome}`).join(', ')}
          </span>
        </>
      ),
    },
    { titulo: 'Cliente', celula: (r) => r.clienteNome },
    { titulo: 'Frequência', celula: frequencia },
    {
      titulo: 'Próximo',
      celula: (r) => (
        <span className="flex flex-wrap items-center gap-2">
          {formatarData(r.proximaData)}
          {!r.ativa ? (
            <Etiqueta tom="neutro">Pausada</Etiqueta>
          ) : (
            r.proximaData <= hoje() && <Etiqueta tom="aviso">Para gerar</Etiqueta>
          )}
        </span>
      ),
    },
    {
      titulo: 'Ações',
      celula: (r) => (
        <div className="flex flex-wrap items-center gap-1">
          {r.ativa && pode('/vendas/nova') && (
            <Botao variante="secundario" onClick={() => navegar(`/vendas/nova?repeticao=${r.id}`)}>
              Gerar pedido
            </Botao>
          )}
          {r.ativa && (
            <BotaoIcone
              icone={SkipForward}
              dica="Pular esta vez"
              alvo={r.nome}
              onClick={() => void executar(pularRepeticao(r.id), 'Passou para a data seguinte.')}
            />
          )}
          <BotaoIcone
            icone={r.ativa ? Pause : Play}
            dica={r.ativa ? 'Pausar' : 'Retomar'}
            alvo={r.nome}
            onClick={() =>
              void executar(
                salvarRepeticao({ ...entradaDe(r), ativa: !r.ativa }, r.id),
                r.ativa ? 'Pausada.' : 'Retomada.',
              )
            }
          />
          <BotaoIcone icone={Pencil} dica="Editar" alvo={r.nome} onClick={() => setFormulario({ repeticao: r })} />
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={r.nome} onClick={() => setExcluindo(r)} />
        </div>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <div className="flex justify-end">
        <Botao onClick={() => setFormulario({})}>
          <Plus aria-hidden className="size-4" /> Nova venda que se repete
        </Botao>
      </div>
      <Cartao>
        <Tabela
          legenda="Vendas que se repetem"
          colunas={colunas}
          linhas={dados}
          chave={(r) => r.id}
          vazio={<Vazio titulo="Nenhuma venda que se repete" icone={Repeat} />}
        />
      </Cartao>
      {(formulario || vendaBase) && (
        <Formulario
          repeticao={formulario?.repeticao}
          vendaBase={formulario ? undefined : vendaBase}
          aoFechar={fechar}
          aoSalvar={() => {
            fechar()
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== undefined}
        titulo="Excluir"
        mensagem={`Excluir "${excluindo?.nome}"? Os pedidos já feitos continuam.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(undefined)}
        aoConfirmar={() => {
          const id = excluindo!.id
          setExcluindo(undefined)
          void executar(excluirRepeticao(id), 'Excluída.')
        }}
      />
    </div>
  )
}

interface FormularioProps {
  repeticao?: VendaRepetida
  /** Pedido de venda usado como modelo, quando se veio do detalhe dele. */
  vendaBase?: number
  aoFechar: () => void
  aoSalvar: () => void
}

function Formulario({ repeticao, vendaBase, aoFechar, aoSalvar }: FormularioProps) {
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    repeticao ? { id: repeticao.clienteId, nome: repeticao.clienteNome } : null,
  )
  const [nome, setNome] = useState(repeticao?.nome ?? '')
  const [intervalo, setIntervalo] = useState(String(repeticao?.intervalo ?? 1))
  const [unidade, setUnidade] = useState<UnidadeRepeticao>(repeticao?.unidade ?? 'MESES')
  const [data, setData] = useState(repeticao?.proximaData ?? hoje())
  const [observacoes, setObservacoes] = useState(repeticao?.observacoes ?? '')
  const [itens, setItens] = useState(repeticao?.itens ?? [])
  const [salvando, setSalvando] = useState(false)
  const [preenchida, setPreenchida] = useState(false)

  const [carregarBase] = useState(() => () => (vendaBase ? buscarVenda(vendaBase) : Promise.resolve(null)))
  const { dados: base } = useConsulta(carregarBase)
  if (base && !preenchida) {
    setPreenchida(true)
    if (base.cliente) setCliente({ id: base.cliente.id, nome: base.clienteNome })
    setItens(base.itens.map((i) => ({ produtoId: i.produto.id, nome: i.nomeProduto ?? i.produto.nome, quantidade: i.quantidade })))
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    if (!cliente) {
      toast.error('Escolha o cliente.')
      return
    }
    setSalvando(true)
    try {
      await salvarRepeticao(
        {
          clienteId: cliente.id,
          nome,
          unidade,
          intervalo: Number(intervalo),
          proximaData: data,
          observacoes: observacoes.trim() || null,
          ativa: repeticao?.ativa ?? true,
          itens,
        },
        repeticao?.id,
      )
      toast.success('Salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={repeticao ? 'Editar venda que se repete' : 'Nova venda que se repete'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form="repeticao" carregando={salvando} disabled={itens.length === 0}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id="repeticao" onSubmit={(e) => void salvar(e)} className="flex flex-col gap-4">
        <Campo rotulo="Nome" required maxLength={120} placeholder="Ex.: Ração do mês" value={nome} onChange={(e) => setNome(e.target.value)} />
        <CampoCliente cliente={cliente} aoMudar={setCliente} />
        <div className="grid gap-3 sm:grid-cols-3">
          <Campo rotulo="A cada" type="number" min={1} max={365} required value={intervalo} onChange={(e) => setIntervalo(e.target.value)} />
          <Selecao
            rotulo="Período"
            opcoes={[
              { valor: 'DIAS', texto: 'dias' },
              { valor: 'SEMANAS', texto: 'semanas' },
              { valor: 'MESES', texto: 'meses' },
            ]}
            value={unidade}
            onChange={(e) => setUnidade(e.target.value as UnidadeRepeticao)}
          />
          <Campo rotulo="Próximo pedido" type="date" required value={data} onChange={(e) => setData(e.target.value)} />
        </div>
        <BuscaProduto
          aoEscolher={(p) =>
            setItens((atuais) =>
              atuais.some((i) => i.produtoId === p.id)
                ? atuais
                : [...atuais, { produtoId: p.id, nome: p.nome, quantidade: 1 }],
            )
          }
        />
        <ul className="divide-y divide-borda">
          {itens.map((item) => (
            <li key={item.produtoId} className="flex items-end gap-3 py-2">
              <span className="min-w-0 flex-1">{item.nome}</span>
              <div className="w-24">
                <Campo
                  rotulo="Qtd."
                  type="number"
                  min={0.001}
                  step="any"
                  required
                  value={item.quantidade || ''}
                  onChange={(e) =>
                    setItens((atuais) =>
                      atuais.map((i) => (i.produtoId === item.produtoId ? { ...i, quantidade: Number(e.target.value) } : i)),
                    )
                  }
                />
              </div>
              <BotaoIcone icone={Trash2} dica="Tirar" alvo={item.nome} onClick={() => setItens((a) => a.filter((i) => i.produtoId !== item.produtoId))} />
            </li>
          ))}
        </ul>
        <AreaTexto rotulo="Observações" rows={2} maxLength={500} value={observacoes} onChange={(e) => setObservacoes(e.target.value)} />
      </form>
    </Modal>
  )
}

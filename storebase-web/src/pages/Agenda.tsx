import { CalendarPlus, Check, ChevronLeft, ChevronRight, Pencil, Plus, RotateCcw, Trash2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { FormularioTarefa } from '../components/agenda/FormularioTarefa'
import { AGENDA_MUDOU } from '../components/layout/Lembretes'
import {
  Botao,
  BotaoIcone,
  Cartao,
  Confirmacao,
  Etiqueta,
  ResultadoConsulta,
  Selecao,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useAuth } from '../hooks/useAuth'
import { useConsulta } from '../hooks/useConsulta'
import { buscarMes, concluirTarefa, excluirTarefa, listarResponsaveis } from '../services/agenda'
import type { EventoAgenda, MesAgenda, Tarefa, TarefaEntrada } from '../types/agenda'
import { linkGoogleAgenda, quando, VINCULOS } from '../utils/agenda'
import { dataIso, mesAnterior, nomeMes } from '../utils/datas'
import { formatarData } from '../utils/formatadores'
import { mesAtual } from '../utils/plano'

const SEMANA = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb']

function proximoMes(mes: string): string {
  const [ano, numero] = mes.split('-').map(Number)
  return dataIso(new Date(ano, numero, 1)).slice(0, 7)
}

type Formulario = { tarefa: Tarefa | null; inicial: Partial<TarefaEntrada> & { vinculo?: string } }

export function Agenda() {
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  const [hoje] = useState(() => dataIso(new Date()))
  const [mes, setMes] = useState(() => mesAtual())
  /** Nulo: o mês inteiro. */
  const [dia, setDia] = useState<string | null>(hoje)
  const [pessoa, setPessoa] = useState('')
  const [formulario, setFormulario] = useState<Formulario>()
  const { dados: pessoas } = useConsulta(listarResponsaveis)
  const consultar = useCallback(() => buscarMes(mes, Number(pessoa) || undefined), [mes, pessoa])
  const [versao, setVersao] = useState(0)

  function atualizar() {
    setVersao((anterior) => anterior + 1)
    window.dispatchEvent(new Event(AGENDA_MUDOU))
  }

  function irPara(novo: string) {
    setMes(novo)
    setDia(novo === mesAtual() ? hoje : null)
  }

  const nova = (inicial: Formulario['inicial'] = {}) =>
    setFormulario({ tarefa: null, inicial: { data: dia ?? `${mes}-01`, ...inicial } })

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="flex items-center gap-1">
            <BotaoIcone icone={ChevronLeft} dica="Mês anterior" alvo={nomeMes(mes)} onClick={() => irPara(mesAnterior(mes))} />
            <h2 className="min-w-44 text-center text-lg font-semibold first-letter:uppercase">{nomeMes(mes)}</h2>
            <BotaoIcone icone={ChevronRight} dica="Próximo mês" alvo={nomeMes(mes)} onClick={() => irPara(proximoMes(mes))} />
          </div>
          <Botao variante="secundario" onClick={() => irPara(mesAtual())}>
            Hoje
          </Botao>
          {administrador && (
            <Selecao
              rotulo="De quem"
              textoVazio="Todos"
              opcoes={(pessoas ?? []).map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
              value={pessoa}
              onChange={(evento) => setPessoa(evento.target.value)}
            />
          )}
          <div className="ml-auto">
            <Botao onClick={() => nova()}>
              <Plus aria-hidden className="size-4" /> Nova tarefa
            </Botao>
          </div>
        </div>
      </Cartao>

      <ResultadoConsulta key={versao} consultar={consultar}>
        {(dados) => (
          <Conteudo
            dados={dados}
            mes={mes}
            dia={dia}
            hoje={hoje}
            aoEscolherDia={setDia}
            aoEditar={(tarefa) => setFormulario({ tarefa, inicial: {} })}
            aoCriar={nova}
            aoMudar={atualizar}
          />
        )}
      </ResultadoConsulta>

      {formulario && (
        <FormularioTarefa
          tarefa={formulario.tarefa}
          inicial={formulario.inicial}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            atualizar()
          }}
        />
      )}
    </div>
  )
}

interface ConteudoProps {
  dados: MesAgenda
  mes: string
  dia: string | null
  hoje: string
  aoEscolherDia: (dia: string | null) => void
  aoEditar: (tarefa: Tarefa) => void
  aoCriar: (inicial: Formulario['inicial']) => void
  aoMudar: () => void
}

function Conteudo({ dados, mes, dia, hoje, aoEscolherDia, aoEditar, aoCriar, aoMudar }: ConteudoProps) {
  const [ano, numero] = mes.split('-').map(Number)
  const vazios = new Date(ano, numero - 1, 1).getDay()
  const dias = Array.from({ length: new Date(ano, numero, 0).getDate() }, (_, i) =>
    dataIso(new Date(ano, numero - 1, i + 1)),
  )
  const tarefas = dados.tarefas.filter((tarefa) => !dia || tarefa.data === dia)
  const eventos = dados.eventos.filter((evento) => !dia || evento.data === dia)
  const feriados = dados.feriados.filter((feriado) => !dia || feriado.data === dia)
  // As atrasadas do próprio dia escolhido já estão na lista dele.
  const atrasadas = dados.atrasadas.filter((tarefa) => tarefa.data !== dia)

  return (
    <div className="flex flex-col gap-4 xl:flex-row xl:items-start">
      <Cartao className="xl:w-[28rem] xl:shrink-0">
        <div className="grid grid-cols-7 gap-1 text-center text-sm">
          {SEMANA.map((nome) => (
            <span key={nome} className="py-1 font-semibold text-texto-suave">
              {nome}
            </span>
          ))}
          {Array.from({ length: vazios }, (_, i) => (
            <span key={`vazio-${i}`} />
          ))}
          {dias.map((data) => {
            const abertas = dados.tarefas.filter((t) => t.data === data && !t.concluidaEm).length
            const contas = dados.eventos.filter((e) => e.data === data).length
            const feriado = dados.feriados.filter((f) => f.data === data).map((f) => f.nome).join(', ')
            const resumo = [
              feriado,
              abertas && `${abertas} ${abertas === 1 ? 'tarefa' : 'tarefas'}`,
              contas && `${contas} ${contas === 1 ? 'vencimento ou ordem' : 'vencimentos ou ordens'}`,
            ]
              .filter(Boolean)
              .join(', ')
            return (
              <button
                key={data}
                type="button"
                aria-pressed={dia === data}
                aria-label={`${formatarData(data)}${resumo ? `: ${resumo}` : ''}`}
                title={resumo || undefined}
                onClick={() => aoEscolherDia(dia === data ? null : data)}
                className={`flex min-h-12 flex-col items-center justify-center rounded-md border ${
                  dia === data ? 'border-primaria bg-primaria text-white' : 'border-borda hover:bg-realce'
                } ${data === hoje ? 'font-bold underline' : ''} ${feriado && dia !== data ? 'bg-aviso-fundo text-aviso-texto' : ''}`}
              >
                {Number(data.slice(8))}
                <span aria-hidden className="flex h-2 gap-1">
                  {abertas > 0 && <span className="size-1.5 rounded-full bg-current" />}
                  {contas > 0 && <span className="size-1.5 rounded-full border border-current" />}
                </span>
              </button>
            )
          })}
        </div>
        <p className="mt-3 text-xs text-texto-suave">
          Dia colorido: feriado. Ponto cheio: tarefa aberta. Ponto vazado: conta ou ordem de serviço. Clique no dia marcado para ver o mês
          inteiro.
        </p>
      </Cartao>

      <div className="flex min-w-0 flex-1 flex-col gap-4">
        {feriados.length > 0 && (
          <Cartao titulo={dia ? 'Feriado' : 'Feriados do mês'}>
            <ul className="text-sm">
              {feriados.map((feriado) => (
                <li key={`${feriado.data}-${feriado.nome}`}>
                  {formatarData(feriado.data)}: {feriado.nome}
                  {feriado.local && ' (local)'}
                </li>
              ))}
            </ul>
          </Cartao>
        )}
        {atrasadas.length > 0 && (
          <Cartao titulo={`Atrasadas (${atrasadas.length})`}>
            <Lista tarefas={atrasadas} aoEditar={aoEditar} aoMudar={aoMudar} />
          </Cartao>
        )}
        <Cartao titulo={dia ? `Tarefas de ${formatarData(dia)}` : 'Tarefas do mês'}>
          {tarefas.length ? (
            <Lista tarefas={tarefas} aoEditar={aoEditar} aoMudar={aoMudar} />
          ) : (
            <p className="text-sm text-texto-suave">Nenhuma tarefa.</p>
          )}
        </Cartao>
        {eventos.length > 0 && (
          <Cartao titulo="Vencimentos e ordens de serviço">
            <Eventos eventos={eventos} aoCriar={aoCriar} />
          </Cartao>
        )}
      </div>
    </div>
  )
}

function Lista({
  tarefas,
  aoEditar,
  aoMudar,
}: {
  tarefas: Tarefa[]
  aoEditar: (tarefa: Tarefa) => void
  aoMudar: () => void
}) {
  const sessao = useAuth().sessao
  const { pode } = useAcesso()
  const [aExcluir, setAExcluir] = useState<Tarefa>()

  async function fazer(acao: Promise<void>, mensagem: string) {
    try {
      await acao
      toast.success(mensagem)
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(undefined)
    }
  }

  return (
    <>
    <ul className="flex flex-col divide-y divide-borda">
      {tarefas.map((tarefa) => (
        <li key={tarefa.id} className="flex flex-wrap items-start justify-between gap-2 py-3">
          <div className="min-w-0 flex-1">
            <p className={`font-medium ${tarefa.concluidaEm ? 'line-through' : ''}`}>{tarefa.titulo}</p>
            <p className="text-sm text-texto-suave">
              {quando(tarefa)} · {tarefa.responsavel}
              {tarefa.criadaPorId !== tarefa.responsavelId && ` (pedido de ${tarefa.criadaPor})`}
            </p>
            {tarefa.vinculoTipo && tarefa.vinculo && (
              <p className="text-sm">
                {pode(VINCULOS[tarefa.vinculoTipo].caminho) ? (
                  <Link to={VINCULOS[tarefa.vinculoTipo].caminho} className="underline">
                    {tarefa.vinculo}
                  </Link>
                ) : (
                  tarefa.vinculo
                )}
              </p>
            )}
            {tarefa.descricao && <p className="text-sm whitespace-pre-line">{tarefa.descricao}</p>}
            {tarefa.concluidaEm && <Etiqueta tom="sucesso">Concluída por {tarefa.concluidaPor}</Etiqueta>}
          </div>
          <div className="flex flex-wrap items-center gap-1">
            <Botao
              variante="secundario"
              onClick={() =>
                void fazer(
                  concluirTarefa(tarefa.id, !tarefa.concluidaEm),
                  tarefa.concluidaEm ? 'Tarefa reaberta.' : 'Tarefa concluída.',
                )
              }
            >
              {tarefa.concluidaEm ? (
                <RotateCcw aria-hidden className="size-4" />
              ) : (
                <Check aria-hidden className="size-4" />
              )}
              {tarefa.concluidaEm ? 'Reabrir' : 'Concluir'}
            </Botao>
            <a
              href={linkGoogleAgenda(tarefa)}
              target="_blank"
              rel="noreferrer"
              className="inline-flex min-h-10 items-center gap-2 rounded-md px-3 text-sm font-medium hover:bg-realce"
              aria-label={`Adicionar ao Google Agenda: ${tarefa.titulo}`}
            >
              <CalendarPlus aria-hidden className="size-4" /> Google Agenda
            </a>
            <BotaoIcone icone={Pencil} dica="Editar" alvo={tarefa.titulo} onClick={() => aoEditar(tarefa)} />
            {(sessao?.cargo === 'ADMINISTRADOR' || sessao?.id === tarefa.criadaPorId) && (
              <BotaoIcone icone={Trash2} dica="Excluir" alvo={tarefa.titulo} onClick={() => setAExcluir(tarefa)} />
            )}
          </div>
        </li>
      ))}
    </ul>
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir tarefa"
        mensagem={`"${aExcluir?.titulo}" vai para a Lixeira.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && void fazer(excluirTarefa(aExcluir.id), 'Tarefa excluída.')}
      />
    </>
  )
}

function Eventos({
  eventos,
  aoCriar,
}: {
  eventos: EventoAgenda[]
  aoCriar: (inicial: Formulario['inicial']) => void
}) {
  return (
    <ul className="flex flex-col divide-y divide-borda text-sm">
      {eventos.map((evento) => (
        <li key={`${evento.tipo}-${evento.id}`} className="flex flex-wrap items-center justify-between gap-2 py-2">
          <div className="min-w-0 flex-1">
            <Link to={VINCULOS[evento.tipo].caminho} className="font-medium underline">
              {evento.titulo}
            </Link>
            <span className="block text-texto-suave">
              {VINCULOS[evento.tipo].nome}, {formatarData(evento.data)}
            </span>
          </div>
          <Botao
            variante="discreto"
            onClick={() =>
              aoCriar({
                titulo: evento.titulo.slice(0, 120),
                data: evento.data,
                vinculoTipo: evento.tipo,
                vinculoId: evento.id,
                vinculo: evento.titulo,
              })
            }
          >
            <Plus aria-hidden className="size-4" /> Criar tarefa
          </Botao>
        </li>
      ))}
    </ul>
  )
}

import { CalendarPlus, ChevronLeft, ChevronRight, Clock } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { CartaoCompromisso } from '../components/ordens/CartaoCompromisso'
import { FormularioCompromisso } from '../components/ordens/FormularioCompromisso'
import { Botao, BotaoIcone, Campo, Cartao, Etiqueta, Modal, Selecao, Vazio } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { definirLimiteDoTecnico, periodoDaAgenda } from '../services/ordens'
import type { Compromisso, TecnicoAgenda } from '../types'
import { dataIso } from '../utils/datas'
import { formatarDuracao } from '../utils/duracao'
import { formatarData } from '../utils/formatadores'

const somarDias = (data: string, dias: number) => {
  const nova = new Date(`${data}T12:00:00`)
  nova.setDate(nova.getDate() + dias)
  return dataIso(nova)
}

/** Quem faz o quê em cada dia, com aviso quando o dia passa do limite da pessoa. */
export function AgendaTecnico() {
  const { pode } = useAcesso()
  const [data, setData] = useState(() => dataIso(new Date()))
  const [dias, setDias] = useState('1')
  const [tecnico, setTecnico] = useState('')
  const consultar = useCallback(() => periodoDaAgenda(data, Number(dias)), [data, dias])
  const { dados, ultimosDados, falhou, recarregar } = useConsulta(consultar)
  const [formulario, setFormulario] = useState<{ compromisso?: Compromisso; tecnicoId?: number; data?: string }>()
  const [limite, setLimite] = useState<TecnicoAgenda>()
  const periodo = dados ?? ultimosDados

  const listaDeDias = Array.from({ length: Number(dias) }, (_, i) => somarDias(data, i))
  const tecnicos = (periodo?.tecnicos ?? []).filter((t) => !tecnico || String(t.id) === tecnico)
  const podeCobrar = pode('/ordens-servico')

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <BotaoIcone icone={ChevronLeft} dica="Anterior" alvo="período" onClick={() => setData(somarDias(data, -Number(dias)))} />
          <Campo rotulo="Dia" type="date" value={data} onChange={(e) => e.target.value && setData(e.target.value)} />
          <BotaoIcone icone={ChevronRight} dica="Próximo" alvo="período" onClick={() => setData(somarDias(data, Number(dias)))} />
          <Selecao
            rotulo="Mostrar"
            opcoes={[
              { valor: '1', texto: 'Um dia' },
              { valor: '7', texto: 'Sete dias' },
            ]}
            value={dias}
            onChange={(e) => setDias(e.target.value)}
          />
          <Selecao
            rotulo="Profissional"
            textoVazio="Todos"
            opcoes={(periodo?.tecnicos ?? []).map((t) => ({ valor: String(t.id), texto: t.nome }))}
            value={tecnico}
            onChange={(e) => setTecnico(e.target.value)}
          />
          <div className="ml-auto">
            <Botao onClick={() => setFormulario({ data })}>
              <CalendarPlus aria-hidden className="size-4" /> Agendar
            </Botao>
          </div>
        </div>
      </Cartao>

      {falhou && (
        <Vazio
          titulo="Não foi possível carregar a agenda"
          acao={
            <Botao variante="secundario" onClick={recarregar}>
              Tentar novamente
            </Botao>
          }
        />
      )}

      {tecnicos.map((pessoa) => (
        <Cartao
          key={pessoa.id}
          titulo={pessoa.nome}
          acoes={
            <Botao variante="secundario" onClick={() => setLimite(pessoa)}>
              <Clock aria-hidden className="size-4" /> {formatarDuracao(pessoa.minutosDia)} por dia
            </Botao>
          }
        >
          <div className="flex flex-col gap-3">
            {listaDeDias.map((dia) => {
              const doDia = (periodo?.agendamentos ?? []).filter((a) => a.tecnicoId === pessoa.id && a.data === dia)
              const ocupado = doDia.reduce((soma, a) => soma + (a.situacao === 'FALTOU' ? 0 : a.minutos), 0)
              const passou = ocupado > pessoa.minutosDia
              return (
                <section key={dia} aria-label={`${pessoa.nome}, ${formatarData(dia)}`}>
                  <div className="mb-1 flex flex-wrap items-center gap-2 text-sm">
                    <h3 className="font-semibold">{formatarData(dia)}</h3>
                    <Etiqueta tom={passou ? 'erro' : ocupado ? 'sucesso' : 'neutro'}>
                      {ocupado ? `${formatarDuracao(ocupado)} marcadas` : 'livre'}
                    </Etiqueta>
                    {passou && (
                      <span className="font-medium text-erro-texto">
                        Sobrecarga de {formatarDuracao(ocupado - pessoa.minutosDia)}.
                      </span>
                    )}
                    <button
                      type="button"
                      className="ml-auto text-primaria underline"
                      onClick={() => setFormulario({ tecnicoId: pessoa.id, data: dia })}
                    >
                      Agendar neste dia
                    </button>
                  </div>
                  {doDia.length > 0 && (
                    <ul className="flex flex-col gap-2">
                      {doDia.map((compromisso) => (
                        <CartaoCompromisso
                          key={compromisso.id}
                          compromisso={compromisso}
                          podeCobrar={podeCobrar}
                          aoEditar={() => setFormulario({ compromisso })}
                          aoMudar={recarregar}
                        />
                      ))}
                    </ul>
                  )}
                </section>
              )
            })}
          </div>
        </Cartao>
      ))}

      {formulario && (
        <FormularioCompromisso
          {...formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      {limite && (
        <LimiteDoTecnico
          tecnico={limite}
          aoFechar={() => setLimite(undefined)}
          aoSalvar={() => {
            setLimite(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}

function LimiteDoTecnico({
  tecnico,
  aoFechar,
  aoSalvar,
}: {
  tecnico: TecnicoAgenda
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [horas, setHoras] = useState(String(tecnico.minutosDia / 60))

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    try {
      await definirLimiteDoTecnico(tecnico.id, horas === '' ? null : Math.round(Number(horas) * 60))
      toast.success('Limite salvo.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <Modal
      aberto
      titulo={`Horas por dia de ${tecnico.nome}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar}>
        <Campo
          rotulo="Horas por dia"
          type="number"
          min={0.5}
          max={24}
          step="0.5"
          dica="Vazio, vale o padrão de Configurações."
          value={horas}
          onChange={(e) => setHoras(e.target.value)}
        />
      </form>
    </Modal>
  )
}

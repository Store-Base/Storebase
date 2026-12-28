import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarServicos } from '../../services/nfse'
import { enderecoDaVisita, ordensParaAgendar, salvarCompromisso, tecnicosDaAgenda } from '../../services/ordens'
import type { Compromisso } from '../../types'
import { formatarCodigo } from '../../utils/formatadores'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { AreaTexto, Botao, CaixaMarcar, Campo, Modal, Selecao } from '../ui'

/** Marca (ou remarca) o horário de um profissional: de uma ordem de serviço ou uma reserva de cliente. */
export function FormularioCompromisso({
  compromisso,
  ordemId,
  tecnicoId,
  data,
  aoFechar,
  aoSalvar,
}: {
  compromisso?: Compromisso
  /** Sem ordem definida, o formulário pede para escolher uma. */
  ordemId?: number
  tecnicoId?: number
  data?: string
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const ordemFixa = compromisso?.ordemId ?? ordemId
  const { dados: tecnicos } = useConsulta(tecnicosDaAgenda)
  const [reserva, setReserva] = useState(!ordemFixa && !!compromisso)
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    compromisso?.clienteId
      ? { id: compromisso.clienteId, nome: compromisso.cliente, cpf: '' }
      : null,
  )
  const consultarOrdens = useCallback(
    () => (ordemFixa || reserva ? Promise.resolve([]) : ordensParaAgendar()),
    [ordemFixa, reserva],
  )
  const { dados: ordens } = useConsulta(consultarOrdens)
  const consultarServicos = useCallback(() => (reserva ? listarServicos() : Promise.resolve([])), [reserva])
  const { dados: servicos } = useConsulta(consultarServicos)
  const [campos, setCampos] = useState({
    ordemId: String(ordemFixa ?? ''),
    servicoId: String(compromisso?.servicoId ?? ''),
    tecnicoId: String(compromisso?.tecnicoId ?? tecnicoId ?? ''),
    data: compromisso?.data ?? data ?? '',
    inicio: compromisso?.inicio?.slice(0, 5) ?? '',
    minutos: String(compromisso?.minutos ?? 60),
    endereco: compromisso?.endereco ?? '',
    km: String(compromisso?.km ?? ''),
    valorDeslocamento: String(compromisso?.valorDeslocamento ?? ''),
    observacao: compromisso?.observacao ?? '',
  })
  const [visita, setVisita] = useState(compromisso?.visita ?? false)
  const [salvando, setSalvando] = useState(false)
  const cobrado = compromisso?.cobrado ?? false

  const campo = (nome: keyof typeof campos) => ({
    value: campos[nome],
    onChange: (e: { target: { value: string } }) => setCampos((a) => ({ ...a, [nome]: e.target.value })),
  })

  /** Ao virar visita, traz o endereço do cadastro do cliente, se ainda não houver um escrito. */
  async function marcarVisita(marcada: boolean, ordem = campos.ordemId) {
    setVisita(marcada)
    if (reserva || !marcada || !ordem || campos.endereco.trim()) return
    try {
      const endereco = await enderecoDaVisita(Number(ordem))
      setCampos((a) => (a.endereco.trim() ? a : { ...a, endereco }))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (reserva && !cliente) {
      toast.error('Escolha o cliente.')
      return
    }
    setSalvando(true)
    const numero = (texto: string) => (texto === '' ? null : Number(texto.replace(',', '.')))
    try {
      const aviso = await salvarCompromisso(
        {
          ordemId: reserva ? null : Number(campos.ordemId),
          clienteId: reserva ? cliente!.id : null,
          servicoId: reserva ? Number(campos.servicoId) : null,
          tecnicoId: Number(campos.tecnicoId),
          data: campos.data,
          inicio: campos.inicio || null,
          minutos: Number(campos.minutos),
          visita,
          endereco: visita ? campos.endereco : null,
          km: visita ? numero(campos.km) : null,
          valorDeslocamento: visita ? numero(campos.valorDeslocamento) : null,
          observacao: campos.observacao || null,
        },
        compromisso?.id,
      )
      if (aviso) toast.warning(aviso, { duration: 10000 })
      else toast.success('Compromisso salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={compromisso ? 'Remarcar' : 'Agendar'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} className="flex flex-col gap-4">
        {!ordemFixa && !compromisso && (
          <Selecao
            rotulo="O que marcar"
            opcoes={[
              { valor: 'ordem', texto: 'Ordem de serviço' },
              { valor: 'reserva', texto: 'Reserva de horário (sem ordem)' },
            ]}
            value={reserva ? 'reserva' : 'ordem'}
            onChange={(e) => {
              setReserva(e.target.value === 'reserva')
              setVisita(false)
            }}
          />
        )}
        {reserva ? (
          <>
            <CampoCliente cliente={cliente} aoMudar={setCliente} />
            <Selecao
              rotulo="Serviço"
              required
              textoVazio="Escolha o serviço"
              opcoes={(servicos ?? []).map((s) => ({ valor: String(s.id), texto: s.nome }))}
              value={campos.servicoId}
              onChange={(e) => {
                const minutos = servicos?.find((s) => String(s.id) === e.target.value)?.minutos
                setCampos((a) => ({
                  ...a,
                  servicoId: e.target.value,
                  minutos: minutos ? String(minutos) : a.minutos,
                }))
              }}
            />
          </>
        ) : (
          !ordemFixa && (
            <Selecao
              rotulo="Ordem de serviço"
              required
              textoVazio="Escolha a ordem"
              opcoes={(ordens ?? []).map((o) => ({
                valor: String(o.id),
                texto: `${formatarCodigo(o.id)}, ${o.cliente}, ${o.equipamento}`,
              }))}
              value={campos.ordemId}
              onChange={(e) => {
                setCampos((a) => ({ ...a, ordemId: e.target.value, endereco: '' }))
                setVisita(false)
              }}
            />
          )
        )}
        <Selecao
          rotulo="Profissional"
          required
          textoVazio="Escolha o profissional"
          opcoes={(tecnicos ?? []).map((t) => ({ valor: String(t.id), texto: t.nome }))}
          {...campo('tecnicoId')}
        />
        <div className="grid gap-4 sm:grid-cols-3">
          <Campo rotulo="Dia" type="date" required {...campo('data')} />
          <Campo rotulo="Hora" type="time" {...campo('inicio')} />
          <Campo rotulo="Duração (minutos)" type="number" min={5} step={5} required {...campo('minutos')} />
        </div>
        <CaixaMarcar
          rotulo="Visita externa (no endereço do cliente)"
          checked={visita}
          onChange={(e) => void marcarVisita(e.target.checked)}
        />
        {visita && (
          <>
            <Campo rotulo="Endereço da visita" required maxLength={300} {...campo('endereco')} />
            <div className="grid gap-4 sm:grid-cols-2">
              <Campo
                rotulo="Distância (km)"
                type="number"
                min={0}
                step="0.1"
                disabled={cobrado}
                {...campo('km')}
              />
              <Campo
                rotulo="Deslocamento (R$)"
                type="number"
                min={0}
                step="0.01"
                disabled={cobrado}
                dica={cobrado ? 'Já lançado na ordem.' : 'Vazio, soma a taxa de visita ao valor do km.'}
                {...campo('valorDeslocamento')}
              />
            </div>
          </>
        )}
        <AreaTexto rotulo="Observação" maxLength={300} {...campo('observacao')} />
      </form>
    </Modal>
  )
}

import { CalendarClock, CheckCircle2, Clock, Eye, Pencil, Plus, XCircle } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores, Modal,
  Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { atualizarReserva, cancelarReserva, historicoReserva, opcoesReserva, painelReservas, registrarReserva } from '../services/reservasVeiculo'
import type { AcaoReserva, ItemReserva, OpcoesReserva, PrazoReserva, ReservaVeiculo, SituacaoReserva } from '../types/reservaVeiculo'
import type { SituacaoSaida } from '../types/saidaVeiculo'
import { dataIso } from '../utils/datas'
import { formatarDataHora } from '../utils/formatadores'

const SITUACOES: Record<SituacaoReserva, string> = { AGENDADA: 'Agendada', UTILIZADA: 'Utilizada', CANCELADA: 'Cancelada' }
const PRAZOS: Record<PrazoReserva, string> = { FUTURA: 'Futura', EM_HORARIO: 'No horário', VENCIDA: 'Não utilizada no prazo', ENCERRADA: 'Encerrada' }
const ACOES: Record<AcaoReserva, string> = { CADASTRO: 'Cadastro', EDICAO: 'Edição', UTILIZACAO: 'Saída registrada', CANCELAMENTO: 'Cancelamento' }
const SAIDAS: Record<SituacaoSaida, string> = { EM_VIAGEM: 'Em viagem', RETORNADA: 'Retornada', CANCELADA: 'Cancelada' }

function situacaoTom(s: SituacaoReserva) { return s === 'UTILIZADA' ? 'sucesso' : s === 'AGENDADA' ? 'info' : 'neutro' }
function prazoTom(p: PrazoReserva) { return p === 'VENCIDA' ? 'erro' : p === 'EM_HORARIO' ? 'sucesso' : 'neutro' }
function intervaloInicial() {
  const hoje = new Date()
  const inicio = new Date(hoje)
  inicio.setDate(inicio.getDate() - 7)
  const fim = new Date(hoje)
  fim.setDate(fim.getDate() + 30)
  return { inicio: dataIso(inicio), fim: dataIso(fim) }
}
function horaLocal(d: Date) {
  return dataIso(d) + 'T' + String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0')
}

export default function ReservasFrota() {
  const { t } = useIdioma()
  const base = useConsulta(opcoesReserva)
  const [periodo, setPeriodo] = useState(intervaloInicial)
  const [veiculo, setVeiculo] = useState('')
  const [motorista, setMotorista] = useState('')
  const [situacao, setSituacao] = useState('')
  const [busca, setBusca] = useState('')
  const [form, setForm] = useState<ReservaVeiculo | 'nova' | null>(null)
  const [ver, setVer] = useState<ItemReserva | null>(null)
  const valido = !!periodo.inicio && !!periodo.fim && periodo.inicio <= periodo.fim
  const consultar = useCallback(() => valido ? painelReservas(periodo.inicio, periodo.fim) : Promise.resolve(null),
    [valido, periodo.inicio, periodo.fim])
  const painel = useConsulta(consultar)
  const r = painel.dados?.resumo
  const termo = busca.toLocaleLowerCase().trim()
  const linhas = (painel.dados?.registros ?? []).filter(({ reserva: x, prazo }) =>
    (!veiculo || String(x.veiculoId) === veiculo) && (!motorista || String(x.motoristaId) === motorista) &&
    (!situacao || (situacao === 'VENCIDA' ? prazo === 'VENCIDA' : x.situacao === situacao)) &&
    [x.destino, x.placa, x.numeroFrota, x.motoristaNome, x.solicitanteNome, x.finalidade].some(s => s?.toLocaleLowerCase().includes(termo)),
  )
  const colunas: Coluna<ItemReserva>[] = [
    { titulo: 'Veículo', celula: ({ reserva: x }) => <>{x.numeroFrota}<div className="text-xs text-texto-suave">{x.placa}</div></> },
    { titulo: 'Motorista', celula: ({ reserva: x }) => x.motoristaNome },
    { titulo: 'Solicitante', celula: ({ reserva: x }) => x.solicitanteNome },
    { titulo: 'Destino', celula: ({ reserva: x }) => <>{x.destino}<div className="text-xs text-texto-suave">{x.finalidade ?? '—'}</div></> },
    { titulo: 'Início', celula: ({ reserva: x }) => formatarDataHora(x.inicio) },
    { titulo: 'Término', celula: ({ reserva: x }) => formatarDataHora(x.fim) },
    { titulo: 'Situação', celula: ({ reserva: x, prazo }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={situacaoTom(x.situacao)}>{SITUACOES[x.situacao]}</Etiqueta>
      {x.situacao === 'AGENDADA' && <Etiqueta tom={prazoTom(prazo)}>{PRAZOS[prazo]}</Etiqueta>}
      {x.saidaSituacao && <Etiqueta tom="neutro">{SAIDAS[x.saidaSituacao]}</Etiqueta>}
    </div> },
    { titulo: 'Ações', celula: (item) => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver reserva')} alvo={item.reserva.destino} onClick={() => setVer(item)} />
      {item.reserva.situacao === 'AGENDADA' && <BotaoIcone icone={Pencil} dica={t('Editar reserva')} alvo={item.reserva.destino} onClick={() => setForm(item.reserva)} />}
    </div> },
  ]
  function atualizar() { painel.recarregar(); base.recarregar() }
  if (base.carregando) return <Carregando />
  if (base.falhou || !base.dados) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={base.recarregar}>Tentar novamente</Botao>} /></Cartao>
  const pode = base.dados.veiculos.some(v => v.situacao === 'DISPONIVEL') && base.dados.motoristas.some(m => m.ativo) && base.dados.funcionarios.length > 0
  return <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
    <Cartao>
      <div className="flex flex-wrap items-end gap-3">
        <Campo rotulo="Data inicial" type="date" value={periodo.inicio} onChange={e => setPeriodo({ ...periodo, inicio: e.target.value })} />
        <Campo rotulo="Data final" type="date" value={periodo.fim} onChange={e => setPeriodo({ ...periodo, fim: e.target.value })} />
        <Selecao rotulo="Veículo" textoVazio="Todos" value={veiculo} onChange={e => setVeiculo(e.target.value)}
          opcoes={base.dados.veiculos.map(v => ({ valor: String(v.id), texto: v.numeroFrota + ' · ' + v.placa }))} />
        <Selecao rotulo="Motorista" textoVazio="Todos" value={motorista} onChange={e => setMotorista(e.target.value)}
          opcoes={base.dados.motoristas.map(m => ({ valor: String(m.id), texto: m.nome }))} />
      </div>
      <p className="mt-2 text-sm text-texto-suave">{t('A agenda inclui todas as reservas cujo intervalo cruza o período. Indicadores consideram o período inteiro.')}</p>
      {!valido && <p role="alert" className="text-sm text-erro-texto">{t('Confira o período.')}</p>}
    </Cartao>
    {valido && r && <Indicadores itens={[
      { nome: 'Futuras', valor: r.futuras, icone: CalendarClock },
      { nome: 'No horário', valor: r.emHorario, icone: Clock, tom: r.emHorario ? 'sucesso' : 'neutro' },
      { nome: 'Não utilizadas no prazo', valor: r.vencidas, icone: Clock, tom: r.vencidas ? 'aviso' : 'neutro' },
      { nome: 'Utilizadas', valor: r.utilizadas, icone: CheckCircle2 },
      { nome: 'Canceladas', valor: r.canceladas, icone: XCircle },
    ]} />}
    {valido && <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-52">
          <Campo rotulo="Buscar reserva" type="search" placeholder={t('Destino, placa, motorista ou solicitante')} value={busca} onChange={e => setBusca(e.target.value)} />
        </div>
        <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={e => setSituacao(e.target.value)}
          opcoes={[...Object.entries(SITUACOES).map(([valor, texto]) => ({ valor, texto })), { valor: 'VENCIDA', texto: 'Não utilizada no prazo' }]} />
        <Botao disabled={!pode} onClick={() => setForm('nova')}><Plus className="size-4" aria-hidden /> Nova reserva</Botao>
      </div>
      {!pode && <p className="mb-3 text-sm text-texto-suave">{t('Cadastre veículo disponível, motorista ativo e funcionário da empresa para reservar.')}</p>}
      <TabelaPaginada ajustavel legenda="Agenda de reservas da frota" linhas={linhas} colunas={colunas} chave={i => i.reserva.id} carregando={painel.carregando}
        vazio={<Vazio icone={CalendarClock} titulo={painel.falhou ? 'Falha ao carregar reservas' : 'Nenhuma reserva encontrada'}
          acao={painel.falhou ? <Botao onClick={painel.recarregar}>Tentar novamente</Botao> : undefined} />} />
      <p className="mt-3 text-sm text-texto-suave">{t('A reserva não inicia viagens. Use Saídas e retornos no horário vigente para vincular e utilizar a reserva.')}</p>
    </Cartao>}
    {form && <FormularioReserva r={form === 'nova' ? null : form} base={base.dados} sugestaoVeiculo={veiculo} fechar={() => setForm(null)} atualizar={atualizar} />}
    {ver && <DetalheReserva item={ver} fechar={() => setVer(null)} atualizar={atualizar} />}
  </div>
}

function FormularioReserva({ r, base, sugestaoVeiculo, fechar, atualizar }: {
  r: ReservaVeiculo | null; base: OpcoesReserva; sugestaoVeiculo: string; fechar: () => void; atualizar: () => void
}) {
  const { t } = useIdioma()
  const [salvando, setSalvando] = useState(false)
  const [inicioPadrao, fimPadrao] = useState(() => {
    const a = new Date(Date.now() + 15 * 60_000)
    return [horaLocal(a), horaLocal(new Date(a.getTime() + 60 * 60_000))]
  })[0]
  const veiculos = base.veiculos.filter(v => v.situacao === 'DISPONIVEL')
  const motoristas = base.motoristas.filter(m => m.ativo)
  const solicitante = base.funcionarios.find(f => f.id === (r?.solicitanteId ?? base.funcionarioAtual))?.id ?? base.funcionarios[0]?.id
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    const texto = (campo: string) => String(f.get(campo) ?? '').trim()
    const inicio = texto('inicio'), fim = texto('fim')
    const dados = { solicitanteId: Number(texto('solicitante')),
      inicio: r && inicio === r.inicio.slice(0, 16) ? r.inicio : inicio,
      fim: r && fim === r.fim.slice(0, 16) ? r.fim : fim,
      destino: texto('destino'), finalidade: texto('finalidade') || null, observacoes: texto('observacoes') || null }
    if (!dados.inicio || !dados.fim || dados.inicio >= dados.fim) { toast.error(t('Confira o intervalo da reserva.')); return }
    setSalvando(true)
    try {
      if (r) await atualizarReserva(r.id, { ...dados, revisao: r.revisao })
      else await registrarReserva({ ...dados, veiculoId: Number(texto('veiculo')), motoristaId: Number(texto('motorista')) })
      toast.success(t('Reserva salva.')); fechar(); atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto aoFechar={fechar} titulo={r ? 'Editar reserva' : 'Nova reserva'} largura="grande">
    <form onSubmit={salvar} className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2">
        {r ? <>
          <Campo rotulo="Veículo" value={r.numeroFrota + ' · ' + r.placa} readOnly disabled />
          <Campo rotulo="Motorista" value={r.motoristaNome} readOnly disabled />
        </> : <>
          <Selecao rotulo="Veículo" name="veiculo" required defaultValue={veiculos.some(v => String(v.id) === sugestaoVeiculo) ? sugestaoVeiculo : ''}
            textoVazio="Escolha um veículo" opcoes={veiculos.map(v => ({ valor: String(v.id), texto: v.numeroFrota + ' · ' + v.placa + (v.emViagem ? ' · em viagem' : '') }))} />
          <Selecao rotulo="Motorista" name="motorista" required textoVazio="Escolha um motorista"
            opcoes={motoristas.map(m => ({ valor: String(m.id), texto: m.nome + ' · CNH até ' + m.validade + (m.emViagem ? ' · em viagem' : '') }))} />
        </>}
        <Selecao rotulo="Funcionário solicitante" name="solicitante" required defaultValue={solicitante === undefined ? '' : String(solicitante)}
          opcoes={base.funcionarios.map(f => ({ valor: String(f.id), texto: f.nome }))} />
        <Campo rotulo="Destino" name="destino" required maxLength={120} defaultValue={r?.destino ?? ''} />
        <Campo rotulo="Início da reserva" type="datetime-local" name="inicio" required defaultValue={r?.inicio.slice(0, 16) ?? inicioPadrao} />
        <Campo rotulo="Término da reserva" type="datetime-local" name="fim" required defaultValue={r?.fim.slice(0, 16) ?? fimPadrao} />
        <Campo rotulo="Finalidade" name="finalidade" maxLength={120} defaultValue={r?.finalidade ?? ''} />
      </div>
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} defaultValue={r?.observacoes ?? ''} />
      <p className="text-sm text-texto-suave">{t('O sistema confere conflitos de horário do veículo e motorista, viagens em aberto e validade da CNH. Para trocar veículo ou motorista, cancele a reserva e crie outra.')}</p>
      <div className="flex justify-end gap-2">
        <Botao variante="secundario" onClick={fechar} disabled={salvando}>Voltar</Botao>
        <Botao type="submit" carregando={salvando}>Salvar</Botao>
      </div>
    </form>
  </Modal>
}

function DetalheReserva({ item: { reserva: r, prazo }, fechar, atualizar }: { item: ItemReserva; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const consulta = useCallback(() => historicoReserva(r.id), [r.id])
  const eventos = useConsulta(consulta)
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function cancelar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!motivo.trim() || salvando) return
    setSalvando(true)
    try {
      await cancelarReserva(r.id, motivo.trim(), r.revisao)
      toast.success(t('Reserva cancelada.')); fechar(); atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto aoFechar={fechar} titulo={t('Reserva') + ' #' + r.id} largura="grande">
    <div className="space-y-4">
      <div className="flex flex-wrap gap-2">
        <Etiqueta tom={situacaoTom(r.situacao)}>{SITUACOES[r.situacao]}</Etiqueta>
        {r.situacao === 'AGENDADA' && <Etiqueta tom={prazoTom(prazo)}>{PRAZOS[prazo]}</Etiqueta>}
      </div>
      <dl className="grid gap-3 text-sm sm:grid-cols-2">
        {[['Veículo', r.numeroFrota + ' · ' + r.placa], ['Motorista', r.motoristaNome], ['Solicitante', r.solicitanteNome],
          ['Destino', r.destino], ['Início', formatarDataHora(r.inicio)], ['Término', formatarDataHora(r.fim)],
          ['Finalidade', r.finalidade], ['Observações', r.observacoes], ['Criada em', formatarDataHora(r.criadaEm)],
          ['Saída vinculada', r.saidaId ? '#' + r.saidaId + ' · ' + (r.saidaSituacao ? SAIDAS[r.saidaSituacao] : '') : null],
          ['Motivo do cancelamento', r.motivoCancelamento]].map(([rotulo, valor]) =>
          <div key={rotulo}><dt className="text-texto-suave">{t(rotulo ?? '')}</dt><dd className="break-words font-medium">{valor ?? '—'}</dd></div>)}
      </dl>
      <div className="border-t border-borda pt-4">
        <h3 className="mb-3 font-semibold">{t('Histórico da reserva')}</h3>
        {eventos.carregando && <Carregando />}
        {eventos.falhou && <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={eventos.recarregar}>Tentar novamente</Botao>} />}
        <ol className="space-y-3">
          {(eventos.dados ?? []).map(h => <li key={h.id} className="rounded-md border border-borda p-3 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2"><strong>{t(ACOES[h.acao])}</strong><span className="text-texto-suave">{formatarDataHora(h.registradaEm)}</span></div>
            <p>{h.usuarioNome ?? t('Sistema')} · {h.destino} · {h.solicitanteNome}</p>
            <p className="text-xs text-texto-suave">{formatarDataHora(h.inicio)} — {formatarDataHora(h.fim)}</p>
            {h.finalidade && <p>{h.finalidade}</p>}{h.observacoes && <p className="whitespace-pre-wrap">{h.observacoes}</p>}
            {h.saidaId && <p>{t('Saída')}: #{h.saidaId}</p>}{h.motivo && <p>{t('Motivo')}: {h.motivo}</p>}
          </li>)}
        </ol>
      </div>
      {r.situacao === 'AGENDADA' && <form onSubmit={cancelar} className="space-y-3 border-t border-borda pt-4">
        <AreaTexto rotulo="Motivo do cancelamento" maxLength={250} value={motivo} required onChange={e => setMotivo(e.target.value)} />
        <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Cancelar reserva</Botao>
      </form>}
    </div>
  </Modal>
}

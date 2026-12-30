import { AlertTriangle, CornerDownLeft, Eye, Gauge, MapPinned, Pencil, Plus, Route } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { atualizarSaida, cancelarSaida, opcoesSaida, painelSaidas, registrarRetorno, registrarSaida } from '../services/saidasVeiculo'
import type { ItemSaida, NivelCombustivel, OpcoesSaida, PrazoSaida, SaidaVeiculo, SituacaoSaida, VeiculoSaida } from '../types/saidaVeiculo'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarDataHora } from '../utils/formatadores'

const SITUACOES: Record<SituacaoSaida, string> = { EM_VIAGEM: 'Em viagem', RETORNADA: 'Retornada', CANCELADA: 'Cancelada' }
const PRAZOS: Record<PrazoSaida, string> = { SEM_PREVISAO: 'Sem previsão', NO_PRAZO: 'No prazo', ATRASADA: 'Atrasada', ENCERRADA: 'Encerrada' }
const NIVEIS: Record<NivelCombustivel, string> = { VAZIO: 'Vazio', UM_QUARTO: '1/4', MEIO: '1/2', TRES_QUARTOS: '3/4', CHEIO: 'Cheio' }
const opcoes = (mapa: Record<string, string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const dataHora = (d: string | null) => d ? formatarDataHora(d) : '—'
const rotuloVeiculo = (v: VeiculoSaida) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo
const situacaoTom = (s: SituacaoSaida) => s === 'RETORNADA' ? 'sucesso' : s === 'EM_VIAGEM' ? 'info' : 'neutro'
const prazoTom = (p: PrazoSaida) => p === 'ATRASADA' ? 'erro' : p === 'NO_PRAZO' ? 'sucesso' : 'neutro'

function duracao(minutos: number) {
  const dias = Math.floor(minutos / 1440), horas = Math.floor((minutos % 1440) / 60), min = minutos % 60
  return (dias ? dias + ' d ' : '') + (dias || horas ? horas + ' h ' : '') + min + ' min'
}

function periodoRapido(preset: string) {
  const fim = dataIso(new Date())
  if (preset === 'mes') return { dataInicio: fim.slice(0, 7) + '-01', dataFim: fim }
  if (preset === 'ano') return { dataInicio: fim.slice(0, 4) + '-01-01', dataFim: fim }
  return ultimosDias(preset === 'semana' ? 7 : 1)
}

export default function SaidasFrota() {
  const { t, idioma } = useIdioma()
  const { dados: base, carregando, falhou, recarregar: atualizarBase } = useConsulta(opcoesSaida)
  const [veiculo, setVeiculo] = useState('')
  const [preset, setPreset] = useState('mes')
  const [periodo, setPeriodo] = useState(() => periodoRapido('mes'))
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [form, setForm] = useState<SaidaVeiculo | 'nova' | null>(null)
  const [retorno, setRetorno] = useState<SaidaVeiculo | null>(null)
  const [detalhe, setDetalhe] = useState<ItemSaida | null>(null)
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consultar = useCallback(() => valido ? painelSaidas(veiculo, periodo.dataInicio, periodo.dataFim)
    : Promise.resolve(null), [valido, veiculo, periodo.dataInicio, periodo.dataFim])
  const painel = useConsulta(consultar)
  const numero = (v: number) => new Intl.NumberFormat(idioma).format(v)
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter(({ saida: s }) => (!situacao || situacao === s.situacao) &&
    [s.destino, s.motoristaNome, s.placa, s.numeroFrota, s.finalidade].some((v) => v?.toLocaleLowerCase().includes(termo)))
  const r = painel.dados?.resumo
  const colunas: Coluna<ItemSaida>[] = [
    { titulo: 'Veículo', celula: ({ saida: s }) => <>{s.numeroFrota}<div className="text-xs text-texto-suave">{s.placa}</div></> },
    { titulo: 'Motorista', celula: ({ saida: s }) => s.motoristaNome },
    { titulo: 'Destino', celula: ({ saida: s }) => <>{s.destino}<div className="text-xs text-texto-suave">{s.finalidade ?? '—'}</div></> },
    { titulo: 'Saída', celula: ({ saida: s }) => dataHora(s.saidaEm) },
    { titulo: 'Retorno', celula: ({ saida: s }) => s.situacao === 'EM_VIAGEM' ? <>{dataHora(s.retornoPrevisto)}<div className="text-xs text-texto-suave">{t('previsto')}</div></> : dataHora(s.retornoEm) },
    { titulo: 'Km', celula: ({ saida: s }) => s.kmRodados === null ? numero(s.kmSaida) : numero(s.kmSaida) + ' → ' + numero(s.kmRetorno ?? 0) + ' (' + numero(s.kmRodados) + ')', numerica: true },
    { titulo: 'Situação', celula: ({ saida: s, prazo }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={situacaoTom(s.situacao)}>{SITUACOES[s.situacao]}</Etiqueta>
      {s.situacao === 'EM_VIAGEM' && <Etiqueta tom={prazoTom(prazo)}>{PRAZOS[prazo]}</Etiqueta>}
      {s.avariasRetorno && <Etiqueta tom="aviso">Avarias no retorno</Etiqueta>}
    </div> },
    { titulo: 'Ações', celula: (item) => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver saída')} alvo={item.saida.destino} onClick={() => setDetalhe(item)} />
      {item.saida.situacao === 'EM_VIAGEM' && <>
        <BotaoIcone icone={CornerDownLeft} dica={t('Registrar retorno')} alvo={item.saida.destino} onClick={() => setRetorno(item.saida)} />
        <BotaoIcone icone={Pencil} dica={t('Editar saída')} alvo={item.saida.destino} onClick={() => setForm(item.saida)} />
      </>}
    </div> },
  ]
  function atualizar() { painel.recarregar(); atualizarBase() }
  if (carregando) return <Carregando />
  if (falhou || !base) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={atualizarBase}>Tentar novamente</Botao>} /></Cartao>
  if (!base.veiculos.length) return <Cartao><Vazio icone={Route} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para registrar saídas." /></Cartao>
  const podeSair = base.veiculos.some((v) => v.situacao === 'DISPONIVEL' && !v.emViagem) && base.motoristas.some((m) => m.ativo && !m.emViagem)

  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-64">
            <Selecao rotulo="Veículo" value={veiculo} textoVazio="Todos" onChange={(e) => setVeiculo(e.target.value)}
              opcoes={base.veiculos.map((v) => ({ valor: String(v.id), texto: rotuloVeiculo(v) }))} />
          </div>
          <Selecao rotulo="Período do histórico" value={preset} onChange={(e) => {
            setPreset(e.target.value)
            if (e.target.value !== 'personalizado') setPeriodo(periodoRapido(e.target.value))
          }} opcoes={[{ valor: 'hoje', texto: 'Hoje' }, { valor: 'semana', texto: 'Últimos 7 dias' }, { valor: 'mes', texto: 'Este mês' },
            { valor: 'ano', texto: 'Este ano' }, { valor: 'personalizado', texto: 'Personalizado' }]} />
          <Campo rotulo="Data inicial" type="date" value={periodo.dataInicio}
            onChange={(e) => { setPreset('personalizado'); setPeriodo({ ...periodo, dataInicio: e.target.value }) }} />
          <Campo rotulo="Data final" type="date" value={periodo.dataFim}
            onChange={(e) => { setPreset('personalizado'); setPeriodo({ ...periodo, dataFim: e.target.value }) }} />
        </div>
        <p className="mt-2 text-sm text-texto-suave">{t('Veículos em viagem aparecem em qualquer período. Retornos e cancelamentos usam a data do registro.')}</p>
        {!valido && <p role="alert" className="mt-2 text-sm text-erro-texto">{t('Confira o período.')}</p>}
      </Cartao>
      {valido && r && <Indicadores itens={[
        { nome: 'Em viagem', valor: r.emViagem, icone: Route },
        { nome: 'Atrasadas', valor: r.atrasadas, icone: AlertTriangle, tom: r.atrasadas ? 'erro' : 'neutro' },
        { nome: 'Retornos no período', valor: r.retornadas, icone: CornerDownLeft },
        { nome: 'Km rodados', valor: numero(r.kmRodados), icone: Gauge },
        { nome: 'Retornos com avarias', valor: r.comAvarias, icone: MapPinned, tom: r.comAvarias ? 'aviso' : 'neutro' },
      ]} />}
      {valido && <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52">
            <Campo rotulo="Buscar saída" type="search" placeholder={t('Destino, motorista ou placa')} value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={(e) => setSituacao(e.target.value)} opcoes={opcoes(SITUACOES)} />
          <Botao disabled={!podeSair} onClick={() => setForm('nova')}><Plus aria-hidden className="size-4" /> Registrar saída</Botao>
        </div>
        {!podeSair && <p className="mb-3 text-sm text-texto-suave">{t('Para registrar uma saída é preciso ter um veículo disponível e um motorista ativo, ambos fora de viagem.')}</p>}
        <TabelaPaginada ajustavel legenda="Saídas e retornos" linhas={linhas} colunas={colunas} chave={(a) => a.saida.id} carregando={painel.carregando}
          vazio={<Vazio icone={Route} titulo={painel.falhou ? 'Falha ao carregar saídas' : 'Nenhuma saída encontrada'}
            acao={painel.falhou ? <Botao onClick={painel.recarregar}>Tentar novamente</Botao> :
              busca || situacao ? <Botao variante="secundario" onClick={() => { setBusca(''); setSituacao('') }}>Limpar filtros</Botao> : undefined} />}
        />
        <p className="mt-3 text-sm text-texto-suave">{t('A situação do veículo continua manual. O sistema impede nova saída de quem já está em viagem, de veículo indisponível e de motorista com CNH vencida.')}</p>
      </Cartao>}
      {form && <FormularioSaida s={form === 'nova' ? null : form} base={base} sugestao={veiculo} fechar={() => setForm(null)} atualizar={atualizar} />}
      {retorno && <FormularioRetorno s={retorno} fechar={() => setRetorno(null)} atualizar={atualizar} />}
      {detalhe && <Detalhe item={detalhe} fechar={() => setDetalhe(null)} atualizar={atualizar} />}
    </div>
  )
}

function FormularioSaida({ s, base, sugestao, fechar, atualizar }: {
  s: SaidaVeiculo | null; base: OpcoesSaida; sugestao: string; fechar: () => void; atualizar: () => void
}) {
  const { t } = useIdioma()
  const [hoje] = useState(() => dataIso(new Date()))
  const livres = base.veiculos.filter((v) => v.situacao === 'DISPONIVEL' && !v.emViagem)
  const [veiculo, setVeiculo] = useState(String(livres.find((v) => String(v.id) === sugestao)?.id ?? livres[0]?.id ?? ''))
  const [salvando, setSalvando] = useState(false)
  const v = base.veiculos.find((x) => String(x.id) === veiculo)
  const motoristas = base.motoristas.filter((m) => m.ativo && !m.emViagem && m.validade >= hoje)
  const [motorista, setMotorista] = useState(String(motoristas[0]?.id ?? ''))
  const reservas = (base.reservas ?? []).filter(r => livres.some(v => v.id === r.veiculoId) && motoristas.some(m => m.id === r.motoristaId))
  const [reservaId, setReservaId] = useState('')
  const reserva = reservas.find(r => String(r.id) === reservaId)
  function escolherReserva(id: string) {
    setReservaId(id)
    const r = reservas.find(x => String(x.id) === id)
    if (r) { setVeiculo(String(r.veiculoId)); setMotorista(String(r.motoristaId)) }
  }
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    const ler = (campo: string) => String(f.get(campo) ?? '').trim()
    const opcional = (campo: string) => ler(campo) || null
    setSalvando(true)
    try {
      if (s) {
        await atualizarSaida(s.id, { destino: ler('destino'), finalidade: opcional('finalidade'), retornoPrevisto: opcional('retornoPrevisto'),
          avariasSaida: opcional('avariasSaida'), observacoes: opcional('observacoes'), revisao: s.revisao })
      } else {
        await registrarSaida({ veiculoId: Number(veiculo), motoristaId: Number(motorista), reservaId: reserva?.id ?? null, destino: ler('destino'),
          finalidade: opcional('finalidade'), retornoPrevisto: opcional('retornoPrevisto'), kmSaida: Number(ler('kmSaida')),
          combustivelSaida: ler('combustivel') as NivelCombustivel, avariasSaida: opcional('avariasSaida'), observacoes: opcional('observacoes') })
      }
      toast.success(t('Saída salva.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo={s ? 'Editar saída' : 'Registrar saída'} largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        {!s && reservas.length > 0 && <Selecao rotulo="Reserva vigente" value={reservaId} textoVazio="Saída sem reserva" onChange={e => escolherReserva(e.target.value)}
          opcoes={reservas.map(r => ({ valor: String(r.id), texto: '#' + r.id + ' · ' + r.destino + ' · até ' + formatarDataHora(r.fim) }))} />}
        <div className="grid gap-3 sm:grid-cols-2">
          {s ? <>
            <Campo rotulo="Veículo" value={s.numeroFrota + ' · ' + s.placa} disabled readOnly />
            <Campo rotulo="Motorista" value={s.motoristaNome} disabled readOnly />
          </> : <>
            <Selecao rotulo="Veículo" name="veiculo" value={veiculo} required disabled={!!reserva} onChange={(e) => setVeiculo(e.target.value)}
              opcoes={livres.map((x) => ({ valor: String(x.id), texto: rotuloVeiculo(x) }))} />
            <Selecao rotulo="Motorista" name="motorista" required value={motorista} disabled={!!reserva} onChange={e => setMotorista(e.target.value)}
              opcoes={motoristas.map((m) => ({ valor: String(m.id), texto: m.nome + ' · CNH ' + m.categoria }))} />
          </>}
          <Campo key={'destino-' + reservaId} rotulo="Destino" name="destino" maxLength={120} required defaultValue={s?.destino ?? reserva?.destino ?? ''} />
          <Campo key={'finalidade-' + reservaId} rotulo="Finalidade" name="finalidade" maxLength={120} defaultValue={s?.finalidade ?? reserva?.finalidade ?? ''} />
          <Campo key={'retorno-' + reservaId} rotulo="Retorno previsto" name="retornoPrevisto" type="datetime-local" max={reserva?.fim.slice(0, 16)}
            defaultValue={s?.retornoPrevisto?.slice(0, 16) ?? reserva?.fim.slice(0, 16) ?? ''} />
          {!s && <>
            <Campo key={veiculo} rotulo="Km de saída" name="kmSaida" type="number" min={v?.km ?? 0} max={2147483647} required defaultValue={v?.km ?? 0} />
            <Selecao rotulo="Combustível na saída" name="combustivel" defaultValue="CHEIO" opcoes={opcoes(NIVEIS)} />
          </>}
        </div>
        <AreaTexto rotulo="Avarias na saída" name="avariasSaida" maxLength={500} defaultValue={s?.avariasSaida ?? ''} />
        <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} defaultValue={s?.observacoes ?? ''} />
        <p className="text-sm text-texto-suave">{t('O horário da saída é o do registro. Motoristas com CNH vencida não aparecem na lista. Se houver reserva vigente, escolha-a; saídas sem reserva não podem ocupar horários reservados.')}</p>
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando} disabled={!s && (!livres.length || !motoristas.length)}>Salvar</Botao>
        </div>
      </form>
    </Modal>
  )
}

function FormularioRetorno({ s, fechar, atualizar }: { s: SaidaVeiculo; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [salvando, setSalvando] = useState(false)
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    const ler = (campo: string) => String(f.get(campo) ?? '').trim()
    setSalvando(true)
    try {
      await registrarRetorno(s.id, { kmRetorno: Number(ler('kmRetorno')), combustivelRetorno: ler('combustivel') as NivelCombustivel,
        avariasRetorno: ler('avarias') || null, observacoes: ler('observacoes') || null, revisao: s.revisao })
      toast.success(t('Retorno registrado.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo="Registrar retorno" largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        <p className="text-sm">{s.numeroFrota} · {s.placa} — {s.motoristaNome} → {s.destino}. {t('Km de saída')}: {s.kmSaida}.</p>
        <div className="grid gap-3 sm:grid-cols-2">
          <Campo rotulo="Km de retorno" name="kmRetorno" type="number" min={s.kmSaida} max={2147483647} required defaultValue={s.kmSaida} />
          <Selecao rotulo="Combustível no retorno" name="combustivel" defaultValue={s.combustivelSaida} opcoes={opcoes(NIVEIS)} />
        </div>
        <AreaTexto rotulo="Avarias no retorno" name="avarias" maxLength={500} />
        <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} defaultValue={s.observacoes ?? ''} />
        <p className="text-sm text-texto-suave">{t('O horário do retorno é o do registro. O hodômetro do veículo é atualizado se o km de retorno for maior.')}</p>
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando}>Registrar retorno</Botao>
        </div>
      </form>
    </Modal>
  )
}

function Detalhe({ item: { saida: s, prazo, minutos }, fechar, atualizar }: { item: ItemSaida; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function cancelar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando || !motivo.trim()) return
    setSalvando(true)
    try {
      await cancelarSaida(s.id, motivo, s.revisao)
      toast.success(t('Saída cancelada.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  const nivel = (n: NivelCombustivel | null) => n ? NIVEIS[n] : '—'
  return (
    <Modal aberto aoFechar={fechar} titulo="Ver saída" largura="grande">
      <div className="space-y-4">
        <div className="flex items-center gap-2"><Etiqueta tom={situacaoTom(s.situacao)}>{SITUACOES[s.situacao]}</Etiqueta>
          {s.situacao === 'EM_VIAGEM' && <Etiqueta tom={prazoTom(prazo)}>{PRAZOS[prazo]}</Etiqueta>}</div>
        <dl className="grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
          {[
            ['Veículo', s.numeroFrota + ' · ' + s.placa], ['Motorista', s.motoristaNome], ['Destino', s.destino],
            ['Finalidade', s.finalidade ?? '—'], ['Saída', dataHora(s.saidaEm)], ['Retorno previsto', dataHora(s.retornoPrevisto)],
            ['Retorno', dataHora(s.retornoEm)], ['Tempo fora', duracao(minutos)], ['Km de saída', s.kmSaida],
            ['Km de retorno', s.kmRetorno ?? '—'], ['Km rodados', s.kmRodados ?? '—'], ['Combustível na saída', t(nivel(s.combustivelSaida))],
            ['Combustível no retorno', t(nivel(s.combustivelRetorno))], ['Avarias na saída', s.avariasSaida ?? '—'],
            ['Avarias no retorno', s.avariasRetorno ?? '—'], ['Observações', s.observacoes ?? '—'],
          ].map(([nome, valor]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(String(nome))}</dt><dd>{valor}</dd></div>)}
        </dl>
        {s.situacao === 'CANCELADA' && <p className="text-sm">{t('Motivo do cancelamento')}: {s.motivoCancelamento}</p>}
        {s.situacao === 'EM_VIAGEM' && <form className="space-y-3 border-t border-borda pt-4" onSubmit={cancelar}>
          <AreaTexto rotulo="Motivo do cancelamento" value={motivo} required maxLength={250} onChange={(e) => setMotivo(e.target.value)} />
          <p className="text-sm text-texto-suave">{t('Cancele somente saídas registradas por engano. O histórico é preservado e o hodômetro não muda.')}</p>
          <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Cancelar saída</Botao>
        </form>}
      </div>
    </Modal>
  )
}

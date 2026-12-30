import { AlertTriangle, Banknote, CalendarClock, Eye, FileText, Pencil, Plus } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta,
  Indicadores, Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { andamentoMulta, historicoMulta, opcoesMultas, painelMultas, salvarMulta } from '../services/multasFrota'
import type { AcaoMulta, AndamentoMulta, ItemMulta, MultaFrota, OpcoesMulta, PrazoMulta, SituacaoMulta } from '../types/multaFrota'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarData, formatarDataHora } from '../utils/formatadores'

const SITUACOES: Record<SituacaoMulta, string> = {
  PENDENTE: 'Pendente', EM_CONTESTACAO: 'Em contestação', PAGA: 'Paga', ANULADA: 'Anulada',
}
const ACOES: Record<AcaoMulta, string> = {
  CADASTRADA: 'Cadastro', EDITADA: 'Edição', CONTESTADA: 'Registrar contestação',
  RETORNOU_PENDENCIA: 'Retornar à pendência', PAGAMENTO_REGISTRADO: 'Registrar pagamento',
  ANULADA: 'Registrar anulação', ARQUIVADA: 'Arquivar', DESARQUIVADA: 'Desarquivar',
}
const PRAZOS: Record<PrazoMulta, string> = {
  SEM_DATA: 'Sem data', NO_PRAZO: 'No prazo', PROXIMO: 'Até 7 dias', VENCIDO: 'Vencido', ENCERRADO: 'Encerrado',
}
const opcoes = (mapa: Record<string, string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const data = (d: string | null) => d ? formatarData(d) : '—'
const aberta = (s: SituacaoMulta) => s === 'PENDENTE' || s === 'EM_CONTESTACAO'
const situacaoTom = (s: SituacaoMulta) => s === 'PAGA' ? 'sucesso' : s === 'EM_CONTESTACAO' ? 'info' : s === 'PENDENTE' ? 'aviso' : 'neutro'
const prazoTom = (p: PrazoMulta) => p === 'VENCIDO' ? 'erro' : p === 'PROXIMO' ? 'aviso' : p === 'NO_PRAZO' ? 'sucesso' : 'neutro'
const rotuloVeiculo = (v: OpcoesMulta['veiculos'][number]) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo

function periodoRapido(preset: string) {
  const fim = dataIso(new Date())
  if (preset === 'mes') return { dataInicio: fim.slice(0, 7) + '-01', dataFim: fim }
  if (preset === 'ano') return { dataInicio: fim.slice(0, 4) + '-01-01', dataFim: fim }
  return ultimosDias(preset === 'semana' ? 7 : 1)
}
function Prazo({ dia, prazo }: { dia: string | null; prazo: PrazoMulta }) {
  return <div className="flex flex-col items-start gap-1"><span>{data(dia)}</span>
    {prazo !== 'ENCERRADO' && <Etiqueta tom={prazoTom(prazo)}>{PRAZOS[prazo]}</Etiqueta>}</div>
}

export default function MultasFrota() {
  const { t, idioma } = useIdioma()
  const base = useConsulta(opcoesMultas)
  const [veiculo, setVeiculo] = useState('')
  const [preset, setPreset] = useState('mes')
  const [periodo, setPeriodo] = useState(() => periodoRapido('mes'))
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [motorista, setMotorista] = useState('')
  const [prazo, setPrazo] = useState('')
  const [arquivamento, setArquivamento] = useState('ATIVAS')
  const [form, setForm] = useState<MultaFrota | 'nova' | null>(null)
  const [detalhe, setDetalhe] = useState<MultaFrota | null>(null)
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consultar = useCallback(() => valido ? painelMultas(veiculo, periodo.dataInicio, periodo.dataFim) : Promise.resolve(null),
    [veiculo, valido, periodo.dataInicio, periodo.dataFim])
  const painel = useConsulta(consultar)
  const moeda = (v: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter(({ multa: m, defesa, pagamento }) =>
    (!situacao || situacao === m.situacao) &&
    (!motorista || motorista === (m.motoristaId === null ? 'SEM' : String(m.motoristaId))) &&
    (!prazo || prazo === defesa || prazo === pagamento) &&
    (!arquivamento || (arquivamento === 'ATIVAS' ? !m.arquivadaEm : !!m.arquivadaEm)) &&
    [m.orgao, m.autoInfracao, m.codigoInfracao, m.descricao, m.placa, m.numeroFrota, m.motorista].some(v => v?.toLocaleLowerCase().includes(termo)))
  const r = painel.dados?.resumo
  const colunas: Coluna<ItemMulta>[] = [
    { titulo: 'Veículo', celula: ({ multa: m }) => <>{m.numeroFrota}<div className="text-xs text-texto-suave">{m.placa}</div></> },
    { titulo: 'Autuação', celula: ({ multa: m }) => <>{m.autoInfracao}<div className="text-xs text-texto-suave">{m.orgao}</div></> },
    { titulo: 'Infração', celula: ({ multa: m }) => <>{m.descricao}<div className="text-xs text-texto-suave">{data(m.dataInfracao)}</div></> },
    { titulo: 'Motorista', celula: ({ multa: m }) => m.motorista ?? '—' },
    { titulo: 'Prazo de defesa', celula: ({ multa: m, defesa }) => <Prazo dia={m.prazoDefesa} prazo={defesa} /> },
    { titulo: 'Vencimento do pagamento', celula: ({ multa: m, pagamento }) => <Prazo dia={m.vencimentoPagamento} prazo={pagamento} /> },
    { titulo: 'Valor informado', celula: ({ multa: m }) => moeda(m.valor), numerica: true },
    { titulo: 'Situação', celula: ({ multa: m }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={situacaoTom(m.situacao)}>{SITUACOES[m.situacao]}</Etiqueta>
      {m.arquivadaEm && <Etiqueta>Arquivada</Etiqueta>}</div> },
    { titulo: 'Ações', celula: ({ multa: m }) => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver multa')} alvo={m.autoInfracao} onClick={() => setDetalhe(m)} />
      {aberta(m.situacao) && <BotaoIcone icone={Pencil} dica={t('Editar multa')} alvo={m.autoInfracao} onClick={() => setForm(m)} />}
    </div> },
  ]
  function atualizar() { painel.recarregar(); base.recarregar() }
  if (base.carregando) return <Carregando />
  if (base.falhou || !base.dados) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={base.recarregar}>Tentar novamente</Botao>} /></Cartao>
  const { veiculos, motoristas } = base.dados
  if (!veiculos.length) return <Cartao><Vazio icone={FileText} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para registrar multas." /></Cartao>

  return <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
    <Cartao>
      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-64">
          <Selecao rotulo="Veículo" value={veiculo} textoVazio="Todos" onChange={e => setVeiculo(e.target.value)}
            opcoes={veiculos.map(v => ({ valor: String(v.id), texto: rotuloVeiculo(v) + (v.ativo ? '' : ' (Inativo)') }))} />
        </div>
        <Selecao rotulo="Período do histórico" value={preset} onChange={e => {
          setPreset(e.target.value); if (e.target.value !== 'personalizado') setPeriodo(periodoRapido(e.target.value))
        }} opcoes={[{ valor: 'hoje', texto: 'Hoje' }, { valor: 'semana', texto: 'Últimos 7 dias' }, { valor: 'mes', texto: 'Este mês' },
          { valor: 'ano', texto: 'Este ano' }, { valor: 'personalizado', texto: 'Personalizado' }]} />
        <Campo rotulo="Data inicial" type="date" value={periodo.dataInicio} onChange={e => { setPreset('personalizado'); setPeriodo({ ...periodo, dataInicio: e.target.value }) }} />
        <Campo rotulo="Data final" type="date" value={periodo.dataFim} onChange={e => { setPreset('personalizado'); setPeriodo({ ...periodo, dataFim: e.target.value }) }} />
      </div>
      <p className="mt-2 text-sm text-texto-suave">{t('As multas em aberto aparecem em qualquer período. As resolvidas usam a data de pagamento ou anulação informada.')}</p>
      {!valido && <p role="alert" className="mt-2 text-sm text-erro-texto">{t('Confira o período.')}</p>}
    </Cartao>
    {valido && r && <Indicadores itens={[
      { nome: 'Pendentes', valor: r.pendentes, icone: FileText },
      { nome: 'Em contestação', valor: r.emContestacao },
      { nome: 'Com prazo vencido', valor: r.prazosVencidos, tom: r.prazosVencidos ? 'erro' : 'neutro', icone: AlertTriangle, detalhe: String(r.prazosProximos) + ' ' + t('com prazo em até 7 dias') },
      { nome: 'Valor em aberto', valor: moeda(r.valorEmAberto), icone: Banknote },
      { nome: 'Pagas no período', valor: r.pagas, detalhe: moeda(r.totalPago), tom: 'sucesso' },
      { nome: 'Anuladas no período', valor: r.anuladas, icone: CalendarClock },
    ]} />}
    {valido && <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-52"><Campo rotulo="Buscar multa" type="search" placeholder={t('Auto, órgão, placa ou motorista')} value={busca} onChange={e => setBusca(e.target.value)} /></div>
        <Selecao rotulo="Motorista" value={motorista} textoVazio="Todos" onChange={e => setMotorista(e.target.value)}
          opcoes={[{ valor: 'SEM', texto: 'Não identificado' }, ...motoristas.map(m => ({ valor: String(m.id), texto: m.nome }))]} />
        <Selecao rotulo="Situação" value={situacao} textoVazio="Todas" onChange={e => setSituacao(e.target.value)} opcoes={opcoes(SITUACOES)} />
        <Selecao rotulo="Prazo informado" value={prazo} textoVazio="Todos" onChange={e => setPrazo(e.target.value)} opcoes={opcoes(PRAZOS)} />
        <Selecao rotulo="Arquivamento" value={arquivamento} textoVazio="Todos" onChange={e => setArquivamento(e.target.value)}
          opcoes={[{ valor: 'ATIVAS', texto: 'Não arquivadas' }, { valor: 'ARQUIVADAS', texto: 'Arquivadas' }]} />
        <Botao onClick={() => setForm('nova')}><Plus aria-hidden className="size-4" /> Nova multa</Botao>
      </div>
      <TabelaPaginada ajustavel legenda="Multas" linhas={linhas} colunas={colunas} chave={a => a.multa.id} carregando={painel.carregando}
        vazio={<Vazio icone={FileText} titulo={painel.falhou ? 'Falha ao carregar multas' : 'Nenhuma multa encontrada'}
          acao={painel.falhou ? <Botao onClick={painel.recarregar}>Tentar novamente</Botao> : undefined} />} />
      <p className="mt-3 text-sm text-texto-suave">{t('Prazos e valores são informados manualmente, inclusive durante uma contestação. Os indicadores consideram o veículo e o período, incluindo arquivadas; não representam consulta oficial ou movimentação financeira.')}</p>
    </Cartao>}
    {form && <Formulario multa={form === 'nova' ? null : form} base={base.dados} sugestao={veiculo} fechar={() => setForm(null)} atualizar={atualizar} />}
    {detalhe && <Detalhe multa={detalhe} fechar={() => setDetalhe(null)} atualizar={atualizar} aoAlterar={setDetalhe} />}
  </div>
}

function Formulario({ multa: m, base, sugestao, fechar, atualizar }: {
  multa: MultaFrota | null; base: OpcoesMulta; sugestao: string; fechar: () => void; atualizar: () => void
}) {
  const { t } = useIdioma()
  const [veiculo, setVeiculo] = useState(String(m?.veiculoId ?? (base.veiculos.find(v => String(v.id) === sugestao)?.id ?? base.veiculos[0]?.id ?? '')))
  const [salvando, setSalvando] = useState(false)
  const [hoje] = useState(() => dataIso(new Date()))

  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    const texto = (nome: string) => String(f.get(nome) ?? '').trim()
    const opcional = (nome: string) => texto(nome) || null
    setSalvando(true)
    try {
      await salvarMulta({
        veiculoId: Number(veiculo), motoristaId: opcional('motorista') ? Number(texto('motorista')) : null,
        orgao: texto('orgao'), autoInfracao: texto('auto'), codigoInfracao: opcional('codigo'), descricao: texto('descricao'),
        localInfracao: opcional('local'), dataInfracao: texto('infracao'), dataNotificacao: opcional('notificacao'),
        prazoDefesa: opcional('defesa'), vencimentoPagamento: opcional('vencimento'), valor: Number(texto('valor')),
        pontos: opcional('pontos') === null ? null : Number(texto('pontos')), observacoes: opcional('observacoes'), revisao: m?.revisao,
      }, m?.id)
      toast.success(t('Multa salva.')); atualizar(); fechar()
    } catch { /* A API já exibe o erro. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={m ? 'Editar multa' : 'Nova multa'} aoFechar={fechar} largura="grande">
    <form className="space-y-4" onSubmit={salvar}>
      <div className="grid gap-3 sm:grid-cols-2">
        <Selecao rotulo="Veículo" required disabled={!!m} value={veiculo} onChange={e => setVeiculo(e.target.value)}
          opcoes={base.veiculos.map(v => ({ valor: String(v.id), texto: rotuloVeiculo(v) + (v.ativo ? '' : ' (Inativo)') }))} />
        <Selecao rotulo="Motorista (opcional)" name="motorista" defaultValue={m?.motoristaId ?? ''} textoVazio="Não identificado"
          opcoes={base.motoristas.map(v => ({ valor: String(v.id), texto: v.nome + (v.ativo ? '' : ' (Inativo)') }))} />
        <Campo rotulo="Órgão autuador" name="orgao" required maxLength={100} defaultValue={m?.orgao ?? ''} />
        <Campo rotulo="Número do auto de infração" name="auto" required maxLength={60} defaultValue={m?.autoInfracao ?? ''} />
        <Campo rotulo="Código da infração" name="codigo" maxLength={30} defaultValue={m?.codigoInfracao ?? ''} />
        <Campo rotulo="Local da infração" name="local" maxLength={180} defaultValue={m?.localInfracao ?? ''} />
        <Campo rotulo="Data da infração" name="infracao" type="date" max={hoje} required defaultValue={m?.dataInfracao ?? hoje} />
        <Campo rotulo="Data da notificação" name="notificacao" type="date" max={hoje} defaultValue={m?.dataNotificacao ?? ''} />
        <Campo rotulo="Prazo de defesa ou recurso" name="defesa" type="date" defaultValue={m?.prazoDefesa ?? ''} />
        <Campo rotulo="Vencimento do pagamento" name="vencimento" type="date" defaultValue={m?.vencimentoPagamento ?? ''} />
        <Campo rotulo="Valor informado (R$)" name="valor" type="number" min="0.01" max="999999999999.99" step="0.01" required defaultValue={m?.valor ?? ''} />
        <Campo rotulo="Pontos informados (opcional)" name="pontos" type="number" min="0" max="99" step="1" defaultValue={m?.pontos ?? ''} />
      </div>
      <AreaTexto rotulo="Descrição da infração" name="descricao" required maxLength={250} defaultValue={m?.descricao ?? ''} />
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} defaultValue={m?.observacoes ?? ''} />
      <p className="text-sm text-texto-suave">{t('Preencha conforme a notificação oficial. O motorista é apenas um vínculo interno, sem atribuição automática de responsabilidade.')}</p>
      <div className="flex flex-wrap justify-end gap-2">
        <Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao>
        <Botao type="submit" carregando={salvando}>Salvar multa</Botao>
      </div>
    </form>
  </Modal>
}

function Detalhe({ multa: m, fechar, atualizar, aoAlterar }: {
  multa: MultaFrota; fechar: () => void; atualizar: () => void; aoAlterar: (m: MultaFrota) => void
}) {
  const { t, idioma } = useIdioma()
  const consulta = useCallback(() => historicoMulta(m.id), [m.id])
  const historico = useConsulta(consulta)
  const [acao, setAcao] = useState<AndamentoMulta['acao'] | ''>('')
  const [salvando, setSalvando] = useState(false)
  const [hoje] = useState(() => dataIso(new Date()))
  const moeda = (v: number | null) => v === null ? '—' : new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  const permitidas: AndamentoMulta['acao'][] = m.situacao === 'PENDENTE'
    ? ['CONTESTADA', 'PAGAMENTO_REGISTRADO', 'ANULADA'] : m.situacao === 'EM_CONTESTACAO'
      ? ['RETORNOU_PENDENCIA', 'PAGAMENTO_REGISTRADO', 'ANULADA'] : [m.arquivadaEm ? 'DESARQUIVADA' : 'ARQUIVADA']
  async function registrar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!acao || !permitidas.includes(acao)) return
    const f = new FormData(e.currentTarget)
    const opcional = (nome: string) => String(f.get(nome) ?? '').trim() || null
    setSalvando(true)
    try {
      const nova = await andamentoMulta(m.id, { acao, data: String(f.get('data')), detalhe: opcional('detalhe'),
        valorPago: acao === 'PAGAMENTO_REGISTRADO' ? Number(f.get('valorPago')) : null,
        referenciaPagamento: acao === 'PAGAMENTO_REGISTRADO' ? opcional('referencia') : null, revisao: m.revisao })
      aoAlterar(nova); setAcao(''); historico.recarregar(); atualizar()
      toast.success(t('Andamento registrado.'))
    } catch { /* A API já exibe o erro. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={t('Multa') + ' · ' + m.autoInfracao} aoFechar={fechar} largura="grande">
    <div className="space-y-4">
      <div className="flex flex-wrap gap-2"><Etiqueta tom={situacaoTom(m.situacao)}>{SITUACOES[m.situacao]}</Etiqueta>{m.arquivadaEm && <Etiqueta>Arquivada</Etiqueta>}</div>
      <dl className="grid gap-3 text-sm sm:grid-cols-2">
        {([
          ['Veículo', m.numeroFrota + ' · ' + m.placa], ['Motorista', m.motorista ?? '—'], ['Órgão', m.orgao], ['Auto de infração', m.autoInfracao],
          ['Código da infração', m.codigoInfracao ?? '—'], ['Local', m.localInfracao ?? '—'], ['Descrição', m.descricao], ['Data da infração', data(m.dataInfracao)],
          ['Data da notificação', data(m.dataNotificacao)], ['Prazo de defesa ou recurso', data(m.prazoDefesa)], ['Vencimento do pagamento', data(m.vencimentoPagamento)],
          ['Valor informado', moeda(m.valor)], ['Pontos informados', m.pontos === null ? '—' : String(m.pontos)], ['Data da resolução', data(m.dataResolucao)],
          ['Valor pago declarado', moeda(m.valorPago)], ['Referência do comprovante', m.referenciaPagamento ?? '—'],
          ['Arquivada em', m.arquivadaEm ? formatarDataHora(m.arquivadaEm) : '—'], ['Observações', m.observacoes ?? '—'],
        ]).map(([nome, texto]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(nome)}</dt><dd>{texto}</dd></div>)}
      </dl>
      <form className="space-y-3 border-t border-borda pt-4" onSubmit={registrar}>
        <Selecao rotulo="Registrar andamento" value={acao} textoVazio="Selecione" onChange={e => setAcao(e.target.value as typeof acao)}
          opcoes={permitidas.map(a => ({ valor: a, texto: ACOES[a] }))} />
        {acao && <div key={acao} className="space-y-3">
          <Campo rotulo="Data do ocorrido" name="data" type="date" required min={m.dataResolucao ?? m.dataInfracao} max={hoje} defaultValue={hoje} />
          {acao === 'PAGAMENTO_REGISTRADO' && <div className="grid gap-3 sm:grid-cols-2">
            <Campo rotulo="Valor pago declarado (R$)" name="valorPago" type="number" min="0.01" max="999999999999.99" step="0.01" required defaultValue={m.valor} />
            <Campo rotulo="Referência do comprovante" name="referencia" maxLength={120} />
          </div>}
          <AreaTexto rotulo={acao === 'PAGAMENTO_REGISTRADO' ? 'Observação do pagamento' : 'Motivo ou detalhes'} name="detalhe" required={acao !== 'PAGAMENTO_REGISTRADO'} maxLength={500} />
          <p className="text-sm text-texto-suave">{t(acao === 'PAGAMENTO_REGISTRADO'
            ? 'Registra a quitação declarada e encerra o acompanhamento. Não efetua pagamentos, verifica quitação ou movimenta o financeiro.'
            : acao === 'CONTESTADA' ? 'Registra uma contestação já feita fora do StoreBase; não protocola recurso nem suspende automaticamente os prazos.'
              : 'A ação preserva o histórico interno e não altera registros de órgãos externos.')}</p>
          <Botao type="submit" carregando={salvando}>Confirmar andamento</Botao>
        </div>}
      </form>
      <section className="space-y-2 border-t border-borda pt-4">
        <h3 className="font-semibold">{t('Histórico de andamentos')}</h3>
        {historico.carregando ? <Carregando /> : historico.falhou || !historico.dados
          ? <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={historico.recarregar}>Tentar novamente</Botao>} />
          : <ol className="space-y-2">{historico.dados.map(ev => <li key={ev.id} className="rounded-md border border-borda px-3 py-2 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-1"><strong>{t(ACOES[ev.acao])}</strong><span>{data(ev.dataEvento)}</span></div>
            {ev.detalhe && <p className="break-words">{ev.detalhe}</p>}
            <div className="text-xs text-texto-suave">{ev.usuario ?? '—'} · {formatarDataHora(ev.registradaEm)}</div>
          </li>)}</ol>}
      </section>
    </div>
  </Modal>
}

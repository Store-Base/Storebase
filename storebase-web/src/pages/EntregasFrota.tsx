import { AlertTriangle, CalendarDays, CheckCircle2, Eye, Package, Pencil, Plus, Truck, XCircle } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { consultarVendaEntrega, despacharEntrega, historicoEntrega, painelEntregas, registrarEventoEntrega, salvarEntrega, viagensEntrega } from '../services/entregasFrota'
import type { AcaoEntrega, EntregaFrota, ItemEntrega, SituacaoEntrega } from '../types/entregaFrota'
import { dataIso } from '../utils/datas'
import { formatarData, formatarDataHora } from '../utils/formatadores'

const SITUACOES: Record<SituacaoEntrega, string> = {
  PROGRAMADA: 'Programada', EM_ROTA: 'Em rota', ENTREGUE: 'Entregue', FALHA: 'Tentativa sem sucesso', CANCELADA: 'Cancelada',
}
const ACOES: Record<AcaoEntrega, string> = {
  CADASTRO: 'Cadastro', EDICAO: 'Edição', DESPACHO: 'Despacho', RECEBIMENTO: 'Recebimento',
  TENTATIVA: 'Tentativa sem sucesso', REPROGRAMACAO: 'Reprogramação', CANCELAMENTO: 'Cancelamento',
}
const TOM = (s: SituacaoEntrega) => s === 'ENTREGUE' ? 'sucesso' : s === 'EM_ROTA' ? 'info' : s === 'FALHA' ? 'aviso' : 'neutro'
type Operacao = 'despachar' | 'concluir' | 'falhar' | 'cancelar'
const OPERACOES: Record<Operacao, string> = {
  despachar: 'Despachar entrega', concluir: 'Confirmar recebimento', falhar: 'Registrar tentativa sem sucesso', cancelar: 'Cancelar entrega',
}

export default function EntregasFrota() {
  const { t } = useIdioma()
  const [fim, setFim] = useState(() => dataIso(new Date()))
  const [inicio, setInicio] = useState(() => dataIso(new Date()).slice(0, 7) + '-01')
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [soAtrasadas, setSoAtrasadas] = useState(false)
  const [form, setForm] = useState<EntregaFrota | 'nova' | null>(null)
  const [detalhe, setDetalhe] = useState<ItemEntrega | null>(null)
  const [operacao, setOperacao] = useState<{ e: EntregaFrota; acao: Operacao } | null>(null)
  const valido = !!inicio && !!fim && inicio <= fim
  const carregar = useCallback(() => valido ? painelEntregas(inicio, fim) : Promise.resolve(null), [inicio, fim, valido])
  const painel = useConsulta(carregar)
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter(({ entrega: e, atrasada }) =>
    (!situacao || e.situacao === situacao) && (!soAtrasadas || atrasada) &&
    [String(e.id), e.pedidoId?.toString(), e.destinatario, e.endereco, e.placa, e.motorista].some(v => v?.toLocaleLowerCase().includes(termo)))
  const r = painel.dados?.resumo
  const colunas: Coluna<ItemEntrega>[] = [
    { titulo: 'Entrega', celula: ({ entrega: e }) => <>#{e.id}<div className="text-xs text-texto-suave">{e.pedidoId ? 'Venda #' + e.pedidoId : t('Avulsa')}</div></> },
    { titulo: 'Destinatário', celula: ({ entrega: e }) => <>{e.destinatario}<div className="max-w-64 truncate text-xs text-texto-suave" title={e.endereco}>{e.endereco}</div></> },
    { titulo: 'Previsão', celula: ({ entrega: e }) => formatarData(e.previsao) },
    { titulo: 'Veículo e motorista', celula: ({ entrega: e }) => e.saidaId ? <>{e.placa}<div className="text-xs text-texto-suave">{e.motorista}</div></> : '—' },
    { titulo: 'Situação', celula: ({ entrega: e, atrasada }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={TOM(e.situacao)}>{t(SITUACOES[e.situacao])}</Etiqueta>
      {atrasada && <Etiqueta tom="erro">Atrasada</Etiqueta>}
      {e.vendaCancelada && <Etiqueta tom="erro">Venda cancelada</Etiqueta>}
    </div> },
    { titulo: 'Ações', celula: item => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver entrega')} alvo={item.entrega.destinatario} onClick={() => setDetalhe(item)} />
      {!item.entrega.vendaCancelada && ['PROGRAMADA', 'FALHA'].includes(item.entrega.situacao) &&
        <BotaoIcone icone={Pencil} dica={t(item.entrega.situacao === 'FALHA' ? 'Reprogramar entrega' : 'Editar entrega')} alvo={item.entrega.destinatario} onClick={() => setForm(item.entrega)} />}
      {!item.entrega.vendaCancelada && item.entrega.situacao === 'PROGRAMADA' &&
        <BotaoIcone icone={Truck} dica={t('Despachar entrega')} alvo={item.entrega.destinatario} onClick={() => setOperacao({ e: item.entrega, acao: 'despachar' })} />}
    </div> },
  ]
  function atualizar() { painel.recarregar() }
  return <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2">
    <Cartao>
      <div className="flex flex-wrap items-end gap-3">
        <Campo rotulo="Data inicial do histórico" type="date" value={inicio} onChange={e => setInicio(e.target.value)} />
        <Campo rotulo="Data final do histórico" type="date" value={fim} onChange={e => setFim(e.target.value)} />
      </div>
      <p className="mt-2 text-sm text-texto-suave">{t('Entregas pendentes, em rota e com tentativa sem sucesso aparecem em qualquer período. Entregues e canceladas usam a data de encerramento.')}</p>
      {!valido && <p role="alert" className="text-sm text-erro-texto">{t('Confira o período.')}</p>}
    </Cartao>
    {valido && r && <Indicadores itens={[
      { nome: 'Programadas', valor: r.programadas, icone: CalendarDays },
      { nome: 'Em rota', valor: r.emRota, icone: Truck },
      { nome: 'Entregues no período', valor: r.entregues, icone: CheckCircle2, tom: 'sucesso' },
      { nome: 'Tentativas sem sucesso', valor: r.falhas, icone: AlertTriangle, tom: r.falhas ? 'aviso' : 'neutro' },
      { nome: 'Atrasadas', valor: r.atrasadas, icone: AlertTriangle, tom: r.atrasadas ? 'erro' : 'neutro' },
      { nome: 'Canceladas no período', valor: r.canceladas, icone: XCircle },
    ]} />}
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-52">
          <Campo rotulo="Buscar entrega" type="search" placeholder={t('Número, cliente, endereço ou placa')} value={busca} onChange={e => setBusca(e.target.value)} />
        </div>
        <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={e => setSituacao(e.target.value)}
          opcoes={Object.entries(SITUACOES).map(([valor, texto]) => ({ valor, texto: t(texto) }))} />
        <label className="flex items-center gap-2 self-center text-sm"><input type="checkbox" checked={soAtrasadas} onChange={e => setSoAtrasadas(e.target.checked)} />{t('Só atrasadas')}</label>
        <Botao onClick={() => setForm('nova')}><Plus className="size-4" aria-hidden />Nova entrega</Botao>
      </div>
      {valido && <TabelaPaginada ajustavel legenda="Entregas" linhas={linhas} colunas={colunas} chave={i => i.entrega.id} carregando={painel.carregando}
        vazio={<Vazio icone={Package} titulo={painel.falhou ? 'Falha ao carregar entregas' : 'Nenhuma entrega encontrada'}
          acao={painel.falhou ? <Botao onClick={atualizar}>Tentar novamente</Botao> : undefined} />} />}
      <p className="mt-3 text-sm text-texto-suave">{t('Registre uma saída em Frota para despachar. Esta tela não altera estoque, vendas, financeiro ou notas fiscais.')}</p>
    </Cartao>
    {form && <Formulario entrega={form === 'nova' ? null : form} fechar={() => setForm(null)} atualizar={atualizar} />}
    {detalhe && <Detalhe item={detalhe} fechar={() => setDetalhe(null)} agir={(acao) => { setOperacao({ e: detalhe.entrega, acao }); setDetalhe(null) }} editar={() => { setForm(detalhe.entrega); setDetalhe(null) }} />}
    {operacao && <FormularioOperacao {...operacao} fechar={() => setOperacao(null)} atualizar={atualizar} />}
  </div>
}

function Formulario({ entrega: e, fechar, atualizar }: { entrega: EntregaFrota | null; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [pedido, setPedido] = useState('')
  const [vinculo, setVinculo] = useState(e?.pedidoId ?? null)
  const [destinatario, setDestinatario] = useState(e?.destinatario ?? '')
  const [endereco, setEndereco] = useState(e?.endereco ?? '')
  const [previsao, setPrevisao] = useState(() => e?.previsao ?? dataIso(new Date()))
  const [consultando, setConsultando] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function consultar() {
    if (!/^\d+$/.test(pedido) || Number(pedido) <= 0 || Number(pedido) > 2147483647) return
    setConsultando(true)
    try {
      const v = await consultarVendaEntrega(Number(pedido))
      setVinculo(v.id); setDestinatario(v.destinatario ?? ''); setEndereco(v.endereco)
      if (v.previsao) setPrevisao(v.previsao)
      toast.success(t('Venda localizada. Confira o endereço de entrega.'))
    } catch { /* O cliente HTTP informa a falha. */ } finally { setConsultando(false) }
  }
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando || consultando || (!e && pedido && vinculo !== Number(pedido))) return
    const f = new FormData(evento.currentTarget)
    setSalvando(true)
    try {
      await salvarEntrega({ pedidoId: vinculo, destinatario, endereco, previsao,
        observacoes: String(f.get('observacoes') ?? '').trim() || null, revisao: e?.revisao }, e?.id)
      toast.success(t('Entrega salva.')); fechar(); atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  const pendente = !e && !!pedido && vinculo !== Number(pedido)
  return <Modal aberto aoFechar={fechar} titulo={e ? e.situacao === 'FALHA' ? 'Reprogramar entrega' : 'Editar entrega' : 'Nova entrega'} largura="grande">
    <form className="space-y-4" onSubmit={salvar}>
      {e ? <Campo rotulo="Venda vinculada" readOnly disabled value={vinculo === null ? t('Avulsa') : '#' + vinculo} /> :
        <div className="space-y-2">
          <div className="flex flex-wrap items-end gap-2">
            <Campo rotulo="Número da venda (opcional)" type="number" min="1" max="2147483647" step="1" value={pedido} disabled={consultando}
              onChange={ev => { setPedido(ev.target.value); setVinculo(null); setDestinatario(''); setEndereco('') }} />
            <Botao type="button" variante="secundario" disabled={consultando || !/^\d+$/.test(pedido) || Number(pedido) <= 0 || Number(pedido) > 2147483647}
              onClick={consultar}>{consultando ? t('Consultando...') : t('Consultar venda')}</Botao>
          </div>
          <p className="text-sm text-texto-suave">{vinculo !== null ? t('Venda vinculada. Confira os dados abaixo.') : pendente ? t('Consulte a venda antes de salvar, ou apague o número para uma entrega avulsa.') : t('Deixe em branco para criar uma entrega avulsa.')}</p>
        </div>}
      <Campo rotulo="Destinatário" required maxLength={255} value={destinatario} onChange={ev => setDestinatario(ev.target.value)} />
      <AreaTexto rotulo="Endereço de entrega" required maxLength={500} value={endereco} onChange={ev => setEndereco(ev.target.value)} rows={3} />
      <Campo rotulo="Data prevista" required type="date" value={previsao} onChange={ev => setPrevisao(ev.target.value)} />
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} defaultValue={e?.observacoes ?? ''} rows={3} />
      {e?.situacao === 'FALHA' && <p className="text-sm text-texto-suave">{t('A tentativa anterior permanece no histórico. Despache novamente após programar.')}</p>}
      <div className="flex justify-end gap-2"><Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao>
        <Botao type="submit" disabled={salvando || consultando || pendente}>{salvando ? 'Salvando...' : 'Salvar entrega'}</Botao></div>
    </form>
  </Modal>
}

function FormularioOperacao({ e, acao, fechar, atualizar }: { e: EntregaFrota; acao: Operacao; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const consultar = useCallback(() => acao === 'despachar' ? viagensEntrega() : Promise.resolve([]), [acao])
  const viagens = useConsulta(consultar)
  const [salvando, setSalvando] = useState(false)
  const [saida, setSaida] = useState('')
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    setSalvando(true)
    try {
      if (acao === 'despachar') await despacharEntrega(e.id, Number(saida), e.revisao)
      else await registrarEventoEntrega(e.id, acao, String(f.get('detalhe') ?? ''), e.revisao)
      toast.success(t('Entrega atualizada.')); fechar(); atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto aoFechar={fechar} titulo={OPERACOES[acao]}>
    <form className="space-y-4" onSubmit={salvar}>
      <p className="text-sm">{e.destinatario} · #{e.id}</p>
      {acao === 'despachar' ? <>
        {viagens.carregando ? <Carregando /> : viagens.falhou ? <Vazio titulo="Falha ao carregar saídas" acao={<Botao type="button" onClick={viagens.recarregar}>Tentar novamente</Botao>} /> :
          <Selecao rotulo="Saída em viagem" textoVazio="Selecione" required value={saida} onChange={ev => setSaida(ev.target.value)}
            opcoes={(viagens.dados ?? []).map(v => ({ valor: String(v.id), texto: '#' + v.id + ' · ' + v.placa + ' · ' + v.motorista + ' · ' + v.destino }))} />}
        {!viagens.carregando && !viagens.falhou && !viagens.dados?.length && <p className="text-sm text-texto-suave">{t('Não há saídas em viagem. Registre uma saída em Frota → Saídas e retornos.')}</p>}
      </> : acao === 'concluir' ? <Campo rotulo="Quem recebeu" name="detalhe" required maxLength={150} /> :
        <AreaTexto rotulo={acao === 'falhar' ? 'Motivo da tentativa sem sucesso' : 'Motivo do cancelamento'} name="detalhe" required maxLength={250} rows={3} />}
      <div className="flex justify-end gap-2"><Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao>
        <Botao type="submit" disabled={salvando || (acao === 'despachar' && (!saida || viagens.carregando || viagens.falhou))}>{salvando ? 'Salvando...' : 'Confirmar'}</Botao></div>
    </form>
  </Modal>
}

function Detalhe({ item: { entrega: e, atrasada }, fechar, agir, editar }: { item: ItemEntrega; fechar: () => void; agir: (acao: Operacao) => void; editar: () => void }) {
  const { t } = useIdioma()
  const consultar = useCallback(() => historicoEntrega(e.id), [e.id])
  const h = useConsulta(consultar)
  return <Modal aberto aoFechar={fechar} titulo={t('Entrega') + ' #' + e.id} largura="grande">
    <div className="space-y-4">
      <div className="flex flex-wrap gap-2"><Etiqueta tom={TOM(e.situacao)}>{t(SITUACOES[e.situacao])}</Etiqueta>
        {atrasada && <Etiqueta tom="erro">Atrasada</Etiqueta>}{e.vendaCancelada && <Etiqueta tom="erro">Venda cancelada</Etiqueta>}</div>
      <dl className="grid gap-3 text-sm sm:grid-cols-2">
        <div><dt className="text-texto-suave">{t('Destinatário')}</dt><dd className="font-medium break-words">{e.destinatario}</dd></div>
        <div><dt className="text-texto-suave">{t('Venda vinculada')}</dt><dd>{e.pedidoId ? '#' + e.pedidoId : t('Avulsa')}</dd></div>
        <div className="sm:col-span-2"><dt className="text-texto-suave">{t('Endereço de entrega')}</dt><dd className="break-words">{e.endereco}</dd></div>
        <div><dt className="text-texto-suave">{t('Data prevista')}</dt><dd>{formatarData(e.previsao)}</dd></div>
        <div><dt className="text-texto-suave">{t('Saída')}</dt><dd>{e.saidaId ? '#' + e.saidaId + ' · ' + e.placa + ' · ' + e.motorista : '—'}</dd></div>
        {e.recebidaPor && <div><dt className="text-texto-suave">{t('Quem recebeu')}</dt><dd>{e.recebidaPor}</dd></div>}
        {e.encerradaEm && <div><dt className="text-texto-suave">{t('Encerrada em')}</dt><dd>{formatarDataHora(e.encerradaEm)}</dd></div>}
        {e.motivo && <div className="sm:col-span-2"><dt className="text-texto-suave">{t('Motivo')}</dt><dd className="break-words">{e.motivo}</dd></div>}
        {e.observacoes && <div className="sm:col-span-2"><dt className="text-texto-suave">{t('Observações')}</dt><dd className="whitespace-pre-wrap break-words">{e.observacoes}</dd></div>}
      </dl>
      {e.vendaCancelada && !['ENTREGUE', 'CANCELADA'].includes(e.situacao) && <p role="alert" className="text-sm text-erro-texto">{t('A venda foi cancelada. Resolva a entrega; o despacho e o recebimento estão bloqueados.')}</p>}
      <div className="flex flex-wrap gap-2">
        {!e.vendaCancelada && ['PROGRAMADA', 'FALHA'].includes(e.situacao) && <Botao variante="secundario" onClick={editar}>{e.situacao === 'FALHA' ? 'Reprogramar entrega' : 'Editar entrega'}</Botao>}
        {!e.vendaCancelada && e.situacao === 'PROGRAMADA' && <Botao onClick={() => agir('despachar')}>Despachar entrega</Botao>}
        {e.situacao === 'EM_ROTA' && <>
          {!e.vendaCancelada && <Botao onClick={() => agir('concluir')}>Confirmar recebimento</Botao>}
          <Botao variante="secundario" onClick={() => agir('falhar')}>Registrar tentativa sem sucesso</Botao>
        </>}
        {!['ENTREGUE', 'CANCELADA'].includes(e.situacao) && <Botao variante="secundario" onClick={() => agir('cancelar')}>Cancelar entrega</Botao>}
      </div>
      <h3 className="font-semibold">{t('Histórico da entrega')}</h3>
      {h.carregando ? <Carregando /> : h.falhou ? <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={h.recarregar}>Tentar novamente</Botao>} /> :
        <ol className="space-y-2">{h.dados?.map(v => <li key={v.id} className="rounded-lg border border-borda p-3 text-sm">
          <div className="flex flex-wrap justify-between gap-1"><strong>{t(ACOES[v.acao])}</strong><span className="text-texto-suave">{formatarDataHora(v.registradaEm)}</span></div>
          <div>{v.usuario ?? '—'} · {t('Previsão')}: {formatarData(v.previsao)}</div>
          {v.saidaId && <div>{t('Saída')} #{v.saidaId} · {v.placa} · {v.motorista}</div>}
          {v.detalhe && <div className="break-words">{v.detalhe}</div>}
        </li>)}</ol>}
    </div>
  </Modal>
}

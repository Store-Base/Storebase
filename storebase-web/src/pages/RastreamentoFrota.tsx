import { AlertTriangle, Eye, Link2, MapPin, Plus, RefreshCw, Truck } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { cancelarPosicaoEntrega, gerarLinkEntrega, historicoRastreamento, painelRastreamento, registrarPosicaoEntrega, revogarLinkEntrega } from '../services/rastreamentoEntrega'
import type { EtapaRastreamento, FonteRastreamento, ItemRastreamento, LinkCriado, PosicaoEntrega } from '../types/rastreamentoEntrega'
import type { SituacaoEntrega } from '../types/entregaFrota'
import { dataIso } from '../utils/datas'
import { formatarDataHora } from '../utils/formatadores'
import { OPCOES_UF } from '../utils/mapaBrasil'
import { linkMapa } from '../utils/mapas'

const ETAPAS: Record<EtapaRastreamento, string> = {
  EM_TRANSITO: 'Em trânsito', PROXIMO_DESTINO: 'Próximo ao destino', NO_DESTINO: 'No destino', OCORRENCIA: 'Ocorrência no trajeto',
}
const SITUACOES: Record<SituacaoEntrega, string> = {
  PROGRAMADA: 'Programada', EM_ROTA: 'Em rota', ENTREGUE: 'Entregue', FALHA: 'Tentativa sem sucesso', CANCELADA: 'Cancelada',
}
const tom = (s: SituacaoEntrega) => s === 'ENTREGUE' ? 'sucesso' : s === 'EM_ROTA' ? 'info' : s === 'FALHA' ? 'aviso' : 'neutro'
const local = (p: PosicaoEntrega) => p.cidade + ' / ' + p.uf
const mapa = (p: PosicaoEntrega) => p.latitude !== null && p.longitude !== null ? p.latitude + ',' + p.longitude : local(p) + ', Brasil'
const opcoes = (v: Record<string, string>) => Object.entries(v).map(([valor, texto]) => ({ valor, texto }))

export default function RastreamentoFrota() {
  const { t } = useIdioma()
  const integracoes = useIntegracoes()
  const [inicio, setInicio] = useState(() => dataIso(new Date()).slice(0, 7) + '-01')
  const [fim, setFim] = useState(() => dataIso(new Date()))
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [filtro, setFiltro] = useState('')
  const [form, setForm] = useState<ItemRastreamento | null>(null)
  const [historico, setHistorico] = useState<ItemRastreamento | null>(null)
  const [link, setLink] = useState<ItemRastreamento | null>(null)
  const valido = !!inicio && !!fim && inicio <= fim
  const consultar = useCallback(() => valido ? painelRastreamento(inicio, fim) : Promise.resolve(null), [valido, inicio, fim])
  const painel = useConsulta(consultar)
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter(({ entrega: e, ultimaPosicao: p, link: l }) =>
    (!situacao || e.situacao === situacao) &&
    (!filtro || (filtro === 'SEM' ? e.situacao === 'EM_ROTA' && !p : filtro === 'OCORRENCIA' ? e.situacao === 'EM_ROTA' && p?.etapa === 'OCORRENCIA' : !!l?.ativo)) &&
    [String(e.id), e.pedidoId?.toString(), e.destinatario, e.placa, e.motorista, p?.cidade, p?.uf].some(v => v?.toLocaleLowerCase().includes(termo)))
  const r = painel.dados?.resumo
  const colunas: Coluna<ItemRastreamento>[] = [
    { titulo: 'Entrega', celula: ({ entrega: e }) => <>#{e.id} · {e.destinatario}<div className="text-xs text-texto-suave">{t(SITUACOES[e.situacao])}</div></> },
    { titulo: 'Veículo e motorista', celula: ({ entrega: e }) => e.saidaId ? <>{e.placa}<div className="text-xs text-texto-suave">{e.motorista}</div></> : '—' },
    { titulo: 'Última posição da tentativa', celula: ({ ultimaPosicao: p }) => p ? <>{local(p)}<div className="text-xs text-texto-suave">{formatarDataHora(p.registradaEm)}</div></> : '—' },
    { titulo: 'Etapa declarada', celula: ({ entrega: e, ultimaPosicao: p }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={p?.etapa === 'OCORRENCIA' ? 'aviso' : tom(e.situacao)}>{p ? t(ETAPAS[p.etapa]) : t('Sem posição')}</Etiqueta>
      {e.vendaCancelada && <Etiqueta tom="erro">Venda cancelada</Etiqueta>}
    </div> },
    { titulo: 'Link do cliente', celula: ({ link: l }) => l?.ativo ? <><Etiqueta tom="sucesso">Ativo</Etiqueta><div className="text-xs text-texto-suave">{formatarDataHora(l.expiraEm)}</div></> : <Etiqueta tom="neutro">Inativo</Etiqueta> },
    { titulo: 'Ações', celula: item => <div className="flex flex-wrap gap-1">
      <BotaoIcone icone={Eye} dica={t('Histórico de rastreamento')} alvo={'#' + item.entrega.id} onClick={() => setHistorico(item)} />
      {item.entrega.situacao === 'EM_ROTA' && <BotaoIcone icone={Plus} dica={t('Registrar posição da entrega')} alvo={'#' + item.entrega.id} onClick={() => setForm(item)} />}
      {integracoes?.mapas && item.ultimaPosicao && <BotaoIcone icone={MapPin} dica={t('Abrir posição no mapa')} alvo={'#' + item.entrega.id}
        onClick={() => window.open(linkMapa(mapa(item.ultimaPosicao!)), '_blank', 'noopener,noreferrer')} />}
      <BotaoIcone icone={Link2} dica={t('Gerenciar link de acompanhamento')} alvo={'#' + item.entrega.id} onClick={() => setLink(item)} />
    </div> },
  ]
  const atualizar = painel.recarregar
  return <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
    <Cartao>
      <div className="flex flex-wrap items-end gap-3">
        <Campo rotulo="Data inicial do histórico" type="date" value={inicio} onChange={e => setInicio(e.target.value)} />
        <Campo rotulo="Data final do histórico" type="date" value={fim} onChange={e => setFim(e.target.value)} />
        <Botao variante="secundario" onClick={atualizar}><RefreshCw className="size-4" aria-hidden />Atualizar posições</Botao>
      </div>
      <p className="mt-2 text-sm text-texto-suave">{t('Entregas pendentes aparecem em qualquer período. As posições são declarações registradas por funcionários, não rastreamento GPS em tempo real.')}</p>
      {!valido && <p role="alert" className="text-sm text-erro-texto">{t('Confira o período.')}</p>}
    </Cartao>
    {valido && r && <Indicadores itens={[
      { nome: 'Em rota', valor: r.emRota, icone: Truck },
      { nome: 'Em rota sem posição', valor: r.semPosicaoEmRota, icone: MapPin, tom: r.semPosicaoEmRota ? 'aviso' : 'neutro' },
      { nome: 'Ocorrências em rota', valor: r.ocorrenciasEmRota, icone: AlertTriangle, tom: r.ocorrenciasEmRota ? 'aviso' : 'neutro' },
      { nome: 'Links ativos', valor: r.linksAtivos, icone: Link2 },
    ]} />}
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-64"><Campo rotulo="Buscar entrega" type="search" value={busca} placeholder={t('Número, cliente, placa ou cidade')} onChange={e => setBusca(e.target.value)} /></div>
        <Selecao rotulo="Situação da entrega" textoVazio="Todas" value={situacao} onChange={e => setSituacao(e.target.value)} opcoes={opcoes(SITUACOES)} />
        <Selecao rotulo="Filtro de rastreamento" textoVazio="Todos" value={filtro} onChange={e => setFiltro(e.target.value)}
          opcoes={[{ valor: 'SEM', texto: 'Em rota sem posição' }, { valor: 'OCORRENCIA', texto: 'Em rota com ocorrência' }, { valor: 'LINK', texto: 'Link ativo' }]} />
      </div>
      {valido && <TabelaPaginada ajustavel legenda="Acompanhamento de entregas" linhas={linhas} colunas={colunas} chave={i => i.entrega.id} carregando={painel.carregando}
        vazio={<Vazio icone={MapPin} titulo={painel.falhou ? 'Falha ao carregar rastreamento' : 'Nenhuma entrega encontrada'}
          acao={painel.falhou ? <Botao onClick={atualizar}>Tentar novamente</Botao> : undefined} />} />}
      <p className="mt-3 text-sm text-texto-suave">{t('Para registrar o recebimento ou uma tentativa sem sucesso, use a tela Entregas. Uma posição não altera a situação da entrega.')}</p>
    </Cartao>
    {form && <Formulario item={form} fechar={() => setForm(null)} atualizar={atualizar} />}
    {historico && <Historico item={historico} mapas={!!integracoes?.mapas} fechar={() => setHistorico(null)} atualizar={atualizar} />}
    {link && <LinkCliente item={link} fechar={() => setLink(null)} atualizar={atualizar} />}
  </div>
}

function Formulario({ item, fechar, atualizar }: { item: ItemRastreamento; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [uf, setUf] = useState(item.ultimaPosicao?.uf ?? '')
  const [cidade, setCidade] = useState(item.ultimaPosicao?.cidade ?? '')
  const [lat, setLat] = useState('')
  const [lon, setLon] = useState('')
  const [fonte, setFonte] = useState<FonteRastreamento>('MANUAL')
  const [localizando, setLocalizando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  function capturar() {
    if (!navigator.geolocation) { toast.error(t('Localização indisponível neste navegador.')); return }
    setLocalizando(true)
    navigator.geolocation.getCurrentPosition(p => {
      setLat(p.coords.latitude.toFixed(6)); setLon(p.coords.longitude.toFixed(6)); setFonte('DISPOSITIVO')
      setLocalizando(false)
    }, () => { setLocalizando(false); toast.error(t('Não foi possível obter a localização. Informe manualmente.')) },
    { enableHighAccuracy: false, timeout: 12000, maximumAge: 0 })
  }
  async function salvar(ev: FormEvent<HTMLFormElement>) {
    ev.preventDefault()
    if (salvando || localizando) return
    if (!!lat !== !!lon) { toast.error(t('Informe latitude e longitude juntas.')); return }
    const f = new FormData(ev.currentTarget)
    setSalvando(true)
    try {
      await registrarPosicaoEntrega(item.entrega.id, { etapa: String(f.get('etapa')) as EtapaRastreamento,
        uf, cidade, latitude: lat ? Number(lat) : null, longitude: lon ? Number(lon) : null, fonte,
        observacoes: String(f.get('observacoes') ?? '').trim() || null, revisaoEntrega: item.entrega.revisao })
      toast.success(t('Posição da entrega registrada.')); fechar(); atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo="Registrar posição da entrega" aoFechar={fechar} largura="grande">
    <form onSubmit={salvar} className="space-y-4">
      <p className="text-sm">#{item.entrega.id} · {item.entrega.destinatario} · {item.entrega.placa}</p>
      <Selecao rotulo="Etapa do trajeto" name="etapa" required defaultValue="EM_TRANSITO" opcoes={opcoes(ETAPAS)} />
      <div className="grid gap-3 sm:grid-cols-[8rem_minmax(0,1fr)]">
        <Selecao rotulo="UF" required textoVazio="Selecione" value={uf} onChange={e => setUf(e.target.value)} opcoes={OPCOES_UF} />
        <Campo rotulo="Cidade" required maxLength={100} value={cidade} onChange={e => setCidade(e.target.value)} />
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        <Campo rotulo="Latitude (opcional)" type="number" min="-90" max="90" step="0.000001" value={lat} onChange={e => { setLat(e.target.value); setFonte('MANUAL') }} />
        <Campo rotulo="Longitude (opcional)" type="number" min="-180" max="180" step="0.000001" value={lon} onChange={e => { setLon(e.target.value); setFonte('MANUAL') }} />
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <Botao type="button" variante="secundario" disabled={localizando} onClick={capturar}><MapPin className="size-4" aria-hidden />{localizando ? t('Obtendo localização...') : t('Usar localização deste dispositivo')}</Botao>
        {fonte === 'DISPOSITIVO' && <Etiqueta tom="info">Coordenadas do dispositivo</Etiqueta>}
      </div>
      <p className="text-sm text-texto-suave">{t('A captura é pontual e depende da sua autorização e de um navegador seguro (HTTPS ou localhost). Confira se o dispositivo está na posição da entrega. Não há coleta em segundo plano.')}</p>
      <AreaTexto rotulo="Observações internas" name="observacoes" maxLength={500} rows={3} />
      <div className="flex justify-end gap-2"><Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao>
        <Botao type="submit" disabled={salvando || localizando}>{salvando ? 'Salvando...' : 'Salvar posição'}</Botao></div>
    </form>
  </Modal>
}

function Historico({ item, mapas, fechar, atualizar }: { item: ItemRastreamento; mapas: boolean; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [cancelar, setCancelar] = useState<PosicaoEntrega | null>(null)
  const [salvando, setSalvando] = useState(false)
  const consultar = useCallback(() => historicoRastreamento(item.entrega.id), [item.entrega.id])
  const h = useConsulta(consultar)
  async function confirmar(ev: FormEvent<HTMLFormElement>) {
    ev.preventDefault()
    if (!cancelar || salvando) return
    const f = new FormData(ev.currentTarget)
    setSalvando(true)
    try {
      await cancelarPosicaoEntrega(item.entrega.id, cancelar.id, String(f.get('motivo') ?? ''))
      toast.success(t('Posição cancelada.')); setCancelar(null); h.recarregar(); atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={t('Histórico de rastreamento') + ' #' + item.entrega.id} aoFechar={fechar} largura="grande">
    <div className="space-y-3">
      {h.carregando ? <Carregando /> : h.falhou ? <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={h.recarregar}>Tentar novamente</Botao>} /> :
        h.dados?.length ? h.dados.map(p => <article key={p.id} className="rounded-lg border border-borda p-3 text-sm space-y-2">
          <div className="flex flex-wrap justify-between gap-2">
            <strong>{local(p)} · {t(ETAPAS[p.etapa])}</strong><span className="text-texto-suave">{formatarDataHora(p.registradaEm)}</span>
          </div>
          <div className="flex flex-wrap gap-2"><Etiqueta tom="neutro">{p.fonte === 'MANUAL' ? 'Manual' : 'Dispositivo'}</Etiqueta>
            {p.canceladaEm && <Etiqueta tom="erro">Cancelada</Etiqueta>}</div>
          <div>{p.usuario ?? '—'} · {t('Despacho')} #{p.despachoId} · {t('Saída')} #{p.saidaId ?? '—'}</div>
          {p.latitude !== null && <div className="text-texto-suave">{p.latitude}, {p.longitude}</div>}
          {p.observacoes && <div className="break-words">{p.observacoes}</div>}
          {p.canceladaEm ? <p className="text-erro-texto">{p.motivoCancelamento} · {formatarDataHora(p.canceladaEm)}</p> : <div className="flex flex-wrap gap-2">
            {mapas && <Botao variante="secundario" onClick={() => window.open(linkMapa(mapa(p)), '_blank', 'noopener,noreferrer')}>Ver no mapa</Botao>}
            <Botao variante="secundario" onClick={() => setCancelar(p)}>Cancelar posição</Botao>
          </div>}
          {cancelar?.id === p.id && <form className="space-y-2 rounded-md bg-rebaixado p-3" onSubmit={confirmar}>
            <AreaTexto rotulo="Motivo do cancelamento" name="motivo" required maxLength={250} rows={2} />
            <div className="flex flex-wrap justify-end gap-2"><Botao type="button" variante="secundario" onClick={() => setCancelar(null)}>Voltar</Botao>
              <Botao type="submit" disabled={salvando}>Confirmar cancelamento</Botao></div>
          </form>}
        </article>) : <Vazio titulo="Nenhuma posição registrada" />}
    </div>
  </Modal>
}

function LinkCliente({ item, fechar, atualizar }: { item: ItemRastreamento; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [ativo, setAtivo] = useState(!!item.link?.ativo)
  const [expira, setExpira] = useState(item.link?.expiraEm ?? '')
  const [criado, setCriado] = useState<LinkCriado | null>(null)
  const [dias, setDias] = useState('7')
  const [salvando, setSalvando] = useState(false)
  const [confirmacao, setConfirmacao] = useState(false)
  const url = criado ? window.location.origin + '/acompanhar-entrega#' + criado.token : ''
  async function gerar(ev: FormEvent<HTMLFormElement>) {
    ev.preventDefault()
    if (salvando) return
    setSalvando(true)
    try {
      const r = await gerarLinkEntrega(item.entrega.id, Number(dias))
      setAtivo(true); setExpira(r.expiraEm); setCriado(r); setConfirmacao(false); atualizar()
      toast.success(t('Link de acompanhamento gerado.'))
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  async function revogar() {
    if (salvando) return
    setSalvando(true)
    try {
      await revogarLinkEntrega(item.entrega.id)
      setAtivo(false); setCriado(null); setConfirmacao(false); atualizar()
      toast.success(t('Link revogado.'))
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  async function copiar() {
    try { await navigator.clipboard.writeText(url); toast.success(t('Link copiado.')) }
    catch { toast.error(t('Selecione e copie o endereço manualmente.')) }
  }
  return <Modal aberto titulo={t('Link de acompanhamento') + ' #' + item.entrega.id} aoFechar={fechar}>
    <div className="space-y-4">
      <div className="flex items-center gap-2"><Etiqueta tom={ativo ? 'sucesso' : 'neutro'}>{ativo ? 'Ativo' : 'Inativo'}</Etiqueta>
        {ativo && <span className="text-sm">{t('Expira em')} {formatarDataHora(expira)}</span>}</div>
      <p className="text-sm text-texto-suave">{t('Quem tiver o link pode consultar situação, previsão e etapas, sem nome, endereço, placa, localização exata ou observações internas. O servidor precisa estar acessível ao cliente; o link não publica o servidor na internet. Use HTTPS ao compartilhar externamente.')}</p>
      {criado ? <div className="space-y-2">
        <Campo rotulo="Link para compartilhar" value={url} readOnly onFocus={e => e.target.select()} />
        <div className="flex flex-wrap gap-2"><Botao onClick={copiar}>Copiar link</Botao>
          <Botao variante="secundario" onClick={() => window.open(url, '_blank', 'noopener,noreferrer')}>Abrir acompanhamento</Botao></div>
        <p className="text-sm text-texto-suave">{t('Copie agora. O segredo não fica salvo no StoreBase e não será exibido novamente.')}</p>
      </div> : ativo && <p className="text-sm text-texto-suave">{t('Já existe um link ativo. Gere outro para substituí-lo; o anterior deixará de funcionar.')}</p>}
      <form onSubmit={gerar} className="space-y-3">
        <Campo rotulo="Validade em dias" type="number" min="1" max="30" step="1" required value={dias} onChange={e => setDias(e.target.value)} />
        <Botao type="submit" disabled={salvando}>{ativo ? 'Substituir link ativo' : 'Gerar link'}</Botao>
      </form>
      {ativo && <div className="border-t border-borda pt-3">
        {confirmacao ? <div className="space-y-2"><p className="text-sm">{t('Revogar agora? O cliente perderá o acesso por este link.')}</p><div className="flex flex-wrap gap-2">
          <Botao variante="secundario" onClick={() => setConfirmacao(false)}>Voltar</Botao><Botao disabled={salvando} onClick={revogar}>Confirmar revogação</Botao></div></div> :
          <Botao variante="secundario" onClick={() => setConfirmacao(true)}>Revogar link</Botao>}
      </div>}
    </div>
  </Modal>
}

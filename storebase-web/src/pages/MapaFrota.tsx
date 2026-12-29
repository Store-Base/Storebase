import { Eye, MapPin, MapPinned, Plus, Truck } from 'lucide-react'
import { type FormEvent, useCallback, useMemo, useState } from 'react'
import { toast } from 'sonner'
import { Abas, AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta,
  Indicadores, Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { cancelarPosicao, historicoPosicoes, listarMapaFrota, malhaFrota, registrarPosicao } from '../services/posicoesFrota'
import type { PosicaoFrota, VeiculoMapa } from '../types/posicaoFrota'
import { formatarDataHora } from '../utils/formatadores'
import { desenharMapa, OPCOES_UF } from '../utils/mapaBrasil'
import { linkMapa } from '../utils/mapas'
import PrecosAnp from './PrecosAnp'

const SITUACOES = { DISPONIVEL: 'Disponível', MANUTENCAO: 'Em manutenção', INATIVO: 'Inativo' }
const rotulo = (v: VeiculoMapa) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo
const local = (p: PosicaoFrota) => p.cidade + ' / ' + p.uf
const enderecoMapa = (p: PosicaoFrota) => p.latitude !== null && p.longitude !== null
  ? p.latitude + ',' + p.longitude : [p.endereco, p.cidade, p.uf, 'Brasil'].filter(Boolean).join(', ')

export default function MapaFrota() {
  const [aba, setAba] = useState<'mapa' | 'anp'>('mapa')
  return <Abas rotulo="Mapa e ANP" ativa={aba} aoMudar={setAba} abas={[
    { id: 'mapa', titulo: 'Mapa da frota', conteudo: <Localizacoes /> },
    { id: 'anp', titulo: 'Preços ANP', conteudo: <PrecosAnp /> },
  ]} />
}

function Localizacoes() {
  const { t } = useIdioma()
  const { dados, carregando, falhou, recarregar } = useConsulta(listarMapaFrota)
  const integracoes = useIntegracoes()
  const [uf, setUf] = useState('')
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [form, setForm] = useState<VeiculoMapa | 'novo' | null>(null)
  const [historico, setHistorico] = useState<VeiculoMapa | null>(null)
  const veiculos = dados ?? []
  const porEstado = useMemo(() => {
    const soma = new Map<string, number>()
    for (const v of dados ?? []) if (v.ultimaPosicao) soma.set(v.ultimaPosicao.uf, (soma.get(v.ultimaPosicao.uf) ?? 0) + 1)
    return soma
  }, [dados])
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = veiculos.filter((v) => {
    const p = v.ultimaPosicao
    return (!uf || (uf === 'SEM' ? !p : p?.uf === uf)) &&
      (!situacao || (situacao === 'EM_VIAGEM' ? !!v.saidaEm : v.situacao === situacao)) &&
      [v.placa, v.numeroFrota, v.marcaModelo, v.localCadastro, p?.cidade, p?.endereco, v.destinoViagem]
        .some((s) => s?.toLocaleLowerCase().includes(termo))
  })
  const comPosicao = veiculos.filter((v) => v.ultimaPosicao).length
  const colunas: Coluna<VeiculoMapa>[] = [
    { titulo: 'Veículo', celula: (v) => <>{v.numeroFrota} · {v.placa}<div className="text-xs text-texto-suave">{v.marcaModelo}</div></> },
    { titulo: 'Situação', celula: (v) => <div className="flex flex-col items-start gap-1"><Etiqueta tom={v.situacao === 'DISPONIVEL' ? 'sucesso' : 'neutro'}>{SITUACOES[v.situacao]}</Etiqueta>
      {v.saidaEm && <Etiqueta tom="info">Em viagem</Etiqueta>}</div> },
    { titulo: 'Última posição declarada', celula: (v) => v.ultimaPosicao ? <>{local(v.ultimaPosicao)}<div className="text-xs text-texto-suave">{v.ultimaPosicao.endereco ?? ''}</div></> : t('Sem posição') },
    { titulo: 'Registrada em', celula: (v) => v.ultimaPosicao ? formatarDataHora(v.ultimaPosicao.registradaEm) : '—' },
    { titulo: 'Local do cadastro', celula: (v) => v.localCadastro ?? '—' },
    { titulo: 'Destino da viagem', celula: (v) => v.destinoViagem ?? '—' },
    { titulo: 'Ações', celula: (v) => <div className="flex gap-1">
      {integracoes?.mapas && v.ultimaPosicao && <BotaoIcone icone={MapPin} dica={t('Abrir posição no mapa')} alvo={v.placa}
        onClick={() => window.open(linkMapa(enderecoMapa(v.ultimaPosicao!)), '_blank', 'noopener,noreferrer')} />}
      <BotaoIcone icone={Eye} dica={t('Histórico de posições')} alvo={v.placa} onClick={() => setHistorico(v)} />
      {v.situacao !== 'INATIVO' && <BotaoIcone icone={Plus} dica={t('Registrar posição')} alvo={v.placa} onClick={() => setForm(v)} />}
    </div> },
  ]

  if (carregando) return <Carregando />
  if (falhou || !dados) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={recarregar}>Tentar novamente</Botao>} /></Cartao>
  if (!dados.length) return <Cartao><Vazio icone={Truck} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para registrar a posição." /></Cartao>
  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      <Indicadores itens={[
        { nome: 'Veículos', valor: veiculos.length, icone: Truck },
        { nome: 'Com posição', valor: comPosicao, icone: MapPinned },
        { nome: 'Sem posição', valor: veiculos.length - comPosicao },
        { nome: 'Em viagem', valor: veiculos.filter((v) => v.saidaEm).length },
      ]} />
      {integracoes?.mapaBrasil && <MapaEstados valores={porEstado} escolhido={uf} aoEscolher={(s) => setUf(uf === s ? '' : s)} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52"><Campo rotulo="Buscar veículo" type="search" placeholder={t('Placa, frota, cidade ou destino')} value={busca} onChange={(e) => setBusca(e.target.value)} /></div>
          <Selecao rotulo="UF da posição" value={uf} textoVazio="Todas" onChange={(e) => setUf(e.target.value)}
            opcoes={[{ valor: 'SEM', texto: 'Sem posição' }, ...OPCOES_UF]} />
          <Selecao rotulo="Situação" value={situacao} textoVazio="Todas" onChange={(e) => setSituacao(e.target.value)}
            opcoes={[...Object.entries(SITUACOES).map(([valor, texto]) => ({ valor, texto })), { valor: 'EM_VIAGEM', texto: 'Em viagem' }]} />
          <Botao disabled={!veiculos.some((v) => v.situacao !== 'INATIVO')} onClick={() => setForm('novo')}><Plus aria-hidden className="size-4" /> Registrar posição</Botao>
        </div>
        <TabelaPaginada ajustavel legenda="Localizações da frota" linhas={linhas} colunas={colunas} chave={(v) => v.id}
          vazio={<Vazio icone={MapPinned} titulo="Nenhum veículo encontrado" acao={<Botao variante="secundario" onClick={() => { setUf(''); setBusca(''); setSituacao('') }}>Limpar filtros</Botao>} />} />
        <p className="mt-3 text-sm text-texto-suave">{t('A posição é declarada manualmente e pode estar desatualizada. O destino da viagem e o local cadastrado não são posições GPS.')}</p>
      </Cartao>
      {form && <FormularioPosicao inicial={form === 'novo' ? null : form} veiculos={veiculos} fechar={() => setForm(null)} atualizar={recarregar} />}
      {historico && <Historico veiculo={historico} fechar={() => setHistorico(null)} atualizar={recarregar} mapas={!!integracoes?.mapas} />}
    </div>
  )
}

function MapaEstados({ valores, escolhido, aoEscolher }: { valores: Map<string, number>; escolhido: string; aoEscolher: (uf: string) => void }) {
  const { t } = useIdioma()
  const { dados, falhou, recarregar } = useConsulta(malhaFrota)
  const desenho = useMemo(() => {
    try { return dados ? desenharMapa(dados) : null } catch { return null }
  }, [dados])
  const maximo = Math.max(1, ...valores.values())
  return <Cartao>
    <h2 className="mb-2 font-semibold">{t('Posições declaradas por estado')}</h2>
    {falhou ? <div className="flex flex-wrap items-center gap-3"><p className="text-sm text-texto-suave">{t('Mapa indisponível. A lista continua funcionando.')}</p>
      <Botao variante="secundario" onClick={recarregar}>Tentar novamente</Botao></div> :
      desenho ? <div className="grid items-center gap-4 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <svg viewBox={`0 0 ${desenho.largura} ${desenho.altura}`} role="group" aria-label={t('Mapa do Brasil por estado')}
          className="mx-auto max-h-[24rem] w-full">
          {desenho.estados.map(({ uf, caminho }) => {
            const n = valores.get(uf) ?? 0
            return <path key={uf} d={caminho} role="button" tabIndex={0} aria-label={`${uf}: ${n}`} aria-pressed={escolhido === uf}
              onClick={() => aoEscolher(uf)} onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); aoEscolher(uf) } }}
              className={`cursor-pointer stroke-borda ${n ? 'fill-destaque' : 'fill-superficie'} ${escolhido === uf ? 'stroke-texto stroke-2' : ''}`}
              style={n ? { fillOpacity: .25 + .75 * n / maximo } : undefined}><title>{uf}: {n}</title></path>
          })}
        </svg>
        <div className="max-h-72 space-y-1 overflow-y-auto">
          {valores.size ? [...valores].sort((a, b) => b[1] - a[1]).map(([uf, n]) =>
            <button key={uf} type="button" onClick={() => aoEscolher(uf)} aria-pressed={escolhido === uf}
              className={`flex w-full items-center justify-between gap-3 rounded-md border border-borda px-3 py-2 text-sm hover:bg-realce ${escolhido === uf ? 'bg-realce font-semibold' : ''}`}><span>{uf}</span><span>{n}</span></button>)
            : <p className="text-sm text-texto-suave">{t('Nenhuma posição cadastrada ainda.')}</p>}
        </div>
      </div> : dados ? <p className="text-sm text-texto-suave">{t('Mapa indisponível. A lista continua funcionando.')}</p> : <Carregando />}
  </Cartao>
}

function FormularioPosicao({ inicial, veiculos, fechar, atualizar }: {
  inicial: VeiculoMapa | null; veiculos: VeiculoMapa[]; fechar: () => void; atualizar: () => void
}) {
  const { t } = useIdioma()
  const [salvando, setSalvando] = useState(false)
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando) return
    const f = new FormData(e.currentTarget)
    const ler = (s: string) => String(f.get(s) ?? '').trim()
    const numero = (s: string) => ler(s) ? Number(ler(s)) : null
    setSalvando(true)
    try {
      await registrarPosicao({ veiculoId: Number(ler('veiculo')), uf: ler('uf'), cidade: ler('cidade'), endereco: ler('endereco') || null,
        latitude: numero('latitude'), longitude: numero('longitude'), observacoes: ler('observacoes') || null })
      toast.success(t('Posição registrada.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP apresenta a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto aoFechar={fechar} titulo="Registrar posição" largura="grande">
    <form className="space-y-4" onSubmit={salvar}>
      <Selecao rotulo="Veículo" name="veiculo" defaultValue={String(inicial?.id ?? veiculos.find((v) => v.situacao !== 'INATIVO')?.id ?? '')}
        required opcoes={veiculos.filter((v) => v.situacao !== 'INATIVO').map((v) => ({ valor: String(v.id), texto: rotulo(v) }))} />
      <div className="grid gap-3 sm:grid-cols-2">
        <Selecao rotulo="UF" name="uf" textoVazio="Selecione" opcoes={OPCOES_UF} required />
        <Campo rotulo="Cidade" name="cidade" maxLength={100} required />
        <div className="sm:col-span-2"><Campo rotulo="Endereço" name="endereco" maxLength={180} /></div>
        <Campo rotulo="Latitude" name="latitude" type="number" min={-90} max={90} step="0.000001" />
        <Campo rotulo="Longitude" name="longitude" type="number" min={-180} max={180} step="0.000001" />
      </div>
      <p className="text-sm text-texto-suave">{t('Coordenadas são opcionais. Informe as duas ou deixe ambas em branco. O horário é registrado ao salvar.')}</p>
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} />
      <div className="flex justify-end gap-2"><Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao><Botao type="submit" carregando={salvando}>Salvar</Botao></div>
    </form>
  </Modal>
}

function Historico({ veiculo, fechar, atualizar, mapas }: { veiculo: VeiculoMapa; fechar: () => void; atualizar: () => void; mapas: boolean }) {
  const { t } = useIdioma()
  const consultar = useCallback(() => historicoPosicoes(veiculo.id), [veiculo.id])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)
  const [alvo, setAlvo] = useState<PosicaoFrota | null>(null)
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function cancelar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!alvo || !motivo.trim() || salvando) return
    setSalvando(true)
    try {
      await cancelarPosicao(alvo.id, motivo)
      toast.success(t('Posição cancelada.'))
      setAlvo(null); setMotivo(''); recarregar(); atualizar()
    } catch { /* O cliente HTTP apresenta a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto aoFechar={fechar} titulo="Histórico de posições" largura="grande">
    <div className="space-y-3">
      <p className="font-medium">{rotulo(veiculo)}</p>
      <p className="text-sm text-texto-suave">{t('Últimos 100 registros, incluindo cancelados.')}</p>
      {carregando ? <Carregando /> : falhou ? <Vazio titulo="Falha ao carregar posições" acao={<Botao onClick={recarregar}>Tentar novamente</Botao>} /> :
        !(dados?.length) ? <Vazio titulo="Nenhuma posição cadastrada ainda." /> : dados.map((p) => <article key={p.id} className="rounded-md border border-borda p-3">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div className="min-w-0 break-words"><p className="font-medium">{local(p)}</p><p className="text-xs text-texto-suave">{formatarDataHora(p.registradaEm)}</p></div>
            <Etiqueta tom={p.canceladaEm ? 'neutro' : 'sucesso'}>{p.canceladaEm ? 'Cancelada' : 'Registrada'}</Etiqueta>
          </div>
          {p.endereco && <p className="mt-1 break-words text-sm">{p.endereco}</p>}
          {p.latitude !== null && p.longitude !== null && <p className="text-sm text-texto-suave">{p.latitude}, {p.longitude}</p>}
          {p.observacoes && <p className="break-words text-sm">{p.observacoes}</p>}
          {p.canceladaEm && <p className="text-sm text-texto-suave">{t('Motivo do cancelamento')}: {p.motivoCancelamento}</p>}
          <div className="mt-2 flex flex-wrap gap-2">
            {mapas && <Botao variante="secundario" onClick={() => window.open(linkMapa(enderecoMapa(p)), '_blank', 'noopener,noreferrer')}>Abrir posição no mapa</Botao>}
            {!p.canceladaEm && <Botao variante="secundario" onClick={() => { setAlvo(p); setMotivo('') }}>Cancelar posição</Botao>}
          </div>
          {alvo?.id === p.id && <form className="mt-3 space-y-2 border-t border-borda pt-3" onSubmit={cancelar}>
            <AreaTexto rotulo="Motivo do cancelamento" value={motivo} onChange={(e) => setMotivo(e.target.value)} maxLength={250} required />
            <p className="text-sm text-texto-suave">{t('A posição cancelada permanece no histórico. A última posição ativa anterior volta ao mapa.')}</p>
            <div className="flex justify-end gap-2"><Botao variante="secundario" onClick={() => setAlvo(null)} disabled={salvando}>Voltar</Botao>
              <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Confirmar cancelamento</Botao></div>
          </form>}
        </article>)}
    </div>
  </Modal>
}

import { AlertTriangle, CalendarDays, Clock, Eye, Package, Pencil, Plus, RefreshCw } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { andamentoLocacao, clientesLocacao, disponibilidadeLocacao, historicoLocacao, itensLocacao, painelLocacao,
  reservarLocacao, salvarItemLocacao } from '../services/locacao'
import type { AcaoLocacao, AndamentoLocacao, ItemLocacao, Locacao, RegistroLocacao, SituacaoLocacao } from '../types/locacao'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarData, formatarDataHora } from '../utils/formatadores'

const SITUACOES: Record<SituacaoLocacao, string> = {
  RESERVADA: 'Reservada', RETIRADA: 'Retirada', DEVOLVIDA: 'Devolvida', CANCELADA: 'Cancelada',
}
const ACOES: Record<AcaoLocacao, string> = {
  RESERVADA: 'Reserva criada', REAGENDADA: 'Reagendar reserva', RETIRADA: 'Registrar retirada',
  PRORROGADA: 'Prorrogar locação', DEVOLVIDA: 'Registrar devolução', CANCELADA: 'Cancelar reserva',
}
const tomSituacao = (s: SituacaoLocacao) => s === 'RETIRADA' ? 'info' : s === 'RESERVADA' ? 'aviso' : s === 'DEVOLVIDA' ? 'sucesso' : 'neutro'
const dia = (d: string | null) => d ? formatarData(d) : '—'
const opcoes = (mapa: Record<string, string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const dias = (inicio: string, fim: string) => Math.round((Date.parse(fim) - Date.parse(inicio)) / 86400000)
const amanha = () => { const d = new Date(); d.setDate(d.getDate() + 1); return dataIso(d) }
const periodoValido = (inicio: string, fim: string, minimo: string) =>
  !!inicio && !!fim && inicio >= minimo && fim > inicio && dias(inicio, fim) <= 3660
type Dialogo = { tipo: 'item'; item: ItemLocacao | null } | { tipo: 'reserva' } | { tipo: 'detalhe'; locacao: Locacao }

export default function Alugueis() {
  const { t, idioma } = useIdioma()
  const moeda = (v: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  const [aba, setAba] = useState<'locacoes' | 'itens'>('locacoes')
  const [dialogo, setDialogo] = useState<Dialogo | null>(null)
  const [periodo, setPeriodo] = useState(() => ultimosDias(30))
  const [busca, setBusca] = useState('')
  const [buscaItem, setBuscaItem] = useState('')
  const [situacao, setSituacao] = useState('')
  const [filtroItem, setFiltroItem] = useState('')
  const [alerta, setAlerta] = useState('')
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consulta = useCallback(() => valido ? painelLocacao(periodo.dataInicio, periodo.dataFim) : Promise.resolve(null),
    [valido, periodo.dataInicio, periodo.dataFim])
  const painel = useConsulta(consulta)
  const itens = useConsulta(itensLocacao)
  const r = painel.dados?.resumo
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter(({ locacao: l, atrasada, reservaExpirada }) =>
    (!situacao || l.situacao === situacao) &&
    (!alerta || alerta === 'ATRASO' && atrasada || alerta === 'EXPIRADA' && reservaExpirada) &&
    [String(l.id), l.itemCodigo, l.itemNome, l.clienteNome].some(v => v.toLocaleLowerCase().includes(termo)))
  const linhasItens = (itens.dados ?? []).filter(i =>
    (!filtroItem || filtroItem === 'ATIVO' && i.ativo || filtroItem === 'INATIVO' && !i.ativo || filtroItem === 'OCUPADO' && i.ocupado) &&
    [i.codigo, i.nome, i.categoria].some(v => v?.toLocaleLowerCase().includes(buscaItem.trim().toLocaleLowerCase())))
  const cols: Coluna<RegistroLocacao>[] = [
    { titulo: 'Locação', celula: ({ locacao: l }) => <><span className="font-semibold">#{l.id} · {l.itemCodigo}</span><div className="text-xs text-texto-suave">{l.itemNome}</div></> },
    { titulo: 'Cliente', celula: ({ locacao: l }) => l.clienteNome },
    { titulo: 'Período reservado', celula: ({ locacao: l }) => <>{dia(l.inicio)} – {dia(l.fim)}<div className="text-xs text-texto-suave">{dias(l.inicio, l.fim)} {t('diárias')}</div></> },
    { titulo: 'Valor previsto', numerica: true, celula: ({ locacao: l }) => moeda(l.valorPrevisto) },
    { titulo: 'Situação', celula: ({ locacao: l, atrasada, reservaExpirada }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={tomSituacao(l.situacao)}>{SITUACOES[l.situacao]}</Etiqueta>
      {atrasada && <Etiqueta tom="erro">Devolução em atraso</Etiqueta>}
      {reservaExpirada && <Etiqueta tom="aviso">Reserva expirada</Etiqueta>}
    </div> },
    { titulo: 'Ações', celula: ({ locacao: l }) => <BotaoIcone icone={Eye} dica={t('Ver locação e histórico')} alvo={'#' + l.id} onClick={() => setDialogo({tipo: 'detalhe', locacao: l})} /> },
  ]
  const colsItens: Coluna<ItemLocacao>[] = [
    { titulo: 'Item', celula: i => <><span className="font-semibold">{i.codigo} · {i.nome}</span><div className="text-xs text-texto-suave">{i.categoria ?? '—'}</div></> },
    { titulo: 'Diária', numerica: true, celula: i => moeda(i.diaria) },
    { titulo: 'Situação física', celula: i => <Etiqueta tom={!i.ativo ? 'neutro' : i.ocupado ? 'info' : 'sucesso'}>{!i.ativo ? 'Inativo' : i.ocupado ? 'Com cliente' : 'Na empresa'}</Etiqueta> },
    { titulo: 'Descrição', celula: i => <span className="break-words">{i.descricao ?? '—'}</span> },
    { titulo: 'Ações', celula: i => <BotaoIcone icone={Pencil} dica={t('Editar item')} alvo={i.codigo} onClick={() => setDialogo({ tipo: 'item', item: i })} /> },
  ]
  function atualizar() { painel.recarregar(); itens.recarregar() }
  function concluir() { setDialogo(null); atualizar() }
  return <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
    <div className="flex flex-wrap justify-between gap-2">
      <div className="flex flex-wrap gap-2" role="group" aria-label={t('Seção de aluguéis')}>
        <Botao variante={aba === 'locacoes' ? 'primario' : 'secundario'} aria-pressed={aba === 'locacoes'} onClick={() => setAba('locacoes')}><CalendarDays className="size-4" aria-hidden /> Locações</Botao>
        <Botao variante={aba === 'itens' ? 'primario' : 'secundario'} aria-pressed={aba === 'itens'} onClick={() => setAba('itens')}><Package className="size-4" aria-hidden /> Itens de aluguel</Botao>
      </div>
      <Botao variante="secundario" onClick={atualizar}><RefreshCw className="size-4" aria-hidden /> Atualizar</Botao>
    </div>
    {aba === 'locacoes' ? <>
      {valido && r && <Indicadores itens={[
        { nome: 'Reservadas', valor: r.reservadas, icone: CalendarDays, detalhe: String(r.expiradas) + ' ' + t('expiradas') },
        { nome: 'Com cliente', valor: r.retiradas, icone: Package },
        { nome: 'Em atraso', valor: r.atrasadas, icone: AlertTriangle, tom: r.atrasadas ? 'erro' : 'neutro',
          aoClicar: () => { setSituacao(''); setAlerta(alerta === 'ATRASO' ? '' : 'ATRASO') } },
        { nome: 'Devolvidas no período', valor: r.devolvidas, tom: 'sucesso' },
        { nome: 'Canceladas no período', valor: r.canceladas },
        { nome: 'Valor previsto em aberto', valor: moeda(r.valorPrevistoEmAberto), detalhe: 'Não representa recebimento', icone: Clock },
      ]} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <Campo rotulo="Histórico desde" type="date" value={periodo.dataInicio} onChange={e => setPeriodo({ ...periodo, dataInicio: e.target.value })} />
          <Campo rotulo="Histórico até" type="date" value={periodo.dataFim} onChange={e => setPeriodo({ ...periodo, dataFim: e.target.value })} />
          <div className="min-w-0 grow basis-48"><Campo rotulo="Buscar locação" type="search" placeholder={t('Código, item ou cliente')} value={busca} onChange={e => setBusca(e.target.value)} /></div>
          <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={e => setSituacao(e.target.value)} opcoes={opcoes(SITUACOES)} />
          <Selecao rotulo="Alertas" textoVazio="Todos" value={alerta} onChange={e => setAlerta(e.target.value)} opcoes={[{ valor: 'ATRASO', texto: 'Devolução em atraso' }, { valor: 'EXPIRADA', texto: 'Reserva expirada' }]} />
          <Botao onClick={() => setDialogo({tipo: 'reserva'})}><Plus className="size-4" aria-hidden /> Nova reserva</Botao>
        </div>
        <p className="mb-3 text-sm text-texto-suave">{t('Reservas e itens retirados aparecem sempre; encerrados são filtrados pela data de encerramento. A data de devolução não conta como diária.')}</p>
        {!valido ? <p role="alert" className="text-erro-texto">{t('Confira o período.')}</p> :
          painel.falhou ? <Vazio titulo="Falha ao carregar locações" acao={<Botao onClick={painel.recarregar}>Tentar novamente</Botao>} /> :
          <TabelaPaginada legenda="Locações" colunas={cols} linhas={linhas} chave={r => r.locacao.id} carregando={painel.carregando}
            vazio={<Vazio icone={CalendarDays} titulo="Nenhuma locação encontrada" descricao="Cadastre uma unidade no catálogo para fazer a primeira reserva." />} />}
      </Cartao>
    </> : <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-56"><Campo rotulo="Buscar item" type="search" placeholder={t('Código, nome ou categoria')} value={buscaItem} onChange={e => setBuscaItem(e.target.value)} /></div>
        <Selecao rotulo="Situação física" textoVazio="Todas" value={filtroItem} onChange={e => setFiltroItem(e.target.value)} opcoes={[{ valor: 'ATIVO', texto: 'Ativos' }, { valor: 'INATIVO', texto: 'Inativos' }, { valor: 'OCUPADO', texto: 'Com cliente' }]} />
        <Botao onClick={() => setDialogo({tipo: 'item', item: null})}><Plus className="size-4" aria-hidden /> Novo item</Botao>
      </div>
      {itens.falhou ? <Vazio titulo="Falha ao carregar itens" acao={<Botao onClick={itens.recarregar}>Tentar novamente</Botao>} /> :
        <TabelaPaginada legenda="Itens de aluguel" linhas={linhasItens} colunas={colsItens} chave={i => i.id} carregando={itens.carregando}
          vazio={<Vazio icone={Package} titulo="Nenhum item encontrado" />} />}
      <p className="mt-3 text-sm text-texto-suave">{t('Uma unidade física por código. Estar na empresa não significa estar livre na agenda; consulte o período ao reservar.')}</p>
    </Cartao>}
    {dialogo?.tipo === 'item' && <FormularioItem item={dialogo.item} fechar={() => setDialogo(null)} concluir={concluir} />}
    {dialogo?.tipo === 'reserva' && <FormularioReserva fechar={() => setDialogo(null)} concluir={concluir} />}
    {dialogo?.tipo === 'detalhe' && <Detalhe locacao={dialogo.locacao} fechar={() => setDialogo(null)} atualizar={l => { setDialogo({tipo: 'detalhe', locacao: l}); atualizar() }} />}
  </div>
}

function FormularioItem({ item, fechar, concluir }: { item: ItemLocacao | null; fechar: () => void; concluir: () => void }) {
  const { t } = useIdioma()
  const [salvando, setSalvando] = useState(false)
  const [ativo, setAtivo] = useState(item?.ativo ?? true)
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    const valor = (nome: string) => String(f.get(nome) ?? '').trim()
    setSalvando(true)
    try {
      await salvarItemLocacao({ codigo: item?.codigo ?? valor('codigo'), nome: valor('nome'), categoria: valor('categoria') || null,
        descricao: valor('descricao') || null, diaria: Number(valor('diaria')), ativo, revisao: item?.revisao }, item?.id)
      toast.success(t('Item salvo.')); concluir()
    } catch { /* HTTP mostra o erro. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={item ? 'Editar item de aluguel' : 'Novo item de aluguel'} aoFechar={fechar}>
    <form className="space-y-4" onSubmit={salvar}>
      <div className="grid gap-3 sm:grid-cols-2">
        <Campo rotulo="Código da unidade" name="codigo" defaultValue={item?.codigo ?? ''} disabled={!!item} maxLength={40} required />
        <Campo rotulo="Nome" name="nome" defaultValue={item?.nome ?? ''} maxLength={120} required />
        <Campo rotulo="Categoria" name="categoria" defaultValue={item?.categoria ?? ''} maxLength={80} />
        <Campo rotulo="Diária (R$)" name="diaria" type="number" min="0.01" max="9999999999.99" step="0.01" defaultValue={item?.diaria} required />
      </div>
      <AreaTexto rotulo="Descrição ou características" name="descricao" defaultValue={item?.descricao ?? ''} maxLength={500} />
      <label className="flex items-center gap-2"><input type="checkbox" checked={ativo} onChange={e => setAtivo(e.target.checked)} /> {t('Item ativo para novas reservas')}</label>
      <div className="flex justify-end gap-2"><Botao variante="secundario" type="button" onClick={fechar}>Voltar</Botao><Botao type="submit" carregando={salvando}>Salvar item</Botao></div>
    </form>
  </Modal>
}

function FormularioReserva({ fechar, concluir }: { fechar: () => void; concluir: () => void }) {
  const { t, idioma } = useIdioma()
  const [hoje] = useState(() => dataIso(new Date()))
  const [inicio, setInicio] = useState(hoje)
  const [fim, setFim] = useState(amanha)
  const [item, setItem] = useState('')
  const [cliente, setCliente] = useState('')
  const [salvando, setSalvando] = useState(false)
  const valido = periodoValido(inicio, fim, hoje)
  const consultar = useCallback(() => valido ? disponibilidadeLocacao(inicio, fim) : Promise.resolve([]), [valido, inicio, fim])
  const disponibilidade = useConsulta(consultar)
  const clientes = useConsulta(clientesLocacao)
  const listas = disponibilidade.dados ?? []
  const escolhido = listas.find(i => String(i.id) === item && i.disponivel)
  const moeda = (v: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!validado()) return
    const f = new FormData(e.currentTarget)
    setSalvando(true)
    try {
      await reservarLocacao({ itemId: Number(item), clienteId: Number(cliente), inicio, fim, caucao: Number(f.get('caucao') || 0),
        observacoes: String(f.get('observacoes') ?? '').trim() || null })
      toast.success(t('Reserva registrada.')); concluir()
    } catch { disponibilidade.recarregar() } finally { setSalvando(false) }
  }
  function validado() { return valido && !!escolhido && !!cliente && !clientes.carregando && !disponibilidade.carregando }
  return <Modal aberto titulo="Nova reserva de aluguel" aoFechar={fechar} largura="grande">
    <form className="space-y-4" onSubmit={salvar}>
      <div className="grid gap-3 sm:grid-cols-2">
        <Campo rotulo="Início da reserva" type="date" value={inicio} min={hoje} required onChange={e => { setInicio(e.target.value); setItem('') }} />
        <Campo rotulo="Devolução prevista" type="date" value={fim} min={inicio} required onChange={e => { setFim(e.target.value); setItem('') }} />
      </div>
      {!valido ? <p role="alert" className="text-erro-texto">{t('Informe um período válido; a devolução precisa ser posterior ao início.')}</p> :
        disponibilidade.carregando ? <Carregando /> : disponibilidade.falhou ? <Vazio titulo="Falha ao consultar disponibilidade" acao={<Botao type="button" onClick={disponibilidade.recarregar}>Tentar novamente</Botao>} /> :
          <div className="space-y-3">
            <p className="text-sm text-texto-suave">{listas.filter(i => i.disponivel).length} {t('unidades livres no período')} · {listas.filter(i => !i.disponivel).length} {t('indisponíveis')}</p>
            <Selecao rotulo="Unidade disponível" required textoVazio="Selecione o item" value={item} onChange={e => setItem(e.target.value)}
              opcoes={listas.filter(i => i.disponivel).map(i => ({ valor: String(i.id), texto: i.codigo + ' · ' + i.nome + ' · ' + moeda(i.diaria) }))} />
            {!listas.some(i => i.disponivel) && <p className="text-sm text-texto-suave">{t('Nenhuma unidade livre. Consulte outro período ou cadastre um item.')}</p>}
            {escolhido && <div className="rounded-lg border border-borda bg-rebaixado p-3 text-sm">
              {dias(inicio, fim)} {t('diárias')} × {moeda(escolhido.diaria)}
              <div className="text-lg font-semibold">{t('Valor previsto')}: {moeda(escolhido.diaria * dias(inicio, fim))}</div>
            </div>}
          </div>}
      {clientes.carregando ? <Carregando /> : clientes.falhou ? <Vazio titulo="Falha ao carregar clientes" acao={<Botao type="button" onClick={clientes.recarregar}>Tentar novamente</Botao>} /> :
        <Selecao rotulo="Cliente" required textoVazio="Selecione o cliente" value={cliente} onChange={e => setCliente(e.target.value)}
          opcoes={(clientes.dados ?? []).map(c => ({ valor: String(c.id), texto: c.nome + ' · #' + c.id }))} />}
      <Campo rotulo="Caução acordada (R$)" name="caucao" type="number" defaultValue={0} min="0" max="9999999999.99" step="0.01" />
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} />
      <p className="text-sm text-texto-suave">{t('O valor da diária fica registrado na reserva. Caução informativa; não gera pagamento nem título financeiro. A retirada é registrada separadamente.')}</p>
      <div className="flex justify-end gap-2"><Botao variante="secundario" type="button" onClick={fechar}>Voltar</Botao><Botao type="submit" carregando={salvando} disabled={!validado()}>Confirmar reserva</Botao></div>
    </form>
  </Modal>
}

function Detalhe({ locacao: l, fechar, atualizar }: { locacao: Locacao; fechar: () => void; atualizar: (l: Locacao) => void }) {
  const { t, idioma } = useIdioma()
  const [acao, setAcao] = useState<AndamentoLocacao['acao'] | ''>('')
  const [diaSeguinte] = useState(amanha)
  const [salvando, setSalvando] = useState(false)
  const consultar = useCallback(() => historicoLocacao(l.id), [l.id])
  const historico = useConsulta(consultar)
  const [hoje] = useState(() => dataIso(new Date()))
  const moeda = (v: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  const permitidas: AndamentoLocacao['acao'][] = l.situacao === 'RESERVADA'
    ? [...(hoje >= l.inicio && hoje < l.fim ? ['RETIRADA' as const] : []), 'REAGENDADA', 'CANCELADA']
    : l.situacao === 'RETIRADA' ? ['PRORROGADA', 'DEVOLVIDA'] : []
  async function registrar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!acao) return
    const f = new FormData(e.currentTarget)
    const texto = (nome: string) => String(f.get(nome) ?? '').trim()
    setSalvando(true)
    try {
      const novo = await andamentoLocacao(l.id, { acao, revisao: l.revisao, detalhe: texto('detalhe'),
        inicio: acao === 'REAGENDADA' ? texto('inicio') : undefined,
        fim: acao === 'REAGENDADA' || acao === 'PRORROGADA' ? texto('fim') : undefined,
        valorAdicional: acao === 'DEVOLVIDA' ? Number(texto('adicional') || 0) : undefined })
      toast.success(t('Andamento registrado.')); setAcao(''); atualizar(novo); historico.recarregar()
    } catch { /* HTTP mostra o erro. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={'Locação #' + l.id} aoFechar={fechar} largura="grande">
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div><h3 className="font-semibold text-lg">{l.itemCodigo} · {l.itemNome}</h3><p className="text-sm text-texto-suave">{l.clienteNome}</p></div>
        <Etiqueta tom={tomSituacao(l.situacao)}>{SITUACOES[l.situacao]}</Etiqueta>
      </div>
      <dl className="grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
        {[
          ['Início', dia(l.inicio)], ['Devolução prevista', dia(l.fim)], ['Diária acordada', moeda(l.diaria)],
          ['Total previsto', moeda(l.valorPrevisto)], ['Caução acordada', moeda(l.caucao)], ['Adicional declarado', moeda(l.valorAdicional)],
          ['Retirada registrada', dia(l.retiradaEm)], ['Encerramento', dia(l.encerradaEm)], ['Observações', l.observacoes ?? '—'],
        ].map(([nome, v]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(nome)}</dt><dd className="font-medium">{v}</dd></div>)}
      </dl>
      {permitidas.length > 0 && <form onSubmit={registrar} className="space-y-3 border-t border-borda pt-4">
        <Selecao rotulo="Andamento" textoVazio="Selecione" value={acao} onChange={e => setAcao(e.target.value as typeof acao)}
          opcoes={permitidas.map(a => ({ valor: a, texto: ACOES[a] }))} />
        {acao && <div key={acao} className="space-y-3">
          <div className="grid gap-3 sm:grid-cols-2">
            {acao === 'REAGENDADA' && <Campo rotulo="Novo início" name="inicio" type="date" min={hoje} defaultValue={l.inicio < hoje ? hoje : l.inicio} required />}
            {(acao === 'REAGENDADA' || acao === 'PRORROGADA') && <Campo rotulo="Nova devolução prevista" name="fim" type="date" min={hoje} defaultValue={l.fim > hoje ? l.fim : diaSeguinte} required />}
            {acao === 'DEVOLVIDA' && <Campo rotulo="Valor adicional declarado (R$)" name="adicional" type="number" min="0" max="9999999999.99" step="0.01" defaultValue={0} />}
          </div>
          <AreaTexto rotulo={acao === 'RETIRADA' || acao === 'DEVOLVIDA' ? 'Vistoria, condições e observações do item' : 'Motivo da alteração'} name="detalhe" required maxLength={500} />
          {(acao === 'RETIRADA' || acao === 'DEVOLVIDA') && <p className="text-sm text-texto-suave">{t('A data efetiva será a de hoje. O valor adicional é apenas declarado; não movimenta caixa, caução ou cobrança.')}</p>}
          <Botao type="submit" carregando={salvando}>Confirmar andamento</Botao>
        </div>}
      </form>}
      <section className="space-y-2 border-t border-borda pt-4">
        <h3 className="font-semibold">{t('Histórico de locação')}</h3>
        {historico.carregando ? <Carregando /> : historico.falhou || !historico.dados ?
          <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={historico.recarregar}>Tentar novamente</Botao>} /> :
          <ol className="space-y-2">{historico.dados.map(ev => <li key={ev.id} className="rounded-lg border border-borda p-3 text-sm">
            <div className="flex flex-wrap justify-between gap-2"><strong>{t(ACOES[ev.acao])}</strong><span className="text-texto-suave">{formatarDataHora(ev.registradaEm)}</span></div>
            <p>{dia(ev.inicio)} – {dia(ev.fim)} · {ev.usuario ?? t('Sistema')}</p>
            {ev.detalhe && <p className="mt-1 whitespace-pre-wrap break-words">{ev.detalhe}</p>}
            {ev.valorAdicional > 0 && <p>{t('Adicional declarado')}: {moeda(ev.valorAdicional)}</p>}
          </li>)}</ol>}
      </section>
      <div className="flex justify-end"><Botao variante="secundario" onClick={fechar}>Fechar</Botao></div>
    </div>
  </Modal>
}

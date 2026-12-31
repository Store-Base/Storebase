import { AlertTriangle, CarFront, ClipboardCheck, Clock, Eye, Pencil, Plus, RefreshCw, Wrench } from 'lucide-react'
import { useCallback, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { clientesOficina, historicoOficina, listarVeiculosOficina, painelOficina, receberVeiculo, salvarVeiculoOficina, tecnicosOficina } from '../services/oficina'
import type { AtendimentoOficina, CombustivelOficina, ConferenciaOficina, VeiculoOficina } from '../types/oficina'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../utils/formatadores'
import { SITUACOES_ORDEM } from '../utils/ordem'

const COMBUSTIVEL: Record<CombustivelOficina, string> = {
  VAZIO: 'Vazio', UM_QUARTO: '1/4', METADE: '1/2', TRES_QUARTOS: '3/4', CHEIO: 'Cheio', NAO_VERIFICADO: 'Não verificado',
}
const CONFERENCIA: Record<ConferenciaOficina, string> = { OK: 'OK', ATENCAO: 'Atenção', NAO_VERIFICADO: 'Não verificado' }
const APROVACAO = { PENDENTE: 'Pendente', APROVADO: 'Aprovado', RECUSADO: 'Recusado' }
const opcoes = (mapa: Record<string, string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const data = (valor: string | null) => valor ? formatarData(valor) : '—'
const n = (f: FormData, campo: string) => f.get(campo) ? Number(f.get(campo)) : null
const txt = (f: FormData, campo: string) => String(f.get(campo) ?? '').trim()
const pesquisa = (busca: string, ...valores: (string | number | null)[]) =>
  valores.some(v => String(v ?? '').toLocaleLowerCase().includes(busca.trim().toLocaleLowerCase()))
const encerrada = (a: AtendimentoOficina) => a.status === 'ENTREGUE' || a.status === 'CANCELADA'
const ordemUrl = (a: AtendimentoOficina) => '/ordens-servico?abrir=' + a.ordemId
type Dialogo = { tipo: 'veiculo'; v: VeiculoOficina | null } | { tipo: 'receber'; v?: VeiculoOficina }
  | { tipo: 'historico'; v: VeiculoOficina } | { tipo: 'detalhe'; a: AtendimentoOficina }

export default function Oficina() {
  const { t } = useIdioma()
  const [aba, setAba] = useState<'atendimentos' | 'veiculos'>('atendimentos')
  const [dialogo, setDialogo] = useState<Dialogo | null>(null)
  const [periodo, setPeriodo] = useState(() => ultimosDias(30))
  const [busca, setBusca] = useState('')
  const [buscaVeiculo, setBuscaVeiculo] = useState('')
  const [filtro, setFiltro] = useState('')
  const [filtroVeiculo, setFiltroVeiculo] = useState('')
  const [hoje] = useState(() => dataIso(new Date()))
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consultar = useCallback(() => valido ? painelOficina(periodo.dataInicio, periodo.dataFim) : Promise.resolve(null),
    [periodo.dataInicio, periodo.dataFim, valido])
  const painel = useConsulta(consultar)
  const veiculos = useConsulta(listarVeiculosOficina)
  const atualizar = () => { painel.recarregar(); veiculos.recarregar() }
  const concluir = () => { setDialogo(null); atualizar() }
  const r = painel.dados
  const registros = (r?.atendimentos ?? []).filter(a =>
    pesquisa(busca, a.ordemId, a.placa, a.marcaModelo, a.cliente, a.tecnico, a.defeito) &&
    (!filtro || (filtro === 'ATRASO' ? !encerrada(a) && !!a.previsao && a.previsao < hoje : a.status === filtro)))
  const lista = (veiculos.dados ?? []).filter(v =>
    pesquisa(buscaVeiculo, v.placa, v.marcaModelo, v.cliente) &&
    (!filtroVeiculo || (filtroVeiculo === 'REVISAO' ? v.revisaoPendente : filtroVeiculo === 'ATIVOS' ? v.ativo : !v.ativo)))

  const cols: Coluna<AtendimentoOficina>[] = [
    { titulo: 'OS', celula: a => <Link className="font-semibold text-primaria hover:underline" to={ordemUrl(a)}>{formatarCodigo(a.ordemId)}</Link> },
    { titulo: 'Veículo', celula: a => <><span className="block font-semibold">{a.placa}</span><span className="text-texto-suave">{a.marcaModelo}</span></> },
    { titulo: 'Cliente', celula: a => a.cliente },
    { titulo: 'Responsável', celula: a => a.tecnico || '—' },
    { titulo: 'Previsão', celula: a => <>{data(a.previsao)}{!encerrada(a) && a.previsao && a.previsao < hoje && <Etiqueta tom="erro">Em atraso</Etiqueta>}</> },
    { titulo: 'Situação', celula: a => <Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta> },
    { titulo: 'Total', numerica: true, celula: a => formatarMoeda(a.total) },
    { titulo: 'Ações', celula: a => <BotaoIcone icone={Eye} dica={t('Ver recepção')} alvo={formatarCodigo(a.ordemId)} onClick={() => setDialogo({ tipo: 'detalhe', a })} /> },
  ]
  const colsVeiculos: Coluna<VeiculoOficina>[] = [
    { titulo: 'Placa', celula: v => <span className="font-semibold">{v.placa}</span> },
    { titulo: 'Marca/modelo', celula: v => <>{v.marcaModelo}{v.ano ? ' · ' + v.ano : ''}</> },
    { titulo: 'Cliente', celula: v => v.cliente },
    { titulo: 'Hodômetro (km)', numerica: true, celula: v => v.km.toLocaleString() },
    { titulo: 'Próxima revisão', celula: v => <><span className="block">{data(v.revisaoData)}{v.revisaoKm != null ? ' · ' + v.revisaoKm.toLocaleString() + ' km' : ''}</span>{v.revisaoPendente && <Etiqueta tom="aviso">Revisão pendente</Etiqueta>}</> },
    { titulo: 'Situação', celula: v => <Etiqueta tom={v.emAtendimento ? 'info' : v.ativo ? 'sucesso' : 'neutro'}>{v.emAtendimento ? 'Em atendimento' : v.ativo ? 'Ativo' : 'Inativo'}</Etiqueta> },
    { titulo: 'Ações', celula: v => <div className="flex gap-1"><BotaoIcone icone={Eye} dica={t('Histórico do veículo')} alvo={v.placa} onClick={() => setDialogo({ tipo: 'historico', v })} /><BotaoIcone icone={Pencil} dica={t('Editar veículo')} alvo={v.placa} onClick={() => setDialogo({ tipo: 'veiculo', v })} />{v.ativo && !v.emAtendimento && <BotaoIcone icone={Plus} dica={t('Receber veículo')} alvo={v.placa} onClick={() => setDialogo({ tipo: 'receber', v })} />}</div> },
  ]
  return <div className="space-y-5">
    <div className="flex flex-wrap justify-between gap-2">
      <div className="flex flex-wrap gap-2" aria-label={t('Seção da oficina')}>
        <Botao variante={aba === 'atendimentos' ? 'primario' : 'secundario'} aria-pressed={aba === 'atendimentos'} onClick={() => setAba('atendimentos')}><Wrench className="size-4" aria-hidden /> {t('Atendimentos')}</Botao>
        <Botao variante={aba === 'veiculos' ? 'primario' : 'secundario'} aria-pressed={aba === 'veiculos'} onClick={() => setAba('veiculos')}><CarFront className="size-4" aria-hidden /> {t('Veículos de clientes')}</Botao>
      </div>
      <Botao variante="secundario" onClick={atualizar}><RefreshCw className="size-4" aria-hidden /> Atualizar</Botao>
    </div>
    {aba === 'atendimentos' ? <>
      {valido && r && <Indicadores itens={[
        { nome: 'Ordens abertas', valor: r.abertas, icone: Wrench },
        { nome: 'Prontas', valor: r.prontas, tom: 'sucesso', icone: ClipboardCheck },
        { nome: 'Em atraso', valor: r.atrasadas, tom: r.atrasadas ? 'erro' : 'neutro', icone: Clock, aoClicar: () => setFiltro(filtro === 'ATRASO' ? '' : 'ATRASO') },
        { nome: 'Aguardando aprovação', valor: r.aguardandoAprovacao },
        { nome: 'Revisões pendentes', valor: r.revisoesPendentes, icone: AlertTriangle, aoClicar: () => { setFiltroVeiculo('REVISAO'); setAba('veiculos') } },
      ]} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <Campo rotulo="Histórico desde" type="date" value={periodo.dataInicio} onChange={e => setPeriodo({ ...periodo, dataInicio: e.target.value })} />
          <Campo rotulo="Histórico até" type="date" value={periodo.dataFim} onChange={e => setPeriodo({ ...periodo, dataFim: e.target.value })} />
          <div className="min-w-0 grow basis-48"><Campo rotulo="Buscar atendimento" type="search" value={busca} onChange={e => setBusca(e.target.value)} placeholder={t('OS, placa, veículo ou cliente')} /></div>
          <Selecao rotulo="Situação" textoVazio="Todas" value={filtro} onChange={e => setFiltro(e.target.value)} opcoes={[...Object.entries(SITUACOES_ORDEM).map(([valor, x]) => ({ valor, texto: x.texto })), { valor: 'ATRASO', texto: 'Em atraso' }]} />
          <Botao onClick={() => setDialogo({ tipo: 'receber' })}><Plus className="size-4" aria-hidden /> Receber veículo</Botao>
        </div>
        <p className="mb-3 text-sm text-texto-suave">{t('As ordens em aberto aparecem sempre. O período filtra as encerradas; orçamento, diagnóstico, peças e entrega são tratados na ordem de serviço vinculada.')}</p>
        {!valido ? <p role="alert">{t('Confira o período.')}</p> : painel.falhou ? <Vazio titulo="Falha ao carregar atendimentos" acao={<Botao onClick={painel.recarregar}>Tentar novamente</Botao>} /> :
          <TabelaPaginada legenda="Atendimentos" colunas={cols} linhas={registros} chave={a => a.ordemId} carregando={painel.carregando} vazio={<Vazio icone={Wrench} titulo="Nenhum atendimento encontrado" />} />}
      </Cartao>
    </> : <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-56"><Campo rotulo="Buscar veículo" type="search" placeholder={t('Placa, modelo ou cliente')} value={buscaVeiculo} onChange={e => setBuscaVeiculo(e.target.value)} /></div>
        <Selecao rotulo="Situação" textoVazio="Todas" value={filtroVeiculo} onChange={e => setFiltroVeiculo(e.target.value)} opcoes={[{ valor: 'ATIVOS', texto: 'Ativos' }, { valor: 'INATIVOS', texto: 'Inativos' }, { valor: 'REVISAO', texto: 'Revisão pendente' }]} />
        <Botao onClick={() => setDialogo({ tipo: 'veiculo', v: null })}><Plus className="size-4" aria-hidden /> Novo veículo</Botao>
      </div>
      <p className="mb-3 text-sm text-texto-suave">{t('Veículos dos clientes, separados da frota da empresa. A revisão é sinalizada pela data ou pelo último hodômetro registrado.')}</p>
      {veiculos.falhou ? <Vazio titulo="Falha ao carregar veículos" acao={<Botao onClick={veiculos.recarregar}>Tentar novamente</Botao>} /> :
        <TabelaPaginada legenda="Veículos de clientes" colunas={colsVeiculos} linhas={lista} chave={v => v.id} carregando={veiculos.carregando} vazio={<Vazio icone={CarFront} titulo="Nenhum veículo encontrado" />} />}
    </Cartao>}
    {dialogo?.tipo === 'veiculo' && <FormularioVeiculo v={dialogo.v} fechar={() => setDialogo(null)} concluir={concluir} />}
    {dialogo?.tipo === 'receber' && <Recepcao v={dialogo.v} veiculos={veiculos.dados ?? []} fechar={() => setDialogo(null)} concluir={a => { atualizar(); setDialogo({ tipo: 'detalhe', a }) }} />}
    {dialogo?.tipo === 'historico' && <Historico v={dialogo.v} fechar={() => setDialogo(null)} />}
    {dialogo?.tipo === 'detalhe' && <Modal aberto titulo={t('Recepção da oficina') + ' · ' + formatarCodigo(dialogo.a.ordemId)} aoFechar={() => setDialogo(null)} largura="grande"><Detalhe a={dialogo.a} /></Modal>}
  </div>
}

function FormularioVeiculo({ v, fechar, concluir }: { v: VeiculoOficina | null; fechar: () => void; concluir: () => void }) {
  const { t } = useIdioma()
  const clientes = useConsulta(clientesOficina)
  const [salvando, setSalvando] = useState(false)
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = new FormData(e.currentTarget)
    setSalvando(true)
    try {
      await salvarVeiculoOficina({ clienteId: v?.clienteId ?? Number(f.get('clienteId')), placa: v?.placa ?? txt(f, 'placa'),
        marcaModelo: txt(f, 'marcaModelo'), ano: n(f, 'ano'), km: Number(f.get('km')), observacoes: txt(f, 'observacoes') || null,
        revisaoData: txt(f, 'revisaoData') || null, revisaoKm: n(f, 'revisaoKm'), ativo: f.get('ativo') === 'on', revisao: v?.revisao }, v?.id)
      toast.success(t('Veículo salvo.')); concluir()
    } catch { /* mensagem do http */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={v ? 'Editar veículo de cliente' : 'Novo veículo de cliente'} aoFechar={fechar} largura="grande">
    <form className="space-y-4" onSubmit={salvar}>
      {v ? <Campo rotulo="Cliente" value={v.cliente} readOnly /> : clientes.falhou ? <Vazio titulo="Falha ao carregar clientes" acao={<Botao type="button" onClick={clientes.recarregar}>Tentar novamente</Botao>} /> :
        <Selecao name="clienteId" rotulo="Cliente" required textoVazio="Selecione o cliente" opcoes={(clientes.dados ?? []).map(c => ({ valor: String(c.id), texto: c.nome + ' · #' + c.id }))} />}
      <div className="grid gap-3 sm:grid-cols-2">
        <Campo rotulo="Placa" name="placa" required maxLength={9} defaultValue={v?.placa} readOnly={!!v} placeholder="ABC1D23" />
        <Campo rotulo="Marca/modelo" name="marcaModelo" required maxLength={100} defaultValue={v?.marcaModelo} />
        <Campo rotulo="Ano" name="ano" type="number" min={1900} max={2100} defaultValue={v?.ano ?? ''} />
        <Campo rotulo="Hodômetro (km)" name="km" type="number" required min={v?.km ?? 0} max={99999999} defaultValue={v?.km ?? 0} />
        <Campo rotulo="Data da próxima revisão" name="revisaoData" type="date" defaultValue={v?.revisaoData ?? ''} />
        <Campo rotulo="Km da próxima revisão" name="revisaoKm" type="number" min={0} max={99999999} defaultValue={v?.revisaoKm ?? ''} />
      </div>
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={1000} defaultValue={v?.observacoes ?? ''} />
      <label className="flex items-center gap-2"><input type="checkbox" name="ativo" defaultChecked={v?.ativo ?? true} />{t('Veículo ativo')}</label>
      <p className="text-sm text-texto-suave">{t('Cliente e placa ficam fixos para preservar o histórico. Para um novo proprietário, inative o cadastro anterior e faça outro.')}</p>
      <div className="flex justify-end gap-2"><Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao><Botao type="submit" carregando={salvando} disabled={!v && (clientes.carregando || clientes.falhou)}>Salvar veículo</Botao></div>
    </form>
  </Modal>
}

function Recepcao({ v, veiculos, fechar, concluir }: { v?: VeiculoOficina; veiculos: VeiculoOficina[]; fechar: () => void; concluir: (a: AtendimentoOficina) => void }) {
  const { t } = useIdioma()
  const [id, setId] = useState(v ? String(v.id) : '')
  const escolhido = veiculos.find(x => String(x.id) === id)
  const tecnicos = useConsulta(tecnicosOficina)
  const [salvando, setSalvando] = useState(false)
  const [hoje] = useState(() => dataIso(new Date()))
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!escolhido) return
    const f = new FormData(e.currentTarget)
    setSalvando(true)
    try {
      const a = await receberVeiculo({ veiculoId: escolhido.id, kmEntrada: Number(f.get('kmEntrada')),
        combustivel: txt(f, 'combustivel') as CombustivelOficina, carroceria: txt(f, 'carroceria') as ConferenciaOficina,
        pneus: txt(f, 'pneus') as ConferenciaOficina, luzes: txt(f, 'luzes') as ConferenciaOficina,
        vistoria: txt(f, 'vistoria') || null, defeito: txt(f, 'defeito'), tecnicoId: n(f, 'tecnicoId'),
        previsao: txt(f, 'previsao') || null })
      toast.success(t('Veículo recebido. Ordem de serviço criada.')); concluir(a)
    } catch { /* mensagem do http */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo="Receber veículo" aoFechar={fechar} largura="grande">
    <form className="space-y-4" onSubmit={salvar}>
      <Selecao rotulo="Veículo disponível" required textoVazio="Selecione o veículo" value={id} onChange={e => setId(e.target.value)}
        opcoes={veiculos.filter(x => x.ativo && !x.emAtendimento).map(x => ({ valor: String(x.id), texto: x.placa + ' · ' + x.marcaModelo + ' · ' + x.cliente }))} />
      {!veiculos.some(x => x.ativo && !x.emAtendimento) && <p className="text-sm text-texto-suave">{t('Cadastre um veículo de cliente ou encerre um atendimento anterior.')}</p>}
      {escolhido && <Campo key={id} rotulo="Hodômetro de entrada (km)" name="kmEntrada" type="number" min={escolhido.km} max={99999999} defaultValue={escolhido.km} required />}
      <AreaTexto rotulo="Queixa do cliente" name="defeito" maxLength={1000} required />
      <div className="grid gap-3 sm:grid-cols-2">
        <Selecao rotulo="Combustível na entrada" name="combustivel" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(COMBUSTIVEL)} />
        <Selecao rotulo="Carroceria" name="carroceria" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
        <Selecao rotulo="Pneus" name="pneus" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
        <Selecao rotulo="Luzes" name="luzes" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
      </div>
      <AreaTexto rotulo="Observações da vistoria" name="vistoria" maxLength={1000} />
      <div className="grid gap-3 sm:grid-cols-2">
        {tecnicos.falhou ? <Vazio titulo="Falha ao carregar funcionários" acao={<Botao type="button" onClick={tecnicos.recarregar}>Tentar novamente</Botao>} /> :
          <Selecao rotulo="Responsável" name="tecnicoId" textoVazio="Sem responsável" opcoes={(tecnicos.dados ?? []).map(c => ({ valor: String(c.id), texto: c.nome }))} />}
        <Campo rotulo="Previsão de entrega" name="previsao" type="date" min={hoje} />
      </div>
      <p className="text-sm text-texto-suave">{t('A recepção cria uma ordem de serviço. Se marcar atenção, descreva a condição observada. A vistoria é declarativa e não certifica segurança mecânica.')}</p>
      <div className="flex justify-end gap-2"><Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao><Botao type="submit" carregando={salvando} disabled={!escolhido}>Abrir ordem de serviço</Botao></div>
    </form>
  </Modal>
}

function Detalhe({ a }: { a: AtendimentoOficina }) {
  const { t } = useIdioma()
  const itens = [
    ['Cliente', a.cliente], ['Hodômetro de entrada (km)', a.kmEntrada.toLocaleString()], ['Combustível na entrada', t(COMBUSTIVEL[a.combustivel])],
    ['Carroceria', t(CONFERENCIA[a.carroceria])], ['Pneus', t(CONFERENCIA[a.pneus])], ['Luzes', t(CONFERENCIA[a.luzes])],
    ['Recebido por', a.recebidoPor], ['Recepção', formatarDataHora(a.recebidoEm)], ['Previsão', data(a.previsao)],
    ['Aprovação', t(APROVACAO[a.aprovacao])], ['Total', formatarMoeda(a.total)], ['Garantia até', data(a.garantiaAte)],
  ]
  return <div className="space-y-4">
    <div className="flex flex-wrap items-center justify-between gap-2"><div><div className="text-lg font-semibold">{a.placa}</div><div className="text-texto-suave">{a.marcaModelo}</div></div><Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta></div>
    <dl className="grid grid-cols-2 gap-3 rounded-lg border border-borda p-3 sm:grid-cols-3">{itens.map(([rotulo, valor]) => <div key={rotulo}><dt className="text-sm text-texto-suave">{t(rotulo)}</dt><dd>{valor}</dd></div>)}</dl>
    <div><div className="font-medium">{t('Queixa do cliente')}</div><p className="whitespace-pre-wrap break-words">{a.defeito}</p></div>
    <div><div className="font-medium">{t('Observações da vistoria')}</div><p className="whitespace-pre-wrap break-words">{a.vistoria || '—'}</p></div>
    <Link className="inline-flex items-center gap-2 font-semibold text-primaria hover:underline" to={ordemUrl(a)}><Wrench className="size-4" aria-hidden />{t('Abrir ordem de serviço')}</Link>
  </div>
}

function Historico({ v, fechar }: { v: VeiculoOficina; fechar: () => void }) {
  const consultar = useCallback(() => historicoOficina(v.id), [v.id])
  const historico = useConsulta(consultar)
  const { t } = useIdioma()
  const [aberto, setAberto] = useState<number>()
  return <Modal aberto titulo={t('Histórico do veículo') + ' · ' + v.placa} aoFechar={fechar} largura="grande">
    <div className="space-y-3">
      {historico.carregando ? <Carregando /> : historico.falhou ? <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={historico.recarregar}>Tentar novamente</Botao>} /> :
        !historico.dados?.length ? <Vazio titulo="Nenhum atendimento encontrado" /> : historico.dados.map(a => <div key={a.ordemId} className="rounded-lg border border-borda p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div><div className="font-semibold">{formatarCodigo(a.ordemId)} · {formatarDataHora(a.recebidoEm)}</div><div className="text-sm text-texto-suave">{a.kmEntrada.toLocaleString()} km · {a.tecnico || '—'}</div></div>
            <Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta>
            <Botao variante="secundario" aria-expanded={aberto === a.ordemId} onClick={() => setAberto(aberto === a.ordemId ? undefined : a.ordemId)}>{t(aberto === a.ordemId ? 'Fechar' : 'Ver recepção')}</Botao>
          </div>
          {aberto === a.ordemId && <div className="mt-3"><Detalhe a={a} /></div>}
        </div>)}
    </div>
  </Modal>
}

import { AlertTriangle, CheckCircle, ClipboardCheck, Clock, Eye, History, Laptop, Plus, RefreshCw, Wrench } from 'lucide-react'
import { useCallback, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { FormularioItem } from '../components/itens/FormularioItem'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores, Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { garantiasAssistencia, historicoAssistencia, listarEquipamentosAssistencia, painelAssistencia, receberAssistencia, registrarTesteAssistencia, tecnicosAssistencia, testesAssistencia } from '../services/assistencia'
import type { AtendimentoAssistencia, ConferenciaAssistencia, EquipamentoAssistencia, PrioridadeAssistencia, ResultadoAssistencia } from '../types/assistencia'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../utils/formatadores'
import { SITUACOES_ORDEM } from '../utils/ordem'

const CONFERENCIA: Record<ConferenciaAssistencia, string> = { OK: 'OK', ATENCAO: 'Atenção', NAO_VERIFICADO: 'Não verificado', NAO_SE_APLICA: 'Não se aplica' }
const RESULTADOS: Record<ResultadoAssistencia, string> = { APROVADO: 'Teste aprovado', REPROVADO: 'Teste reprovado', DISPENSADO: 'Teste dispensado', INVALIDADO: 'Teste invalidado' }
const PRIORIDADES: Record<PrioridadeAssistencia, string> = { BAIXA: 'Baixa', NORMAL: 'Normal', ALTA: 'Alta', URGENTE: 'Urgente' }
const APROVACAO = { PENDENTE: 'Pendente', APROVADO: 'Aprovado', RECUSADO: 'Recusado' }
const opcoes = (m: Record<string, string>) => Object.entries(m).map(([valor, texto]) => ({ valor, texto }))
const data = (s: string | null) => s ? formatarData(s) : '—'
const txt = (f: FormData, k: string) => String(f.get(k) ?? '').trim()
const num = (f: FormData, k: string) => txt(f, k) ? Number(f.get(k)) : null
const encerrada = (a: AtendimentoAssistencia) => a.status === 'ENTREGUE' || a.status === 'CANCELADA'
const liberada = (a: AtendimentoAssistencia) => a.ultimoResultado === 'APROVADO' || a.ultimoResultado === 'DISPENSADO'
const ordemUrl = (id: number) => '/ordens-servico?abrir=' + id
const buscaEm = (b: string, ...valores: (string | number | null)[]) =>
  valores.some(v => String(v ?? '').toLocaleLowerCase().includes(b.trim().toLocaleLowerCase()))
const tomTeste = (r: ResultadoAssistencia | null) => r === 'APROVADO' ? 'sucesso' : r === 'REPROVADO' ? 'erro' : r === 'DISPENSADO' ? 'info' : 'aviso'
type Dialogo = { tipo: 'novo' } | { tipo: 'receber'; item?: EquipamentoAssistencia } | { tipo: 'detalhe'; a: AtendimentoAssistencia } | { tipo: 'historico'; item: EquipamentoAssistencia }

export default function Assistencia() {
  const { t } = useIdioma()
  const [aba, setAba] = useState<'atendimentos' | 'equipamentos'>('atendimentos')
  const [dialogo, setDialogo] = useState<Dialogo | null>(null)
  const [periodo, setPeriodo] = useState(() => ultimosDias(30))
  const [hoje] = useState(() => dataIso(new Date()))
  const [busca, setBusca] = useState('')
  const [buscaItem, setBuscaItem] = useState('')
  const [filtro, setFiltro] = useState('')
  const [filtroItem, setFiltroItem] = useState('')
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consultar = useCallback(() => valido ? painelAssistencia(periodo.dataInicio, periodo.dataFim) : Promise.resolve(null),
    [periodo.dataInicio, periodo.dataFim, valido])
  const painel = useConsulta(consultar)
  const equipamentos = useConsulta(listarEquipamentosAssistencia)
  const atualizar = () => { painel.recarregar(); equipamentos.recarregar() }
  const r = painel.dados
  const registros = (r?.atendimentos ?? []).filter(a =>
    buscaEm(busca, a.ordemId, a.equipamento, a.identificacao, a.cliente, a.tecnico, a.defeito) &&
    (!filtro || (filtro === 'TESTE' ? !encerrada(a) && !liberada(a) : filtro === 'GARANTIA' ? !encerrada(a) && a.ordemGarantiaId != null :
      filtro === 'ATRASO' ? !encerrada(a) && !!a.previsao && a.previsao < hoje : a.status === filtro)))
  const lista = (equipamentos.dados ?? []).filter(i => buscaEm(buscaItem, i.descricao, i.identificacao, i.tipo, i.cliente) &&
    (!filtroItem || (filtroItem === 'EM_ATENDIMENTO' ? i.emAtendimento : !i.emAtendimento)))
  const cols: Coluna<AtendimentoAssistencia>[] = [
    { titulo: 'OS', celula: a => <Link className="font-semibold text-primaria hover:underline" to={ordemUrl(a.ordemId)}>{formatarCodigo(a.ordemId)}</Link> },
    { titulo: 'Equipamento', celula: a => <><span className="block font-semibold">{a.equipamento}</span><span className="text-texto-suave">{a.identificacao || a.tipo}</span>{a.ordemGarantiaId != null && <div><Etiqueta tom="info">Retorno em garantia</Etiqueta></div>}</> },
    { titulo: 'Cliente', celula: a => a.cliente },
    { titulo: 'Previsão', celula: a => <>{data(a.previsao)}{!encerrada(a) && a.previsao && a.previsao < hoje && <div><Etiqueta tom="erro">Em atraso</Etiqueta></div>}</> },
    { titulo: 'Situação', celula: a => <Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta> },
    { titulo: 'Teste final', celula: a => <Etiqueta tom={tomTeste(a.ultimoResultado)}>{a.ultimoResultado ? RESULTADOS[a.ultimoResultado] : 'Aguardando teste'}</Etiqueta> },
    { titulo: 'Total', numerica: true, celula: a => formatarMoeda(a.total) },
    { titulo: 'Ações', celula: a => <BotaoIcone icone={Eye} dica={t('Ver atendimento e testes')} alvo={formatarCodigo(a.ordemId)} onClick={() => setDialogo({ tipo: 'detalhe', a })} /> },
  ]
  const colsItens: Coluna<EquipamentoAssistencia>[] = [
    { titulo: 'Equipamento', celula: i => <><span className="block font-semibold">{i.descricao}</span><span className="text-texto-suave">{i.tipo}</span></> },
    { titulo: 'Identificação', celula: i => i.identificacao || '—' },
    { titulo: 'Cliente', celula: i => i.cliente },
    { titulo: 'Situação', celula: i => <Etiqueta tom={i.emAtendimento ? 'info' : 'sucesso'}>{i.emAtendimento ? 'Em atendimento' : 'Disponível'}</Etiqueta> },
    { titulo: 'Ações', celula: i => <div className="flex gap-1"><BotaoIcone icone={History} dica={t('Histórico do equipamento')} alvo={i.descricao} onClick={() => setDialogo({ tipo: 'historico', item: i })} />
      {!i.emAtendimento && <BotaoIcone icone={Plus} dica={t('Receber equipamento')} alvo={i.descricao} onClick={() => setDialogo({ tipo: 'receber', item: i })} />}</div> },
  ]
  return <div className="space-y-5">
    <div className="flex flex-wrap justify-between gap-2">
      <div className="flex flex-wrap gap-2" aria-label={t('Seção da assistência')}>
        <Botao variante={aba === 'atendimentos' ? 'primario' : 'secundario'} aria-pressed={aba === 'atendimentos'} onClick={() => setAba('atendimentos')}><Wrench className="size-4" aria-hidden /> Atendimentos</Botao>
        <Botao variante={aba === 'equipamentos' ? 'primario' : 'secundario'} aria-pressed={aba === 'equipamentos'} onClick={() => setAba('equipamentos')}><Laptop className="size-4" aria-hidden /> Equipamentos de clientes</Botao>
      </div>
      <Botao variante="secundario" onClick={atualizar}><RefreshCw className="size-4" aria-hidden /> Atualizar</Botao>
    </div>
    {aba === 'atendimentos' ? <>
      {valido && r && <Indicadores itens={[
        { nome: 'Ordens abertas', valor: r.abertas, icone: Wrench },
        { nome: 'Prontas', valor: r.prontas, tom: 'sucesso', icone: CheckCircle },
        { nome: 'Em atraso', valor: r.atrasadas, tom: r.atrasadas ? 'erro' : 'neutro', icone: Clock, aoClicar: () => setFiltro(filtro === 'ATRASO' ? '' : 'ATRASO') },
        { nome: 'Aguardando teste', valor: r.aguardandoTeste, icone: ClipboardCheck, aoClicar: () => setFiltro(filtro === 'TESTE' ? '' : 'TESTE') },
        { nome: 'Retornos em garantia', valor: r.retornosGarantia, icone: AlertTriangle, aoClicar: () => setFiltro(filtro === 'GARANTIA' ? '' : 'GARANTIA') },
      ]} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <Campo rotulo="Histórico desde" type="date" value={periodo.dataInicio} onChange={e => setPeriodo({ ...periodo, dataInicio: e.target.value })} />
          <Campo rotulo="Histórico até" type="date" value={periodo.dataFim} onChange={e => setPeriodo({ ...periodo, dataFim: e.target.value })} />
          <div className="min-w-0 grow basis-48"><Campo rotulo="Buscar atendimento" type="search" value={busca} onChange={e => setBusca(e.target.value)} placeholder={t('OS, equipamento, série ou cliente')} /></div>
          <Selecao rotulo="Situação" textoVazio="Todas" value={filtro} onChange={e => setFiltro(e.target.value)} opcoes={[...Object.entries(SITUACOES_ORDEM).map(([valor, s]) => ({ valor, texto: s.texto })), { valor: 'ATRASO', texto: 'Em atraso' }, { valor: 'TESTE', texto: 'Aguardando teste' }, { valor: 'GARANTIA', texto: 'Retorno em garantia' }]} />
          <Botao onClick={() => setDialogo({ tipo: 'receber' })}><Plus className="size-4" aria-hidden /> Receber equipamento</Botao>
        </div>
        <p className="mb-3 text-sm text-texto-suave">{t('As ordens em aberto aparecem sempre. O período filtra as encerradas. Diagnóstico, orçamento, peças e cobrança ficam na OS vinculada.')}</p>
        {!valido ? <p role="alert">{t('Confira o período.')}</p> : painel.falhou ? <Vazio titulo="Falha ao carregar atendimentos" acao={<Botao onClick={painel.recarregar}>Tentar novamente</Botao>} /> :
          <TabelaPaginada legenda="Atendimentos" colunas={cols} linhas={registros} chave={a => a.ordemId} carregando={painel.carregando} vazio={<Vazio icone={Wrench} titulo="Nenhum atendimento encontrado" />} />}
      </Cartao>
    </> : <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-0 grow basis-48"><Campo rotulo="Buscar equipamento" type="search" placeholder={t('Equipamento, série ou cliente')} value={buscaItem} onChange={e => setBuscaItem(e.target.value)} /></div>
        <Selecao rotulo="Situação" textoVazio="Todas" value={filtroItem} onChange={e => setFiltroItem(e.target.value)} opcoes={[{ valor: 'LIVRE', texto: 'Disponível' }, { valor: 'EM_ATENDIMENTO', texto: 'Em atendimento' }]} />
        <Botao onClick={() => setDialogo({ tipo: 'novo' })}><Plus className="size-4" aria-hidden /> Novo equipamento</Botao>
      </div>
      <p className="mb-3 text-sm text-texto-suave">{t('Os equipamentos usam o cadastro de itens do cliente. Não registre senhas, PINs ou códigos de desbloqueio.')}</p>
      {equipamentos.falhou ? <Vazio titulo="Falha ao carregar equipamentos" acao={<Botao onClick={equipamentos.recarregar}>Tentar novamente</Botao>} /> :
        <TabelaPaginada legenda="Equipamentos de clientes" colunas={colsItens} linhas={lista} chave={i => i.id} carregando={equipamentos.carregando} vazio={<Vazio icone={Laptop} titulo="Nenhum equipamento encontrado" />} />}
    </Cartao>}
    {dialogo?.tipo === 'novo' && <FormularioItem item={null} tipoPadrao="Aparelho" aviso="Não registre senhas, PINs ou códigos de desbloqueio." aoFechar={() => setDialogo(null)} aoSalvar={() => { setDialogo(null); atualizar() }} />}
    {dialogo?.tipo === 'receber' && <Recepcao item={dialogo.item} equipamentos={equipamentos.dados ?? []} fechar={() => setDialogo(null)} concluir={a => { atualizar(); setDialogo({ tipo: 'detalhe', a }) }} />}
    {dialogo?.tipo === 'detalhe' && <Modal aberto titulo={t('Atendimento de assistência') + ' · ' + formatarCodigo(dialogo.a.ordemId)} largura="grande" aoFechar={() => setDialogo(null)}>
      <Detalhe a={dialogo.a} atualizar={a => { setDialogo({ tipo: 'detalhe', a }); atualizar() }} />
    </Modal>}
    {dialogo?.tipo === 'historico' && <Historico item={dialogo.item} fechar={() => setDialogo(null)} selecionar={a => setDialogo({ tipo: 'detalhe', a })} />}
  </div>
}

function Recepcao({ item, equipamentos, fechar, concluir }: { item?: EquipamentoAssistencia; equipamentos: EquipamentoAssistencia[]; fechar: () => void; concluir: (a: AtendimentoAssistencia) => void }) {
  const { t } = useIdioma()
  const [id, setId] = useState(item ? String(item.id) : '')
  const [garantia, setGarantia] = useState('')
  const consultar = useCallback(() => id ? garantiasAssistencia(Number(id)) : Promise.resolve([]), [id])
  const garantias = useConsulta(consultar)
  const tecnicos = useConsulta(tecnicosAssistencia)
  const [hoje] = useState(() => dataIso(new Date()))
  const [salvando, setSalvando] = useState(false)
  const escolhido = equipamentos.find(i => String(i.id) === id && !i.emAtendimento)
  async function registrar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!escolhido) return
    const f = new FormData(e.currentTarget)
    setSalvando(true)
    try {
      const a = await receberAssistencia({ itemId: escolhido.id, defeito: txt(f, 'defeito'),
        carcaca: txt(f, 'carcaca') as ConferenciaAssistencia, tela: txt(f, 'tela') as ConferenciaAssistencia,
        energia: txt(f, 'energia') as ConferenciaAssistencia, conectores: txt(f, 'conectores') as ConferenciaAssistencia,
        acessorios: txt(f, 'acessorios') || null, vistoria: txt(f, 'vistoria') || null, tecnicoId: num(f, 'tecnicoId'),
        previsao: txt(f, 'previsao') || null, prioridade: txt(f, 'prioridade') as PrioridadeAssistencia,
        ordemGarantiaId: garantia ? Number(garantia) : null })
      toast.success(t('Equipamento recebido. Ordem de serviço criada.')); concluir(a)
    } catch { /* mensagem do HTTP */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo="Receber equipamento" largura="grande" aoFechar={fechar}>
    <form className="space-y-4" onSubmit={registrar}>
      <Selecao rotulo="Equipamento disponível" required textoVazio="Selecione o equipamento" value={id} onChange={e => { setId(e.target.value); setGarantia('') }}
        opcoes={equipamentos.filter(i => !i.emAtendimento).map(i => ({ valor: String(i.id), texto: i.descricao + ' · ' + (i.identificacao || i.tipo) + ' · ' + i.cliente }))} />
      {!equipamentos.some(i => !i.emAtendimento) && <p className="text-sm text-texto-suave">{t('Cadastre um equipamento na aba de equipamentos ou encerre a ordem anterior.')}</p>}
      {escolhido && (garantias.carregando ? <Carregando /> : garantias.falhou ? <Vazio titulo="Falha ao consultar garantias" acao={<Botao type="button" onClick={garantias.recarregar}>Tentar novamente</Botao>} /> :
        <Selecao rotulo="Retorno para avaliação em garantia" value={garantia} onChange={e => setGarantia(e.target.value)} textoVazio="Novo atendimento (sem vínculo)"
          opcoes={(garantias.dados ?? []).map(g => ({ valor: String(g.ordemId), texto: 'OS ' + formatarCodigo(g.ordemId) + ' · ' + t('Garantia até') + ' ' + formatarData(g.garantiaAte) }))} />)}
      {garantia && <p className="text-sm text-texto-suave">{t('O vínculo apenas identifica uma garantia vigente para avaliação. Não aprova cobertura nem concede desconto automaticamente.')}</p>}
      <AreaTexto rotulo="Queixa do cliente" name="defeito" required maxLength={1000} />
      <div className="grid gap-3 sm:grid-cols-2">
        <Selecao rotulo="Carcaça" name="carcaca" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
        <Selecao rotulo="Tela" name="tela" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
        <Selecao rotulo="Liga e desliga" name="energia" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
        <Selecao rotulo="Botões e conectores" name="conectores" required defaultValue="NAO_VERIFICADO" opcoes={opcoes(CONFERENCIA)} />
      </div>
      <AreaTexto rotulo="Acessórios entregues" name="acessorios" maxLength={500} />
      <AreaTexto rotulo="Observações da vistoria" name="vistoria" maxLength={1000} />
      <div className="grid gap-3 sm:grid-cols-2">
        {tecnicos.falhou ? <Vazio titulo="Falha ao carregar funcionários" acao={<Botao type="button" onClick={tecnicos.recarregar}>Tentar novamente</Botao>} /> :
          <Selecao rotulo="Responsável" name="tecnicoId" textoVazio="Sem responsável" opcoes={(tecnicos.dados ?? []).map(c => ({ valor: String(c.id), texto: c.nome }))} />}
        <Campo rotulo="Previsão de entrega" name="previsao" type="date" min={hoje} />
        <Selecao rotulo="Prioridade" name="prioridade" required defaultValue="NORMAL" opcoes={opcoes(PRIORIDADES)} />
      </div>
      <p className="text-sm text-texto-suave">{t('Descreva os itens com atenção. Não registre senhas, PINs, códigos de desbloqueio ou dados pessoais do conteúdo do aparelho.')}</p>
      <div className="flex justify-end gap-2"><Botao type="button" variante="secundario" onClick={fechar}>Voltar</Botao><Botao type="submit" carregando={salvando} disabled={!escolhido || garantias.carregando || garantias.falhou}>Abrir ordem de serviço</Botao></div>
    </form>
  </Modal>
}

function Detalhe({ a, atualizar }: { a: AtendimentoAssistencia; atualizar: (a: AtendimentoAssistencia) => void }) {
  const { t } = useIdioma()
  const consultar = useCallback(() => testesAssistencia(a.ordemId), [a.ordemId])
  const testes = useConsulta(consultar)
  const [resultado, setResultado] = useState<Exclude<ResultadoAssistencia, 'INVALIDADO'> | ''>('')
  const [detalhe, setDetalhe] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function registrar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (!resultado || !detalhe.trim()) return
    setSalvando(true)
    try {
      const novo = await registrarTesteAssistencia(a.ordemId, resultado, detalhe.trim())
      setResultado(''); setDetalhe(''); atualizar(novo); testes.recarregar()
      toast.success(t('Teste registrado.'))
    } catch { /* mensagem do HTTP */ } finally { setSalvando(false) }
  }
  const campos = [
    ['Cliente', a.cliente], ['Identificação', a.identificacao || '—'], ['Carcaça', t(CONFERENCIA[a.carcaca])], ['Tela', t(CONFERENCIA[a.tela])],
    ['Liga e desliga', t(CONFERENCIA[a.energia])], ['Botões e conectores', t(CONFERENCIA[a.conectores])], ['Recebido por', a.recebidoPor],
    ['Recepção', formatarDataHora(a.recebidoEm)], ['Previsão', data(a.previsao)], ['Aprovação', t(APROVACAO[a.aprovacao])],
    ['Total', formatarMoeda(a.total)], ['Garantia até', data(a.garantiaAte)],
  ]
  return <div className="space-y-4">
    <div className="flex flex-wrap items-center justify-between gap-2">
      <div><div className="text-lg font-semibold">{a.equipamento}</div><div className="text-texto-suave">{a.tipo}</div></div>
      <Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta>
      <Etiqueta tom={tomTeste(a.ultimoResultado)}>{a.ultimoResultado ? RESULTADOS[a.ultimoResultado] : 'Aguardando teste'}</Etiqueta>
    </div>
    {a.ordemGarantiaId != null && <div className="rounded-lg border border-borda bg-rebaixado p-3 text-sm">
      {t('Retorno para avaliação em garantia')}: <Link className="font-semibold text-primaria hover:underline" to={ordemUrl(a.ordemGarantiaId)}>{t('OS')} {formatarCodigo(a.ordemGarantiaId)}</Link> · {t('Garantia até')} {data(a.garantiaOrigemAte)}
    </div>}
    <dl className="grid grid-cols-2 gap-3 rounded-lg border border-borda p-3 sm:grid-cols-3">{campos.map(([r, v]) => <div key={r}><dt className="text-sm text-texto-suave">{t(r)}</dt><dd className="break-words">{v}</dd></div>)}</dl>
    {[['Queixa do cliente', a.defeito], ['Acessórios entregues', a.acessorios], ['Observações da vistoria', a.vistoria]].map(([r, v]) => <div key={r}><div className="font-medium">{t(r || '')}</div><p className="whitespace-pre-wrap break-words">{v || '—'}</p></div>)}
    <Link className="inline-flex items-center gap-2 font-semibold text-primaria hover:underline" to={ordemUrl(a.ordemId)}><Wrench className="size-4" aria-hidden />{t('Abrir ordem de serviço')}</Link>
    <div className="space-y-3 border-t border-borda pt-4">
      <h3 className="font-semibold">{t('Controle de testes de funcionamento')}</h3>
      {!encerrada(a) && <form className="space-y-3" onSubmit={registrar}>
        <Selecao rotulo="Resultado do teste" required disabled={salvando} value={resultado} textoVazio="Selecione o resultado" onChange={e => setResultado(e.target.value as typeof resultado)}
          opcoes={opcoes({ APROVADO: RESULTADOS.APROVADO, REPROVADO: RESULTADOS.REPROVADO, DISPENSADO: RESULTADOS.DISPENSADO })} />
        <AreaTexto rotulo="Evidência ou justificativa do teste" disabled={salvando} value={detalhe} onChange={e => setDetalhe(e.target.value)} maxLength={1000} required />
        <p className="text-sm text-texto-suave">{t('Para ficar pronta ou ser entregue, a OS precisa de teste aprovado ou dispensa justificada. Uma edição da OS invalida a última liberação. Uma reprovação reabre a ordem pronta.')}</p>
        <Botao type="submit" carregando={salvando} disabled={!resultado || !detalhe.trim()}>Registrar teste</Botao>
      </form>}
      {testes.carregando ? <Carregando /> : testes.falhou ? <Vazio titulo="Falha ao carregar testes" acao={<Botao onClick={testes.recarregar}>Tentar novamente</Botao>} /> :
        !testes.dados?.length ? <p className="text-sm text-texto-suave">{t('Nenhum teste registrado.')}</p> : testes.dados.map(s => <div className="rounded-lg border border-borda p-3" key={s.id}>
          <div className="flex flex-wrap items-center justify-between gap-2"><Etiqueta tom={tomTeste(s.resultado)}>{RESULTADOS[s.resultado]}</Etiqueta><span className="text-sm text-texto-suave">{s.usuario} · {formatarDataHora(s.registradoEm)}</span></div>
          <p className="mt-2 whitespace-pre-wrap break-words">{s.detalhe}</p>
        </div>)}
    </div>
  </div>
}

function Historico({ item, fechar, selecionar }: { item: EquipamentoAssistencia; fechar: () => void; selecionar: (a: AtendimentoAssistencia) => void }) {
  const { t } = useIdioma()
  const consultar = useCallback(() => historicoAssistencia(item.id), [item.id])
  const historico = useConsulta(consultar)
  return <Modal aberto titulo={t('Histórico do equipamento') + ' · ' + item.descricao} largura="grande" aoFechar={fechar}>
    <div className="space-y-3">
      {historico.carregando ? <Carregando /> : historico.falhou ? <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={historico.recarregar}>Tentar novamente</Botao>} /> :
        !historico.dados?.length ? <Vazio titulo="Nenhum atendimento encontrado" /> : historico.dados.map(a => <div key={a.ordemId} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-borda p-3">
          <div><div className="font-semibold">{formatarCodigo(a.ordemId)} · {formatarDataHora(a.recebidoEm)}</div><div className="text-sm text-texto-suave">{t('Garantia até')} {data(a.garantiaAte)}</div></div>
          <Etiqueta tom={SITUACOES_ORDEM[a.status].tom}>{SITUACOES_ORDEM[a.status].texto}</Etiqueta>
          <Botao variante="secundario" onClick={() => selecionar(a)}>{t('Ver atendimento e testes')}</Botao>
        </div>)}
    </div>
  </Modal>
}

import { Banknote, CalendarClock, CheckCircle2, Eye, Pencil, Plus, Wrench } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { cancelarManutencao, opcoesManutencao, painelManutencao, salvarManutencao } from '../services/manutencoesFrota'
import type { EntradaManutencao, ItemManutencao, ManutencaoFrota, PrazoManutencao, SituacaoManutencao,
  TipoManutencao, VeiculoManutencao } from '../types/manutencaoFrota'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarData } from '../utils/formatadores'

const TIPOS: Record<TipoManutencao, string> = { PREVENTIVA: 'Preventiva', CORRETIVA: 'Corretiva' }
const SITUACOES: Record<SituacaoManutencao, string> = {
  PROGRAMADA: 'Programada', EM_ANDAMENTO: 'Em andamento', CONCLUIDA: 'Concluída', CANCELADA: 'Cancelada',
}
const PRAZOS: Record<PrazoManutencao, string> = {
  SEM_PRAZO: 'Sem prazo', NO_PRAZO: 'No prazo', PROXIMA: 'Próxima do prazo', VENCIDA: 'Prazo atingido', ENCERRADA: 'Encerrada',
}
const opcoes = (mapa: Record<string, string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const abertas = (s: SituacaoManutencao) => s === 'PROGRAMADA' || s === 'EM_ANDAMENTO'
const data = (d: string | null) => d ? formatarData(d) : '—'
const rotuloVeiculo = (v: VeiculoManutencao) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo
const prazoTom = (p: PrazoManutencao) => p === 'VENCIDA' ? 'erro' : p === 'PROXIMA' ? 'aviso' : p === 'NO_PRAZO' ? 'sucesso' : 'neutro'
const situacaoTom = (s: SituacaoManutencao) => s === 'CONCLUIDA' ? 'sucesso' : s === 'EM_ANDAMENTO' ? 'info' : s === 'PROGRAMADA' ? 'aviso' : 'neutro'

function periodoRapido(preset: string) {
  const hoje = new Date()
  const fim = dataIso(hoje)
  if (preset === 'mes') return { dataInicio: fim.slice(0, 7) + '-01', dataFim: fim }
  if (preset === 'ano') return { dataInicio: fim.slice(0, 4) + '-01-01', dataFim: fim }
  return ultimosDias(preset === 'semana' ? 7 : 1)
}

export default function ManutencoesFrota() {
  const { t, idioma } = useIdioma()
  const { dados: veiculos, carregando, falhou, recarregar: atualizarVeiculos } = useConsulta(opcoesManutencao)
  const [veiculo, setVeiculo] = useState('')
  const [preset, setPreset] = useState('mes')
  const [periodo, setPeriodo] = useState(() => periodoRapido('mes'))
  const [busca, setBusca] = useState('')
  const [tipo, setTipo] = useState('')
  const [situacao, setSituacao] = useState('')
  const [prazo, setPrazo] = useState('')
  const [form, setForm] = useState<ManutencaoFrota | 'novo' | null>(null)
  const [detalhe, setDetalhe] = useState<ItemManutencao | null>(null)
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consultar = useCallback(() => valido ? painelManutencao(veiculo, periodo.dataInicio, periodo.dataFim)
    : Promise.resolve(null), [valido, veiculo, periodo.dataInicio, periodo.dataFim])
  const painel = useConsulta(consultar)
  const numero = (v: number) => new Intl.NumberFormat(idioma).format(v)
  const moeda = (v: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter(({ manutencao: m, prazo: p }) =>
    (!tipo || tipo === m.tipo) && (!situacao || situacao === m.situacao) && (!prazo || prazo === p) &&
    [m.servico, m.oficina, m.placa, m.numeroFrota].some((v) => v?.toLocaleLowerCase().includes(termo)),
  )
  const r = painel.dados?.resumo
  const colunas: Coluna<ItemManutencao>[] = [
    { titulo: 'Veículo', celula: ({ manutencao: m }) => <>{m.numeroFrota}<div className="text-xs text-texto-suave">{m.placa}</div></> },
    { titulo: 'Serviço', celula: ({ manutencao: m }) => <>{m.servico}<div className="text-xs text-texto-suave">{m.oficina ?? '—'}</div></> },
    { titulo: 'Tipo', celula: ({ manutencao: m }) => t(TIPOS[m.tipo]) },
    { titulo: 'Data prevista', celula: ({ manutencao: m }) => data(m.dataPrevista) },
    { titulo: 'Km previsto', celula: ({ manutencao: m }) => m.kmPrevisto === null ? '—' : numero(m.kmPrevisto) },
    { titulo: 'Data de conclusão', celula: ({ manutencao: m }) => data(m.dataConclusao) },
    { titulo: 'Custo realizado', celula: ({ manutencao: m }) => m.dataConclusao ? moeda(m.total) : '—', numerica: true },
    { titulo: 'Situação', celula: ({ manutencao: m, prazo: p }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={situacaoTom(m.situacao)}>{SITUACOES[m.situacao]}</Etiqueta>
      {abertas(m.situacao) && <Etiqueta tom={prazoTom(p)}>{PRAZOS[p]}</Etiqueta>}
    </div> },
    { titulo: 'Ações', celula: (item) => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver manutenção')} alvo={item.manutencao.servico} onClick={() => setDetalhe(item)} />
      {abertas(item.manutencao.situacao) && <BotaoIcone icone={Pencil} dica={t('Editar manutenção')} alvo={item.manutencao.servico}
        onClick={() => setForm(item.manutencao)} />}
    </div> },
  ]
  function atualizar() { painel.recarregar(); atualizarVeiculos() }
  if (carregando) return <Carregando />
  if (falhou || !veiculos) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={atualizarVeiculos}>Tentar novamente</Botao>} /></Cartao>
  if (!veiculos.length) return <Cartao><Vazio icone={Wrench} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para registrar manutenções." /></Cartao>

  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-64">
            <Selecao rotulo="Veículo" value={veiculo} textoVazio="Todos" onChange={(e) => setVeiculo(e.target.value)}
              opcoes={veiculos.map((v) => ({ valor: String(v.id), texto: rotuloVeiculo(v) + (v.ativo ? '' : ' (' + t('Inativo') + ')') }))} />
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
        <p className="mt-2 text-sm text-texto-suave">{t('As pendências aparecem em qualquer período. O histórico e os custos usam as datas de conclusão ou cancelamento.')}</p>
        {!valido && <p role="alert" className="mt-2 text-sm text-erro-texto">{t('Confira o período.')}</p>}
      </Cartao>
      {valido && r && <>
        <Indicadores itens={[
          { nome: 'Programadas', valor: r.programadas, icone: CalendarClock },
          { nome: 'Em andamento', valor: r.emAndamento, icone: Wrench },
          { nome: 'Prazos atingidos', valor: r.vencidas, detalhe: numero(r.proximas) + ' ' + t('próximas do prazo'), tom: r.vencidas ? 'erro' : 'neutro' },
          { nome: 'Concluídas no período', valor: r.concluidas, icone: CheckCircle2 },
          { nome: 'Custo no período', valor: moeda(r.total), icone: Banknote },
        ]} />
        <Cartao>
          <dl className="grid grid-cols-1 gap-2 sm:grid-cols-3">
            {[['Peças', r.pecas], ['Mão de obra', r.maoObra], ['Outras despesas', r.outros]].map(([nome, valor]) =>
              <div key={nome} className="flex items-center justify-between gap-2 text-sm sm:block">
                <dt className="text-texto-suave">{t(String(nome))}</dt><dd className="font-semibold">{moeda(Number(valor))}</dd>
              </div>)}
          </dl>
        </Cartao>
      </>}
      {valido && <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52">
            <Campo rotulo="Buscar manutenção" type="search" placeholder={t('Serviço, oficina ou placa')} value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          <Selecao rotulo="Tipo" textoVazio="Todos" value={tipo} onChange={(e) => setTipo(e.target.value)} opcoes={opcoes(TIPOS)} />
          <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={(e) => setSituacao(e.target.value)} opcoes={opcoes(SITUACOES)} />
          <Selecao rotulo="Prazo" textoVazio="Todos" value={prazo} onChange={(e) => setPrazo(e.target.value)} opcoes={opcoes(PRAZOS)} />
          <Botao disabled={!veiculos.some((v) => v.ativo)} onClick={() => setForm('novo')}><Plus aria-hidden className="size-4" /> Nova manutenção</Botao>
        </div>
        <TabelaPaginada ajustavel legenda="Manutenções" linhas={linhas} colunas={colunas} chave={(a) => a.manutencao.id} carregando={painel.carregando}
          vazio={<Vazio icone={Wrench} titulo={painel.falhou ? 'Falha ao carregar manutenções' : 'Nenhuma manutenção encontrada'}
            acao={painel.falhou ? <Botao onClick={painel.recarregar}>Tentar novamente</Botao> :
              busca || tipo || situacao || prazo ? <Botao variante="secundario" onClick={() => { setBusca(''); setTipo(''); setSituacao(''); setPrazo('') }}>Limpar filtros</Botao> : undefined} />}
        />
        <p className="mt-3 text-sm text-texto-suave">{t('O prazo é atingido na data prevista ou no km previsto, o que ocorrer primeiro. Próxima do prazo significa até 30 dias ou 500 km restantes. Os totais excluem cancelamentos.')}</p>
      </Cartao>}
      {form && <Formulario m={form === 'novo' ? null : form} veiculos={veiculos} sugestao={veiculo} fechar={() => setForm(null)} atualizar={atualizar} />}
      {detalhe && <Detalhe item={detalhe} fechar={() => setDetalhe(null)} atualizar={atualizar} />}
    </div>
  )
}

function Formulario({ m, veiculos, sugestao, fechar, atualizar }: {
  m: ManutencaoFrota | null; veiculos: VeiculoManutencao[]; sugestao: string; fechar: () => void; atualizar: () => void
}) {
  const { t, idioma } = useIdioma()
  const [hoje] = useState(() => dataIso(new Date()))
  const [veiculo, setVeiculo] = useState(String(m?.veiculoId ?? (veiculos.find((v) => v.ativo && String(v.id) === sugestao)?.id ?? veiculos.find((v) => v.ativo)?.id ?? '')))
  const [situacao, setSituacao] = useState<EntradaManutencao['situacao']>(m?.situacao === 'EM_ANDAMENTO' ? 'EM_ANDAMENTO' : 'PROGRAMADA')
  const [salvando, setSalvando] = useState(false)
  const concluida = situacao === 'CONCLUIDA'
  const iniciada = situacao !== 'PROGRAMADA'
  const v = veiculos.find((v) => String(v.id) === veiculo)
  const [pecas, setPecas] = useState('0')
  const [maoObra, setMaoObra] = useState('0')
  const [outros, setOutros] = useState('0')
  const moeda = (n: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(n)
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    const ler = (campo: string) => String(f.get(campo) ?? '').trim()
    const opcional = (campo: string) => ler(campo) || null
    const numerico = (campo: string) => ler(campo) ? Number(ler(campo)) : null
    setSalvando(true)
    try {
      await salvarManutencao({
        veiculoId: Number(veiculo), tipo: ler('tipo') as TipoManutencao, situacao, servico: ler('servico'),
        oficina: opcional('oficina'), dataPrevista: opcional('dataPrevista'), kmPrevisto: numerico('kmPrevisto'),
        dataInicio: iniciada ? opcional('dataInicio') : null, dataConclusao: concluida ? opcional('dataConclusao') : null,
        kmRealizado: concluida ? numerico('kmRealizado') : null, valorPrevisto: numerico('valorPrevisto'),
        pecas: concluida ? Number(pecas) : 0, maoObra: concluida ? Number(maoObra) : 0, outros: concluida ? Number(outros) : 0,
        comprovante: opcional('comprovante'), observacoes: opcional('observacoes'), revisao: m?.revisao,
      }, m?.id)
      toast.success(t('Manutenção salva.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo={m ? 'Editar manutenção' : 'Nova manutenção'} largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        <Selecao rotulo="Veículo" name="veiculo" value={veiculo} disabled={!!m} required onChange={(e) => setVeiculo(e.target.value)}
          opcoes={veiculos.filter((v) => v.ativo || v.id === m?.veiculoId).map((v) => ({ valor: String(v.id), texto: rotuloVeiculo(v) }))} />
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <Campo rotulo="Serviço" name="servico" maxLength={120} required defaultValue={m?.servico ?? ''} />
          <Selecao rotulo="Tipo" name="tipo" defaultValue={m?.tipo ?? 'PREVENTIVA'} opcoes={opcoes(TIPOS)} />
          <Selecao rotulo="Situação" name="situacao" value={situacao} onChange={(e) => setSituacao(e.target.value as EntradaManutencao['situacao'])}
            opcoes={opcoes(SITUACOES).filter((s) => s.valor !== 'CANCELADA' && !(m?.situacao === 'EM_ANDAMENTO' && s.valor === 'PROGRAMADA'))} />
          <Campo rotulo="Oficina" name="oficina" defaultValue={m?.oficina ?? ''} maxLength={120} />
          <Campo rotulo="Data prevista" type="date" name="dataPrevista" defaultValue={m?.dataPrevista ?? ''} />
          <Campo rotulo="Km previsto" type="number" name="kmPrevisto" min={0} max={2147483647} defaultValue={m?.kmPrevisto ?? ''} />
          <Campo rotulo="Valor previsto" type="number" name="valorPrevisto" min={0} max={999999999999.99} step="0.01" defaultValue={m?.valorPrevisto ?? ''} />
          <Campo rotulo="Comprovante" name="comprovante" maxLength={80} defaultValue={m?.comprovante ?? ''} />
          {iniciada && <Campo rotulo="Data de início" name="dataInicio" type="date" defaultValue={m?.dataInicio ?? hoje} max={hoje} required />}
          {concluida && <>
            <Campo rotulo="Data de conclusão" name="dataConclusao" type="date" defaultValue={hoje} max={hoje} required />
            <Campo key={veiculo} rotulo="Km realizado" name="kmRealizado" type="number" min={0} max={2147483647} defaultValue={v?.km ?? 0} required />
            <Campo rotulo="Peças" name="pecas" type="number" min={0} max={999999999999.99} step="0.01" value={pecas} onChange={(e) => setPecas(e.target.value)} />
            <Campo rotulo="Mão de obra" name="maoObra" type="number" min={0} max={999999999999.99} step="0.01" value={maoObra} onChange={(e) => setMaoObra(e.target.value)} />
            <Campo rotulo="Outras despesas" name="outros" type="number" min={0} max={999999999999.99} step="0.01" value={outros} onChange={(e) => setOutros(e.target.value)} />
            <div className="self-center"><p className="text-sm text-texto-suave">{t('Custo realizado')}</p><output className="text-lg font-semibold">{moeda(Number(pecas) + Number(maoObra) + Number(outros))}</output></div>
          </>}
        </div>
        {situacao === 'PROGRAMADA' && <p className="text-sm text-texto-suave">{t('Informe pelo menos uma data ou quilometragem prevista.')}</p>}
        {concluida && <p className="text-sm text-texto-suave">{t('A conclusão atualiza o hodômetro se o km realizado for maior. Após concluir, use cancelamento para corrigir erros.')}</p>}
        <AreaTexto rotulo="Observações" name="observacoes" defaultValue={m?.observacoes ?? ''} maxLength={500} />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando}>Salvar</Botao>
        </div>
      </form>
    </Modal>
  )
}

function Detalhe({ item: { manutencao: m, prazo }, fechar, atualizar }: { item: ItemManutencao; fechar: () => void; atualizar: () => void }) {
  const { t, idioma } = useIdioma()
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  const moeda = (n: number | null) => n === null ? '—' : new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(n)
  async function cancelar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando || !motivo.trim()) return
    setSalvando(true)
    try {
      await cancelarManutencao(m.id, motivo, m.revisao)
      toast.success(t('Manutenção cancelada.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo="Ver manutenção" largura="grande">
      <div className="space-y-4">
        <div className="flex items-center gap-2"><Etiqueta tom={situacaoTom(m.situacao)}>{SITUACOES[m.situacao]}</Etiqueta>
          {abertas(m.situacao) && <Etiqueta tom={prazoTom(prazo)}>{PRAZOS[prazo]}</Etiqueta>}</div>
        <dl className="grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
          {[
            ['Veículo', m.numeroFrota + ' · ' + m.placa], ['Serviço', m.servico], ['Tipo', t(TIPOS[m.tipo])], ['Oficina', m.oficina ?? '—'],
            ['Data prevista', data(m.dataPrevista)], ['Km previsto', m.kmPrevisto ?? '—'], ['Km atual', m.kmAtual],
            ['Data de início', data(m.dataInicio)], ['Data de conclusão', data(m.dataConclusao)], ['Km realizado', m.kmRealizado ?? '—'],
            ['Valor previsto', moeda(m.valorPrevisto)], ['Comprovante', m.comprovante ?? '—'], ['Peças', moeda(m.dataConclusao ? m.pecas : null)],
            ['Mão de obra', moeda(m.dataConclusao ? m.maoObra : null)], ['Outras despesas', moeda(m.dataConclusao ? m.outros : null)],
            ['Custo realizado', moeda(m.dataConclusao ? m.total : null)], ['Observações', m.observacoes ?? '—'],
          ].map(([nome, valor]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(String(nome))}</dt><dd>{valor}</dd></div>)}
        </dl>
        {m.situacao === 'CANCELADA' ? <p className="text-sm">{t('Motivo do cancelamento')}: {m.motivoCancelamento}</p> :
          <form className="space-y-3 border-t border-borda pt-4" onSubmit={cancelar}>
            <AreaTexto rotulo="Motivo do cancelamento" value={motivo} required maxLength={250} onChange={(e) => setMotivo(e.target.value)} />
            <p className="text-sm text-texto-suave">{t('O cancelamento preserva o histórico e exclui o custo dos indicadores, sem reduzir o hodômetro.')}</p>
            <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Cancelar manutenção</Botao>
          </form>}
      </div>
    </Modal>
  )
}

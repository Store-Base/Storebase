import { CalendarClock, CheckCircle2, Eye, FileText, Pencil, Plus, RefreshCw } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, CaixaMarcar, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { arquivarDocumentoVeiculo, opcoesDocumentosVeiculo, painelDocumentosVeiculo, salvarDocumentoVeiculo } from '../services/documentosVeiculo'
import type { DocumentoVeiculo, ItemDocumentoVeiculo, PagamentoDocumentoVeiculo, PrazoDocumentoVeiculo, SituacaoDocumentoVeiculo,
  TipoDocumentoVeiculo, VeiculoDocumento } from '../types/documentoVeiculo'
import { dataIso } from '../utils/datas'
import { formatarData } from '../utils/formatadores'

const TIPOS: Record<TipoDocumentoVeiculo, string> = {
  CRLV: 'CRLV', LICENCIAMENTO: 'Licenciamento', CRONOTACOGRAFO: 'Cronotacógrafo', EXTINTOR: 'Extintor', SEGURO: 'Seguro', OUTRO: 'Outro',
}
const SITUACOES: Record<SituacaoDocumentoVeiculo, string> = { PENDENTE: 'Pendente', REGISTRADO: 'Registrado', NAO_APLICAVEL: 'Não se aplica' }
const PAGAMENTOS: Record<PagamentoDocumentoVeiculo, string> = {
  NAO_INFORMADO: 'Não informado', PENDENTE: 'Pendente', PAGO: 'Pago', NAO_APLICAVEL: 'Não se aplica',
}
const PRAZOS: Record<PrazoDocumentoVeiculo, string> = {
  VENCIDO: 'Vencido', VENCE_HOJE: 'Vence hoje', A_VENCER: 'A vencer', EM_DIA: 'Em dia', SEM_DATA: 'Sem data',
  NAO_APLICAVEL: 'Não se aplica', ARQUIVADO: 'Arquivado',
}
const opcoes = (mapa: Record<string, string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const data = (d: string | null) => d ? formatarData(d) : '—'
const rotuloVeiculo = (v: VeiculoDocumento) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo
const tomPrazo = (p: PrazoDocumentoVeiculo) => p === 'VENCIDO' || p === 'VENCE_HOJE' ? 'erro' : p === 'A_VENCER' ? 'aviso' : p === 'EM_DIA' ? 'sucesso' : 'neutro'
const nomeDocumento = (d: DocumentoVeiculo) => d.tipo === 'OUTRO' ? d.nome : TIPOS[d.tipo]

type Form = { modo: 'novo' } | { modo: 'editar' | 'renovar'; documento: DocumentoVeiculo }

export default function VencimentosFrota() {
  const { t, idioma } = useIdioma()
  const { dados: veiculos, carregando, falhou, recarregar: atualizarVeiculos } = useConsulta(opcoesDocumentosVeiculo)
  const [veiculo, setVeiculo] = useState('')
  const [dias, setDias] = useState('30')
  const [historico, setHistorico] = useState(false)
  const [busca, setBusca] = useState('')
  const [tipo, setTipo] = useState('')
  const [prazo, setPrazo] = useState('')
  const [pagamento, setPagamento] = useState('')
  const [form, setForm] = useState<Form | null>(null)
  const [detalhe, setDetalhe] = useState<ItemDocumentoVeiculo | null>(null)
  const consultar = useCallback(() => painelDocumentosVeiculo(veiculo, dias, historico), [veiculo, dias, historico])
  const painel = useConsulta(consultar)
  const termo = busca.trim().toLocaleLowerCase()
  const r = painel.dados?.resumo
  const numero = (n: number) => new Intl.NumberFormat(idioma).format(n)
  const linhas = (painel.dados?.registros ?? []).filter(({ documento: d, prazo: p }) =>
    (!tipo || tipo === d.tipo) && (!prazo || prazo === p) && (!pagamento || pagamento === d.pagamento) &&
    [d.nome, d.placa, d.numeroFrota, d.referencia].some((v) => v?.toLocaleLowerCase().includes(termo)),
  )
  function atualizar() { painel.recarregar(); atualizarVeiculos() }

  const colunas: Coluna<ItemDocumentoVeiculo>[] = [
    { titulo: 'Veículo', celula: ({ documento: d }) => <>{d.numeroFrota}<div className="text-xs text-texto-suave">{d.placa}{!d.veiculoAtivo && ' · ' + t('Inativo')}</div></> },
    { titulo: 'Documento', celula: ({ documento: d }) => <>{d.tipo === 'OUTRO' ? d.nome : t(nomeDocumento(d))}
      <div className="text-xs text-texto-suave">{d.referencia ?? '—'}</div></> },
    { titulo: 'Vencimento', celula: ({ documento: d }) => data(d.vencimento) },
    { titulo: 'Dias restantes', celula: ({ diasRestantes: n }) => n === null ? '—' : numero(n), numerica: true },
    { titulo: 'Prazo', celula: ({ prazo: p }) => <Etiqueta tom={tomPrazo(p)}>{PRAZOS[p]}</Etiqueta> },
    { titulo: 'Registro', celula: ({ documento: d }) => <Etiqueta tom={d.situacao === 'PENDENTE' ? 'aviso' : 'neutro'}>{SITUACOES[d.situacao]}</Etiqueta> },
    { titulo: 'Pagamento', celula: ({ documento: d }) => <Etiqueta tom={d.pagamento === 'PENDENTE' ? 'aviso' : d.pagamento === 'PAGO' ? 'sucesso' : 'neutro'}>{PAGAMENTOS[d.pagamento]}</Etiqueta> },
    { titulo: 'Ações', celula: (item) => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver documento')} alvo={nomeDocumento(item.documento)} onClick={() => setDetalhe(item)} />
      {!item.documento.arquivadoEm && <>
        <BotaoIcone icone={Pencil} dica={t('Editar documento')} alvo={nomeDocumento(item.documento)} onClick={() => setForm({ modo: 'editar', documento: item.documento })} />
        <BotaoIcone icone={RefreshCw} dica={t('Renovar documento')} alvo={nomeDocumento(item.documento)} disabled={!item.documento.veiculoAtivo}
          onClick={() => setForm({ modo: 'renovar', documento: item.documento })} />
      </>}
    </div> },
  ]
  if (carregando) return <Carregando />
  if (falhou || !veiculos) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={atualizarVeiculos}>Tentar novamente</Botao>} /></Cartao>
  if (!veiculos.length) return <Cartao><Vazio icone={FileText} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para registrar documentos." /></Cartao>
  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-64">
            <Selecao rotulo="Veículo" value={veiculo} textoVazio="Todos" onChange={(e) => setVeiculo(e.target.value)}
              opcoes={veiculos.map((v) => ({ valor: String(v.id), texto: rotuloVeiculo(v) + (v.ativo ? '' : ' (' + t('Inativo') + ')') }))} />
          </div>
          <Selecao rotulo="Antecedência do destaque" value={dias} onChange={(e) => setDias(e.target.value)}
            opcoes={[7, 15, 30, 60, 90].map((n) => ({ valor: String(n), texto: n + ' ' + t('dias') }))} />
          <div className="pb-2">
            <CaixaMarcar rotulo="Exibir arquivados" checked={historico} onChange={(e) => { setHistorico(e.target.checked); if (!e.target.checked && prazo === 'ARQUIVADO') setPrazo('') }} />
          </div>
        </div>
        <p className="mt-2 text-sm text-texto-suave">{t('As datas e situações são informadas pela empresa. O sistema não confirma a regularidade oficial dos documentos.')}</p>
      </Cartao>
      {r && <>
        <Indicadores itens={[
          { nome: 'Documentos atuais', valor: numero(r.atuais), icone: FileText },
          { nome: 'Vencidos', valor: numero(r.vencidos), tom: r.vencidos ? 'erro' : 'neutro' },
          { nome: 'Vencem hoje', valor: numero(r.vencemHoje), tom: r.vencemHoje ? 'erro' : 'neutro' },
          { nome: 'A vencer', valor: numero(r.aVencer), detalhe: t('Até') + ' ' + dias + ' ' + t('dias'), icone: CalendarClock, tom: r.aVencer ? 'aviso' : 'neutro' },
          { nome: 'Em dia', valor: numero(r.emDia), icone: CheckCircle2 },
        ]} />
        <Cartao>
          <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {[['Sem data', r.semData], ['Registros pendentes', r.registroPendente], ['Pagamentos pendentes', r.pagamentoPendente], ['Não se aplica', r.naoAplicaveis]].map(([nome, valor]) =>
              <div key={nome} className="min-w-0 text-sm"><dt className="text-texto-suave">{t(String(nome))}</dt><dd className="font-semibold">{numero(Number(valor))}</dd></div>)}
          </dl>
        </Cartao>
      </>}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-44">
            <Campo rotulo="Buscar documento" type="search" placeholder={t('Documento, placa ou referência')} value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          <Selecao rotulo="Tipo" textoVazio="Todos" value={tipo} onChange={(e) => setTipo(e.target.value)} opcoes={opcoes(TIPOS)} />
          <Selecao rotulo="Prazo" textoVazio="Todos" value={prazo} onChange={(e) => setPrazo(e.target.value)} opcoes={opcoes(PRAZOS).filter((p) => historico || p.valor !== 'ARQUIVADO')} />
          <Selecao rotulo="Pagamento" textoVazio="Todos" value={pagamento} onChange={(e) => setPagamento(e.target.value)} opcoes={opcoes(PAGAMENTOS)} />
          <Botao disabled={!veiculos.some((v) => v.ativo)} onClick={() => setForm({ modo: 'novo' })}><Plus aria-hidden className="size-4" /> Novo documento</Botao>
        </div>
        <TabelaPaginada ajustavel legenda="Documentos veiculares" linhas={linhas} colunas={colunas} chave={(a) => a.documento.id}
          carregando={painel.carregando} vazio={<Vazio icone={FileText} titulo={painel.falhou ? 'Falha ao carregar documentos' : 'Nenhum documento encontrado'}
            acao={painel.falhou ? <Botao onClick={painel.recarregar}>Tentar novamente</Botao> : busca || tipo || prazo || pagamento
              ? <Botao variante="secundario" onClick={() => { setBusca(''); setTipo(''); setPrazo(''); setPagamento('') }}>Limpar filtros</Botao> : undefined} />} />
        <p className="mt-3 text-sm text-texto-suave">{t('Os indicadores incluem documentos atuais dos veículos selecionados, inclusive inativos. Arquivados e renovados anteriores ficam no histórico. Em dia indica somente o prazo cadastrado.')}</p>
      </Cartao>
      {form && <Formulario form={form} veiculos={veiculos} sugestao={veiculo} fechar={() => setForm(null)} atualizar={atualizar} />}
      {detalhe && <Detalhe item={detalhe} fechar={() => setDetalhe(null)} atualizar={atualizar} />}
    </div>
  )
}

function Formulario({ form, veiculos, sugestao, fechar, atualizar }: {
  form: Form; veiculos: VeiculoDocumento[]; sugestao: string; fechar: () => void; atualizar: () => void
}) {
  const { t } = useIdioma()
  const d = form.modo === 'novo' ? null : form.documento
  const renovando = form.modo === 'renovar'
  const anterior = renovando ? null : d
  const [hoje] = useState(() => dataIso(new Date()))
  const [veiculo, setVeiculo] = useState(String(d?.veiculoId ?? (veiculos.find((v) => v.ativo && String(v.id) === sugestao)?.id ?? veiculos.find((v) => v.ativo)?.id ?? '')))
  const [tipo, setTipo] = useState<TipoDocumentoVeiculo>(d?.tipo ?? 'CRLV')
  const [situacao, setSituacao] = useState<SituacaoDocumentoVeiculo>(anterior?.situacao ?? 'PENDENTE')
  const [salvando, setSalvando] = useState(false)
  const aplicavel = situacao !== 'NAO_APLICAVEL'

  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    const ler = (campo: string) => String(f.get(campo) ?? '').trim()
    const opcional = (campo: string) => ler(campo) || null
    setSalvando(true)
    try {
      await salvarDocumentoVeiculo({
        veiculoId: Number(veiculo), tipo, nome: tipo === 'OUTRO' ? (renovando ? d?.nome ?? null : opcional('nome')) : null,
        situacao, pagamento: aplicavel ? ler('pagamento') as PagamentoDocumentoVeiculo : 'NAO_APLICAVEL',
        referencia: aplicavel ? opcional('referencia') : null,
        emissao: aplicavel ? opcional('emissao') : null, vencimento: aplicavel ? opcional('vencimento') : null,
        link: aplicavel ? opcional('link') : null, observacoes: opcional('observacoes'), revisao: d?.revisao,
      }, d?.id, renovando)
      toast.success(t(renovando ? 'Documento renovado.' : 'Documento salvo.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo={renovando ? 'Renovar documento' : d ? 'Editar documento' : 'Novo documento'} largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        <Selecao rotulo="Veículo" value={veiculo} disabled={!!d} required onChange={(e) => setVeiculo(e.target.value)}
          opcoes={veiculos.filter((v) => v.ativo || v.id === d?.veiculoId).map((v) => ({ valor: String(v.id), texto: rotuloVeiculo(v) }))} />
        <div className="grid gap-3 sm:grid-cols-2">
          <Selecao rotulo="Tipo" name="tipo" value={tipo} disabled={renovando} onChange={(e) => setTipo(e.target.value as TipoDocumentoVeiculo)} opcoes={opcoes(TIPOS)} />
          {tipo === 'OUTRO' && <Campo rotulo="Nome do documento" name="nome" defaultValue={d?.tipo === 'OUTRO' ? d.nome : ''} disabled={renovando} required maxLength={100} />}
          <Selecao rotulo="Situação do registro" name="situacao" value={situacao} onChange={(e) => setSituacao(e.target.value as SituacaoDocumentoVeiculo)}
            opcoes={opcoes(SITUACOES).filter((s) => !renovando || s.valor !== 'NAO_APLICAVEL')} />
          {aplicavel && <>
            <Selecao rotulo="Pagamento" name="pagamento" defaultValue={anterior?.pagamento ?? 'NAO_INFORMADO'} opcoes={opcoes(PAGAMENTOS)} />
            <Campo rotulo="Referência" name="referencia" defaultValue={anterior?.referencia ?? ''} maxLength={100} />
            <Campo rotulo="Data de emissão" type="date" name="emissao" defaultValue={anterior?.emissao ?? ''} max={hoje} />
            <Campo rotulo="Vencimento" type="date" name="vencimento" defaultValue={anterior?.vencimento ?? ''} required={renovando} />
            <div className="sm:col-span-2"><Campo rotulo="Link do documento" type="url" name="link" placeholder="https://" maxLength={1000}
              defaultValue={anterior?.link ?? ''} dica="Use um endereço HTTPS do arquivo. O sistema não armazena o PDF." /></div>
          </>}
        </div>
        {renovando && <p className="text-sm text-texto-suave">{t('Vencimento anterior')}: {data(d?.vencimento ?? null)}. {t('Informe os dados do novo documento. O anterior será arquivado.')}</p>}
        <AreaTexto rotulo="Observações" name="observacoes" defaultValue={anterior?.observacoes ?? ''} maxLength={500} />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando}>{renovando ? 'Renovar' : 'Salvar'}</Botao>
        </div>
      </form>
    </Modal>
  )
}

function Detalhe({ item: { documento: d, prazo, diasRestantes }, fechar, atualizar }: {
  item: ItemDocumentoVeiculo; fechar: () => void; atualizar: () => void
}) {
  const { t, idioma } = useIdioma()
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function arquivar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando || !motivo.trim()) return
    setSalvando(true)
    try {
      await arquivarDocumentoVeiculo(d.id, motivo, d.revisao)
      toast.success(t('Documento arquivado.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo="Ver documento">
      <div className="space-y-4">
        <Etiqueta tom={tomPrazo(prazo)}>{PRAZOS[prazo]}</Etiqueta>
        <dl className="grid grid-cols-2 gap-3 text-sm">
          {[
            ['Veículo', d.numeroFrota + ' · ' + d.placa], ['Documento', d.tipo === 'OUTRO' ? d.nome : t(nomeDocumento(d))],
            ['Registro', t(SITUACOES[d.situacao])], ['Pagamento', t(PAGAMENTOS[d.pagamento])],
            ['Referência', d.referencia ?? '—'], ['Data de emissão', data(d.emissao)], ['Vencimento', data(d.vencimento)],
            ['Dias restantes', diasRestantes === null ? '—' : new Intl.NumberFormat(idioma).format(diasRestantes)],
            ['Observações', d.observacoes ?? '—'], ['Renovação do documento', d.renovadoDe === null ? '—' : '#' + d.renovadoDe],
          ].map(([nome, valor]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(nome)}</dt><dd>{valor}</dd></div>)}
        </dl>
        {d.link && <p className="text-sm"><a href={d.link} target="_blank" rel="noopener noreferrer" className="font-medium text-primaria underline">{t('Abrir documento em nova aba')}</a></p>}
        {d.arquivadoEm ? <div className="text-sm"><p>{t('Arquivado em')}: {data(d.arquivadoEm.slice(0, 10))}</p><p>{t('Motivo do arquivamento')}: {d.motivoArquivamento}</p></div> :
          <form className="space-y-3 border-t border-borda pt-4" onSubmit={arquivar}>
            <AreaTexto rotulo="Motivo do arquivamento" value={motivo} required maxLength={250} onChange={(e) => setMotivo(e.target.value)} />
            <p className="text-sm text-texto-suave">{t('Arquivar remove o documento dos indicadores atuais, mas preserva o histórico.')}</p>
            <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Arquivar documento</Botao>
          </form>}
      </div>
    </Modal>
  )
}

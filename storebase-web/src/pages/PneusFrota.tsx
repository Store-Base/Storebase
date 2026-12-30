import { AlertTriangle, ArrowRightLeft, CircleDot, ClipboardCheck, Eye, Pencil, Plus, RefreshCw, Trash2, Truck, Warehouse } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { AreaTexto, Botao, BotaoIcone, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { descartarPneu, historicoPneu, inspecionarPneu, instalarPneu, opcoesPneus, painelPneus,
  retirarPneu, rodizioPneu, salvarPneu } from '../services/pneusFrota'
import type { AcaoPneu, AlertaPneu, CondicaoPneu, ItemPneu, PneuFrota, SituacaoPneu, VeiculoPneu } from '../types/pneuFrota'
import { formatarDataHora } from '../utils/formatadores'

const CONDICOES: Record<CondicaoPneu, string> = { BOM: 'Bom', ATENCAO: 'Atenção', SUBSTITUIR: 'Substituir' }
const SITUACOES: Record<SituacaoPneu, string> = { ESTOQUE: 'Em estoque', INSTALADO: 'Instalado', DESCARTADO: 'Descartado' }
const ALERTAS: Record<AlertaPneu, string> = { NORMAL: 'Sem alerta cadastrado', ATENCAO: 'Atenção', SUBSTITUIR: 'Substituir', ENCERRADO: 'Encerrado' }
const ACOES: Record<AcaoPneu, string> = {
  CADASTRO: 'Cadastro', EDICAO: 'Edição', INSPECAO: 'Inspeção', INSTALACAO: 'Instalação', RETIRADA: 'Retirada', RODIZIO: 'Rodízio', DESCARTE: 'Descarte',
}
const opcoes = (mapa: Record<string,string>) => Object.entries(mapa).map(([valor, texto]) => ({ valor, texto }))
const situacaoTom = (s: SituacaoPneu) => s === 'INSTALADO' ? 'info' : 'neutro'
const alertaTom = (a: AlertaPneu) => a === 'SUBSTITUIR' ? 'erro' : a === 'ATENCAO' ? 'aviso' : 'neutro'
const rotuloVeiculo = (v: VeiculoPneu) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo
const codigoPosicao = (s: string) => s.trim().toUpperCase()

type Dialogo = { tipo: 'cadastro' } | { tipo: 'edicao' | 'inspecao' | 'movimento' | 'historico'; item: ItemPneu }

export default function PneusFrota() {
  const { t, idioma } = useIdioma()
  const painel = useConsulta(painelPneus)
  const veiculos = useConsulta(opcoesPneus)
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [alerta, setAlerta] = useState('')
  const [veiculo, setVeiculo] = useState('')
  const [dialogo, setDialogo] = useState<Dialogo | null>(null)
  const numero = (n: number) => new Intl.NumberFormat(idioma).format(n)
  const mm = (n: number) => new Intl.NumberFormat(idioma, { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(n) + ' mm'
  const itens = painel.dados?.registros ?? []
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = itens.filter(({ pneu: p, alerta: a }) =>
    (!situacao || p.situacao === situacao) && (!alerta || a === alerta) &&
    (!veiculo || p.veiculoId === Number(veiculo)) &&
    [p.codigo, p.marca, p.medida, p.numeroFrota, p.placa, p.posicao].some(v => v?.toLocaleLowerCase().includes(termo)))
  const colunas: Coluna<ItemPneu>[] = [
    { titulo: 'Pneu', celula: ({ pneu: p }) => <><span className="font-semibold">{p.codigo}</span><div className="text-xs text-texto-suave">{p.marca} · {p.medida}</div></> },
    { titulo: 'Instalação', celula: ({ pneu: p }) => p.veiculoId === null ? '—' : <>{p.numeroFrota} · {p.placa}<div className="text-xs text-texto-suave">{p.posicao}{!p.veiculoAtivo && ' · ' + t('Veículo inativo')}</div></> },
    { titulo: 'Rodagem estimada', celula: ({ pneu: p }) => numero(p.kmTotal) + ' km', numerica: true },
    { titulo: 'Sulco', celula: ({ pneu: p }) => <>{mm(p.sulcoMm)}<div className="text-xs text-texto-suave">{t('Limite')}: {mm(p.limiteSulcoMm)}</div></> },
    { titulo: 'Situação', celula: ({ pneu: p, alerta: a }) => <div className="flex flex-col items-start gap-1">
      <Etiqueta tom={situacaoTom(p.situacao)}>{SITUACOES[p.situacao]}</Etiqueta>
      {p.situacao !== 'DESCARTADO' && <Etiqueta tom={alertaTom(a)}>{ALERTAS[a]}</Etiqueta>}
    </div> },
    { titulo: 'Ações', celula: item => <div className="flex flex-wrap gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver histórico')} alvo={item.pneu.codigo} onClick={() => setDialogo({ tipo:'historico', item })} />
      {item.pneu.situacao !== 'DESCARTADO' && <>
        <BotaoIcone icone={Pencil} dica={t('Editar pneu')} alvo={item.pneu.codigo} onClick={() => setDialogo({tipo:'edicao',item})} />
        <BotaoIcone icone={ClipboardCheck} dica={t('Inspecionar pneu')} alvo={item.pneu.codigo} onClick={() => setDialogo({tipo:'inspecao',item})} />
        <BotaoIcone icone={ArrowRightLeft} dica={t('Movimentar pneu')} alvo={item.pneu.codigo} onClick={() => setDialogo({tipo:'movimento',item})} />
      </>}
    </div> },
  ]
  const recarregar = () => { painel.recarregar(); veiculos.recarregar() }
  const fechar = () => setDialogo(null)
  const concluir = () => { fechar(); recarregar() }
  if (painel.carregando || veiculos.carregando) return <Carregando />
  if (painel.falhou || !painel.dados || veiculos.falhou || !veiculos.dados) return <Cartao><Vazio titulo="Falha ao carregar pneus" acao={<Botao onClick={recarregar}>Tentar novamente</Botao>} /></Cartao>
  const r = painel.dados.resumo
  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      <Indicadores itens={[
        { nome: 'Em estoque', valor: r.estoque, icone: Warehouse },
        { nome: 'Instalados', valor: r.instalados, icone: Truck },
        { nome: 'Atenção', valor: r.atencao, icone: AlertTriangle, tom: r.atencao ? 'aviso' : 'neutro' },
        { nome: 'Substituir', valor: r.substituir, icone: AlertTriangle, tom: r.substituir ? 'erro' : 'neutro' },
        { nome: 'Descartados', valor: r.descartados, icone: Trash2 },
      ]} />
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52"><Campo rotulo="Buscar pneu" type="search" placeholder={t('Identificação, marca, medida ou placa')} value={busca} onChange={e => setBusca(e.target.value)} /></div>
          <Selecao rotulo="Situação" textoVazio="Todas" value={situacao} onChange={e => setSituacao(e.target.value)} opcoes={opcoes(SITUACOES)} />
          <Selecao rotulo="Alerta" textoVazio="Todos" value={alerta} onChange={e => setAlerta(e.target.value)} opcoes={opcoes(ALERTAS)} />
          <Selecao rotulo="Veículo" textoVazio="Todos" value={veiculo} onChange={e => setVeiculo(e.target.value)} opcoes={veiculos.dados.map(v => ({ valor:String(v.id), texto:v.numeroFrota+' · '+v.placa }))} />
          <Botao variante="secundario" onClick={recarregar}><RefreshCw className="size-4" aria-hidden/>Atualizar</Botao>
          <Botao onClick={() => setDialogo({tipo:'cadastro'})}><Plus className="size-4" aria-hidden/>Novo pneu</Botao>
        </div>
        <TabelaPaginada legenda="Pneus da frota" colunas={colunas} linhas={linhas} chave={p => p.pneu.id} vazio={<Vazio icone={CircleDot} titulo={t('Nenhum pneu encontrado')} />} />
        <p className="mt-3 text-sm text-texto-suave">{t('A rodagem usa o hodômetro registrado e exclui posições ESTEPE ou ESTEPE-*. Alertas são operacionais, não comprovam condições seguras de circulação.')}</p>
      </Cartao>
      {dialogo?.tipo === 'cadastro' && <Cadastro fechar={fechar} concluir={concluir} />}
      {dialogo?.tipo === 'edicao' && <Cadastro pneu={dialogo.item.pneu} fechar={fechar} concluir={concluir} />}
      {dialogo?.tipo === 'inspecao' && <Inspecao pneu={dialogo.item.pneu} fechar={fechar} concluir={concluir} />}
      {dialogo?.tipo === 'movimento' && <Movimento pneu={dialogo.item.pneu} pneus={itens} veiculos={veiculos.dados} fechar={fechar} concluir={concluir} />}
      {dialogo?.tipo === 'historico' && <Historico item={dialogo.item} fechar={fechar} />}
    </div>
  )
}

interface ModalBase { fechar: () => void; concluir: () => void }
function Cadastro({ pneu, fechar, concluir }: ModalBase & { pneu?: PneuFrota }) {
  const { t } = useIdioma()
  const [salvando,setSalvando] = useState(false)
  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando) return
    const f = new FormData(e.currentTarget)
    const ler = (chave:string) => String(f.get(chave) ?? '').trim()
    setSalvando(true)
    try {
      await salvarPneu({ codigo:ler('codigo'), marca:ler('marca'), medida:ler('medida'),
        limiteSulcoMm:Number(ler('limite')), observacoes:ler('observacoes') || null,
        ...(pneu ? { revisao:pneu.revisao } : { sulcoMm:Number(ler('sulco')), condicao:ler('condicao') as CondicaoPneu, kmInicial:Number(ler('km')) }) }, pneu?.id)
      toast.success(t('Pneu salvo.'))
      concluir()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={pneu ? 'Editar pneu' : 'Novo pneu'} aoFechar={fechar} largura="grande">
    <form onSubmit={salvar} className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2">
        <Campo rotulo="Identificação do pneu" name="codigo" maxLength={30} required defaultValue={pneu?.codigo ?? ''} />
        <Campo rotulo="Marca" name="marca" maxLength={80} required defaultValue={pneu?.marca ?? ''} />
        <Campo rotulo="Medida" name="medida" maxLength={40} required defaultValue={pneu?.medida ?? ''} placeholder="295/80 R22.5" />
        <Campo rotulo="Limite de atenção do sulco (mm)" name="limite" type="number" step="0.1" min={0} max={99.9} required defaultValue={pneu?.limiteSulcoMm ?? 3} />
        {!pneu && <>
          <Campo rotulo="Sulco medido (mm)" name="sulco" type="number" step="0.1" min={0} max={99.9} required />
          <Selecao rotulo="Condição" name="condicao" required defaultValue="BOM" opcoes={opcoes(CONDICOES)} />
          <Campo rotulo="Rodagem anterior conhecida (km)" name="km" type="number" step="1" min={0} max={2147483647} required defaultValue={0} />
        </>}
      </div>
      <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} defaultValue={pneu?.observacoes ?? ''} />
      <p className="text-sm text-texto-suave">{pneu ? t('Registre uma inspeção para alterar o sulco medido e a condição. A rodagem inicial não pode ser editada.') : t('Use uma identificação única. Informe o limite interno de atenção adotado pela empresa; não é um limite legal de circulação.')}</p>
      <div className="flex justify-end gap-2"><Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao><Botao type="submit" carregando={salvando}>Salvar</Botao></div>
    </form>
  </Modal>
}

function Inspecao({ pneu:p, fechar, concluir }: ModalBase & { pneu:PneuFrota }) {
  const { t } = useIdioma()
  const [salvando,setSalvando] = useState(false)
  async function salvar(e:FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando) return
    const f = new FormData(e.currentTarget)
    setSalvando(true)
    try {
      await inspecionarPneu(p.id, { sulcoMm:Number(f.get('sulco')), condicao:String(f.get('condicao')) as CondicaoPneu,
        detalhe:String(f.get('detalhe') ?? '').trim() || null, revisao:p.revisao })
      toast.success(t('Inspeção registrada.')); concluir()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={t('Inspecionar pneu') + ' · ' + p.codigo} aoFechar={fechar}>
    <form className="space-y-4" onSubmit={salvar}>
      <div className="grid gap-3 sm:grid-cols-2">
        <Campo rotulo="Sulco medido (mm)" name="sulco" type="number" min={0} max={99.9} step="0.1" defaultValue={p.sulcoMm} required />
        <Selecao rotulo="Condição" name="condicao" defaultValue={p.condicao} required opcoes={opcoes(CONDICOES)} />
      </div>
      <AreaTexto rotulo="Observações da inspeção" name="detalhe" maxLength={500} />
      <p className="text-sm text-texto-suave">{t('O registro mantém o histórico de medições e usa o hodômetro cadastrado. A marcação Substituir impede nova instalação até uma inspeção atualizar a condição.')}</p>
      <div className="flex justify-end gap-2"><Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao><Botao type="submit" carregando={salvando}>Registrar inspeção</Botao></div>
    </form>
  </Modal>
}

type MovimentoTipo = 'instalar' | 'retirar' | 'rodizio' | 'descartar'
function Movimento({ pneu:p, pneus, veiculos, fechar, concluir }: ModalBase & { pneu:PneuFrota; pneus:ItemPneu[]; veiculos:VeiculoPneu[] }) {
  const { t, idioma } = useIdioma()
  const instalado = p.situacao === 'INSTALADO'
  const [tipo,setTipo] = useState<MovimentoTipo>(instalado ? 'retirar' : 'instalar')
  const [veiculo,setVeiculo] = useState(instalado ? String(p.veiculoId) : '')
  const [posicao,setPosicao] = useState('')
  const [confirmado,setConfirmado] = useState(false)
  const [salvando,setSalvando] = useState(false)
  const v = veiculos.find(v => v.id === Number(veiculo))
  const usaPosicao = tipo === 'instalar' || tipo === 'rodizio'
  const destino = codigoPosicao(posicao)
  const ocupado = usaPosicao ? pneus.find(({pneu}) => pneu.id !== p.id && pneu.veiculoId === Number(veiculo) && pneu.posicao === destino)?.pneu : undefined
  const bloqueado = usaPosicao && (!v || !v.ativo || v.emViagem || !/^[A-Z0-9]+(-[A-Z0-9]+)*$/.test(destino) ||
    (tipo === 'instalar' && (ocupado || p.condicao === 'SUBSTITUIR')) ||
    (tipo === 'rodizio' && (destino === p.posicao || (ocupado && !confirmado)))) ||
    (tipo === 'retirar' && !!v?.emViagem)
  const numero = (n:number) => new Intl.NumberFormat(idioma).format(n)
  async function salvar(e:FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando || bloqueado) return
    const f = new FormData(e.currentTarget)
    const detalhe = String(f.get('detalhe') ?? '').trim()
    setSalvando(true)
    try {
      if (tipo === 'instalar') await instalarPneu(p.id, {veiculoId:Number(veiculo),posicao:destino,detalhe:detalhe || null,revisao:p.revisao})
      else if (tipo === 'retirar') await retirarPneu(p.id, detalhe || null, p.revisao)
      else if (tipo === 'rodizio') await rodizioPneu(p.id, {posicao:destino,outroPneuId:ocupado?.id ?? null,revisaoOutro:ocupado?.revisao ?? null,detalhe:detalhe || null,revisao:p.revisao})
      else await descartarPneu(p.id, detalhe, p.revisao)
      toast.success(t('Movimentação registrada.')); concluir()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return <Modal aberto titulo={t('Movimentar pneu') + ' · ' + p.codigo} aoFechar={fechar}>
    <form onSubmit={salvar} className="space-y-4">
      <Selecao rotulo="Operação" value={tipo} onChange={e=>{setTipo(e.target.value as MovimentoTipo);setPosicao('');setConfirmado(false)}}
        opcoes={instalado ? [{valor:'retirar',texto:'Retirar para estoque'},{valor:'rodizio',texto:'Rodízio'}] : [{valor:'instalar',texto:'Instalar'},{valor:'descartar',texto:'Descartar definitivamente'}]}/>
      {tipo === 'instalar' && <Selecao rotulo="Veículo" required textoVazio="Escolha um veículo" value={veiculo} onChange={e=>{setVeiculo(e.target.value);setConfirmado(false)}}
        opcoes={veiculos.filter(v=>v.ativo && !v.emViagem).map(v=>({valor:String(v.id),texto:rotuloVeiculo(v)}))}/>}
      {instalado && <p className="text-sm">{t('Instalado em')}: <strong>{p.numeroFrota} · {p.placa} · {p.posicao}</strong></p>}
      {v && tipo !== 'descartar' && <p className="text-sm text-texto-suave">{t('Hodômetro cadastrado')}: {numero(v.km)} km {v.emViagem ? ' · '+t('Em viagem') : ''}</p>}
      {usaPosicao && <Campo rotulo="Código de posição" required maxLength={30} placeholder="E1-ESQ ou ESTEPE-1" value={posicao} onChange={e=>{setPosicao(e.target.value);setConfirmado(false)}}
        dica="Use ESTEPE ou ESTEPE-1 para não somar rodagem; os outros códigos são tratados como posições rodantes. O sistema confere ocupação exata." />}
      {ocupado && <Cartao className="text-sm">
        <p className="font-medium">{t('Posição ocupada')}: {ocupado.codigo}</p>
        {tipo === 'rodizio' ? <label className="mt-2 flex items-start gap-2"><input type="checkbox" className="mt-1" checked={confirmado} onChange={e=>setConfirmado(e.target.checked)} />{t('Confirmo a troca de posição entre os dois pneus no mesmo veículo.')}</label>
          : <p className="mt-1 text-texto-suave">{t('Escolha uma posição livre.')}</p>}
      </Cartao>}
      {tipo === 'instalar' && p.condicao === 'SUBSTITUIR' && <p role="alert" className="text-sm text-erro-texto">{t('Pneu marcado para substituição. Registre a inspeção antes de instalar.')}</p>}
      {instalado && v?.emViagem && <p role="alert" className="text-sm text-erro-texto">{t('O veículo está em viagem; encerre a saída antes de movimentar pneus.')}</p>}
      {tipo === 'descartar' && <p className="text-sm text-erro-texto">{t('O descarte é definitivo e mantém o histórico. Não será possível instalar ou editar este pneu.')}</p>}
      <AreaTexto rotulo={tipo === 'descartar' ? 'Motivo do descarte' : 'Observações da movimentação'} name="detalhe" required={tipo==='descartar'} maxLength={tipo==='descartar' ? 250 : 500} key={tipo}/>
      <p className="text-sm text-texto-suave">{t('Movimentações não alteram a quilometragem do veículo. Retirada e rodízio consolidam a rodagem pelo hodômetro cadastrado.')}</p>
      <div className="flex justify-end gap-2"><Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao><Botao variante={tipo==='descartar' ? 'perigo' : 'primario'} type="submit" carregando={salvando} disabled={!!bloqueado}>{tipo==='descartar' ? 'Confirmar descarte' : 'Confirmar movimentação'}</Botao></div>
    </form>
  </Modal>
}

function Historico({ item:{pneu:p,alerta:a}, fechar }: { item:ItemPneu; fechar:()=>void }) {
  const { t,idioma } = useIdioma()
  const carregar = useCallback(()=>historicoPneu(p.id),[p.id])
  const h = useConsulta(carregar)
  const numero = (n:number) => new Intl.NumberFormat(idioma).format(n)
  return <Modal aberto titulo={t('Histórico do pneu')+' · '+p.codigo} aoFechar={fechar} largura="grande">
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2"><Etiqueta tom={situacaoTom(p.situacao)}>{SITUACOES[p.situacao]}</Etiqueta><Etiqueta tom={alertaTom(a)}>{ALERTAS[a]}</Etiqueta><span className="text-sm text-texto-suave">{p.marca} · {p.medida} · {numero(p.kmTotal)} km</span></div>
      {p.descartadoEm && <p className="text-sm"><strong>{t('Descarte')}: </strong>{formatarDataHora(p.descartadoEm)} · {p.motivoDescarte}</p>}
      {p.observacoes && <p className="text-sm whitespace-pre-wrap">{p.observacoes}</p>}
      {h.carregando ? <Carregando/> : h.falhou ? <Vazio titulo="Falha ao carregar histórico" acao={<Botao onClick={h.recarregar}>Tentar novamente</Botao>}/> :
        <ol className="space-y-2">{(h.dados ?? []).map(ev=>
          <li key={ev.id} className="rounded-lg border border-borda p-3 text-sm">
            <div className="flex flex-wrap items-center justify-between gap-2"><strong>{t(ACOES[ev.acao])}</strong><span className="text-texto-suave">{formatarDataHora(ev.registradaEm)} · {ev.usuario ?? '—'}</span></div>
            <div className="mt-1">{ev.placa && <>{ev.placa} · </>}{ev.posicaoAnterior || ev.posicaoNova ? <>{ev.posicaoAnterior ?? '—'} → {ev.posicaoNova ?? '—'} · </> : null}{numero(ev.kmTotal)} km · {numero(ev.sulcoMm)} mm · {t(CONDICOES[ev.condicao])}</div>
            {ev.kmVeiculo !== null && <p className="mt-1 text-texto-suave">{t('Hodômetro registrado')}: {numero(ev.kmVeiculo)} km</p>}
            {ev.detalhe && <p className="mt-1 whitespace-pre-wrap">{ev.detalhe}</p>}
          </li>)}</ol>}
    </div>
  </Modal>
}

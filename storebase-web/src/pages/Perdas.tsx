import { Image as Imagem, PackageX, Undo2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { SenhaGerente } from '../components/autorizacao/SenhaGerente'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import {
  Abas,
  AreaTexto,
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  DatasPeriodo,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAutorizacoes } from '../hooks/useAutorizacoes'
import { useConsulta } from '../hooks/useConsulta'
import {
  analisarPerdas,
  atualizarMotivoPerda,
  buscarConfiguracaoPerdas,
  buscarFotoPerda,
  estornarPerda,
  incluirMotivoPerda,
  listarMotivosPerda,
  listarPerdas,
  registrarPerda,
  salvarConfiguracaoPerdas,
} from '../services/perdas'
import type { Periodo, Produto } from '../types'
import type { ConfiguracaoPerdas, MotivoPerda, Perda, TotalPerda } from '../types/perdas'
import { erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarDataHora, formatarMoeda } from '../utils/formatadores'
import { reduzirImagem } from '../utils/imagem'
import { formatarQuantidade, lerQuantidade, valorVezes } from '../utils/quantidade'

type Corte = 'porMotivo' | 'porProduto' | 'porFuncionario'

const CORTES: [Corte, string, string][] = [
  ['porMotivo', 'Por motivo', 'Motivo'],
  ['porProduto', 'Por produto', 'Produto'],
  ['porFuncionario', 'Por funcionário', 'Funcionário'],
]

export default function Perdas() {
  const [periodo, setPeriodo] = useState<Periodo>(() => ultimosDias(30))
  const [versao, setVersao] = useState(0)
  const [aba, setAba] = useState<Corte>('porMotivo')
  const erro = erroPeriodo(periodo)
  const motivos = useConsulta(listarMotivosPerda)
  const configuracao = useConsulta(buscarConfiguracaoPerdas)
  const consultar = useCallback(
    () => (erro ? Promise.resolve(null) : Promise.all([listarPerdas(periodo), analisarPerdas(periodo)])),
    // eslint-disable-next-line react-hooks/exhaustive-deps -- a versão refaz a consulta depois de gravar
    [periodo, erro, versao],
  )
  const { dados } = useConsulta(consultar)
  const recarregar = () => setVersao((atual) => atual + 1)

  return (
    <div className="flex flex-col gap-4">
      <NovaPerda
        motivos={(motivos.dados ?? []).filter((motivo) => motivo.ativo)}
        limite={configuracao.dados?.limiteSenha ?? null}
        aoRegistrar={recarregar}
      />
      <Cartao>
        <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        {erro && <p className="mt-2 text-sm text-erro-texto">{erro}</p>}
        <p className="mt-3 text-sm">
          Perdas no período: <strong className="tabular-nums">{formatarMoeda(dados?.[1].valor ?? 0)}</strong>
        </p>
      </Cartao>
      <Historico
        perdas={dados?.[0] ?? []}
        limite={configuracao.dados?.limiteSenha ?? null}
        aoEstornar={recarregar}
      />
      <Cartao>
        <h2 className="mb-2 text-lg font-semibold">Onde se perde mais</h2>
        <Abas
          rotulo="Agrupar as perdas"
          ativa={aba}
          aoMudar={setAba}
          abas={CORTES.map(([id, nome, coluna]) => ({
            id,
            titulo: nome,
            conteudo: <Totais titulo={coluna} linhas={dados?.[1][id] ?? []} />,
          }))}
        />
      </Cartao>
      <Ajustes motivos={motivos.dados ?? []} recarregarMotivos={motivos.recarregar} />
      {configuracao.dados && (
        <Regras key={JSON.stringify(configuracao.dados)} atual={configuracao.dados} aoSalvar={configuracao.recarregar} />
      )}
    </div>
  )
}

function Totais({ titulo, linhas }: { titulo: string; linhas: TotalPerda[] }) {
  const colunas: Coluna<TotalPerda>[] = [
    { titulo, celula: (l) => <span className="font-medium">{l.rotulo}</span> },
    { titulo: 'Registros', numerica: true, celula: (l) => l.registros },
    { titulo: 'Quantidade', numerica: true, celula: (l) => formatarQuantidade(l.quantidade) },
    { titulo: 'Custo', numerica: true, celula: (l) => formatarMoeda(l.valor) },
  ]
  return (
    <Tabela
      legenda={`Perdas por ${titulo.toLowerCase()}`}
      colunas={colunas}
      linhas={linhas}
      chave={(l) => l.rotulo}
      vazio={<Vazio icone={PackageX} titulo="Nenhuma perda no período" />}
    />
  )
}

function NovaPerda({
  motivos,
  limite,
  aoRegistrar,
}: {
  motivos: MotivoPerda[]
  limite: number | null
  aoRegistrar: () => void
}) {
  const { administrador } = useAutorizacoes()
  const [produto, setProduto] = useState<Produto>()
  const [quantidade, setQuantidade] = useState('1')
  const [motivoId, setMotivoId] = useState('')
  const [observacao, setObservacao] = useState('')
  const [foto, setFoto] = useState<string | null>(null)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const [pedindoSenha, setPedindoSenha] = useState(false)

  const lida = lerQuantidade(quantidade)
  const valor = produto && lida > 0 ? valorVezes(produto.custo, lida) : 0

  async function gravar(autorizacaoId?: number) {
    if (!produto) return
    setSalvando(true)
    try {
      await registrarPerda({
        produtoId: produto.id,
        quantidade: lida,
        motivoId: Number(motivoId),
        observacao: observacao.trim(),
        foto,
        autorizacaoId,
      })
      toast.success('Perda registrada. O estoque baixou.')
      setProduto(undefined)
      setQuantidade('1')
      setObservacao('')
      setFoto(null)
      setTentou(false)
      aoRegistrar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!produto || !(lida > 0) || !motivoId) return
    if (limite !== null && valor > limite && !administrador) setPedindoSenha(true)
    else void gravar()
  }

  async function escolherFoto(arquivo?: File) {
    if (!arquivo) return
    try {
      setFoto(await reduzirImagem(arquivo, 900, 500_000))
    } catch {
      toast.error('Não foi possível ler essa imagem.')
    }
  }

  return (
    <Cartao>
      <h2 className="mb-3 text-lg font-semibold">Registrar perda</h2>
      <div className="mb-3">
        <BuscaProduto
          rotulo="Produto"
          erro={tentou && !produto ? 'Escolha o produto.' : undefined}
          aoEscolher={setProduto}
        />
        {produto && (
          <p className="mt-2 text-sm">
            <strong>{produto.nome}</strong> · {formatarQuantidade(produto.quantidadeEstoque)} em estoque · custo{' '}
            {formatarMoeda(produto.custo)}
          </p>
        )}
      </div>
      <form onSubmit={enviar} noValidate className="grid gap-3 sm:grid-cols-2">
        <Campo
          rotulo="Quantidade"
          inputMode="decimal"
          required
          value={quantidade}
          erro={tentou && !(lida > 0) ? 'Informe uma quantidade maior que zero.' : undefined}
          onChange={(evento) => setQuantidade(evento.target.value)}
        />
        <Selecao
          rotulo="Motivo"
          required
          textoVazio="Escolha"
          opcoes={motivos.map((motivo) => ({ valor: String(motivo.id), texto: motivo.nome }))}
          value={motivoId}
          erro={tentou && !motivoId ? 'Escolha o motivo.' : undefined}
          onChange={(evento) => setMotivoId(evento.target.value)}
        />
        <AreaTexto
          rotulo="Observação"
          rows={2}
          maxLength={255}
          value={observacao}
          onChange={(evento) => setObservacao(evento.target.value)}
        />
        <div>
          <Campo
            key={foto ? 'com' : 'sem'}
            rotulo="Foto (opcional)"
            type="file"
            accept="image/png,image/jpeg"
            onChange={(evento) => void escolherFoto(evento.target.files?.[0])}
          />
          {foto && (
            <div className="mt-2 flex items-center gap-3">
              <img src={foto} alt="Foto da perda" className="h-16 rounded-md border border-borda" />
              <Botao variante="secundario" onClick={() => setFoto(null)}>
                Tirar foto
              </Botao>
            </div>
          )}
        </div>
        <div className="flex flex-wrap items-center gap-4 sm:col-span-2">
          <Botao type="submit" carregando={salvando}>
            Registrar perda
          </Botao>
          <span className="text-sm text-texto-suave">Custo desta perda: {formatarMoeda(valor)}</span>
        </div>
      </form>
      {pedindoSenha && produto && (
        <SenhaGerente
          pedido={{ acao: 'PERDA', itens: [{ produtoId: produto.id, quantidade: lida, descontoUnitario: 0 }] }}
          descricao={`Perda de ${formatarQuantidade(lida)} x ${produto.nome}, custo ${formatarMoeda(valor)}`}
          aoFechar={() => setPedindoSenha(false)}
          aoAutorizar={(autorizacao) => {
            setPedindoSenha(false)
            void gravar(autorizacao.id)
          }}
        />
      )}
    </Cartao>
  )
}

function Historico({
  perdas,
  limite,
  aoEstornar,
}: {
  perdas: Perda[]
  limite: number | null
  aoEstornar: () => void
}) {
  const [estornando, setEstornando] = useState<Perda>()
  const [foto, setFoto] = useState<string>()

  async function verFoto(id: number) {
    try {
      setFoto(await buscarFotoPerda(id))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  const colunas: Coluna<Perda>[] = [
    { titulo: 'Data', celula: (p) => formatarDataHora(p.data) },
    { titulo: 'Produto', celula: (p) => <span className="font-medium">{p.produto}</span> },
    { titulo: 'Qtd.', numerica: true, celula: (p) => formatarQuantidade(p.quantidade) },
    { titulo: 'Custo', numerica: true, celula: (p) => formatarMoeda(p.valor) },
    {
      titulo: 'Motivo',
      celula: (p) => (
        <>
          {p.motivo}
          {p.observacao && <span className="block text-texto-suave">{p.observacao}</span>}
        </>
      ),
    },
    {
      titulo: 'Quem',
      celula: (p) => (
        <>
          {p.usuario}
          {p.autorizador && <span className="block text-texto-suave">Autorizado por {p.autorizador}</span>}
        </>
      ),
    },
    {
      titulo: 'Situação',
      celula: (p) =>
        p.estornadaEm ? (
          <span title={`${p.estornadaPor}: ${p.motivoEstorno}`}>
            <Etiqueta tom="neutro">Estornada</Etiqueta>
          </span>
        ) : (
          <Etiqueta tom="aviso">Baixada</Etiqueta>
        ),
    },
    {
      titulo: 'Ações',
      celula: (p) => (
        <div className="relative flex gap-1">
          {p.temFoto && (
            <BotaoIcone icone={Imagem} dica="Ver a foto" alvo={p.produto} onClick={() => void verFoto(p.id)} />
          )}
          {!p.estornadaEm && (
            <BotaoIcone icone={Undo2} dica="Estornar" alvo={p.produto} onClick={() => setEstornando(p)} />
          )}
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <h2 className="mb-2 text-lg font-semibold">Perdas registradas</h2>
      <Tabela
        legenda="Perdas registradas"
        colunas={colunas}
        linhas={perdas}
        chave={(p) => p.id}
        vazio={<Vazio icone={PackageX} titulo="Nenhuma perda no período" />}
      />
      {estornando && (
        <Estorno
          perda={estornando}
          limite={limite}
          aoFechar={() => setEstornando(undefined)}
          aoEstornar={aoEstornar}
        />
      )}
      <Modal aberto={!!foto} titulo="Foto da perda" aoFechar={() => setFoto(undefined)}>
        {foto && <img src={foto} alt="Foto da perda" className="mx-auto max-h-[70vh]" />}
      </Modal>
    </Cartao>
  )
}

function Estorno({
  perda,
  limite,
  aoFechar,
  aoEstornar,
}: {
  perda: Perda
  limite: number | null
  aoFechar: () => void
  aoEstornar: () => void
}) {
  const { administrador } = useAutorizacoes()
  const [motivo, setMotivo] = useState('')
  const [tentou, setTentou] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [pedindoSenha, setPedindoSenha] = useState(false)

  async function enviar(autorizacaoId?: number) {
    setEnviando(true)
    try {
      await estornarPerda(perda.id, motivo.trim(), autorizacaoId)
      toast.success('Perda estornada.')
      aoEstornar()
      aoFechar()
    } catch {
      // O http.ts já mostrou o aviso.
      setEnviando(false)
    }
  }

  function confirmar() {
    setTentou(true)
    if (!motivo.trim()) return
    if (limite !== null && perda.valor > limite && !administrador) setPedindoSenha(true)
    else void enviar()
  }

  return (
    <>
      <Modal
        aberto
        largura="pequena"
        titulo="Estornar perda"
        aoFechar={aoFechar}
        rodape={
          <>
            <Botao variante="secundario" onClick={aoFechar}>
              Voltar
            </Botao>
            <Botao carregando={enviando} onClick={confirmar}>
              Estornar
            </Botao>
          </>
        }
      >
        <p className="mb-3 text-sm">
          {formatarQuantidade(perda.quantidade)} x {perda.produto}, {formatarMoeda(perda.valor)}.{' '}
          {perda.inventarioId === null
            ? 'O estoque volta e a perda sai do DRE.'
            : 'Esta veio do inventário: sai só do DRE, o estoque continua como foi contado.'}
        </p>
        <AreaTexto
          rotulo="Motivo do estorno"
          required
          rows={2}
          maxLength={255}
          value={motivo}
          erro={tentou && !motivo.trim() ? 'Informe o motivo.' : undefined}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
      </Modal>
      {pedindoSenha && (
        <SenhaGerente
          pedido={{
            acao: 'PERDA',
            itens: [{ produtoId: perda.produtoId, quantidade: perda.quantidade, descontoUnitario: 0 }],
          }}
          descricao={`Estorno da perda de ${perda.produto}, ${formatarMoeda(perda.valor)}`}
          motivoInicial={motivo}
          aoFechar={() => setPedindoSenha(false)}
          aoAutorizar={(autorizacao) => {
            setPedindoSenha(false)
            void enviar(autorizacao.id)
          }}
        />
      )}
    </>
  )
}

function Ajustes({ motivos, recarregarMotivos }: { motivos: MotivoPerda[]; recarregarMotivos: () => void }) {
  const [novo, setNovo] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function gravar(acao: () => Promise<unknown>, aviso: string) {
    setSalvando(true)
    try {
      await acao()
      toast.success(aviso)
      recarregarMotivos()
      return true
    } catch {
      // O http.ts já mostrou o aviso.
      return false
    } finally {
      setSalvando(false)
    }
  }

  async function incluir(evento: FormEvent) {
    evento.preventDefault()
    if (!novo.trim()) return
    if (await gravar(() => incluirMotivoPerda(novo.trim()), 'Motivo incluído.')) setNovo('')
  }

  return (
    <Cartao>
      <h2 className="mb-2 text-lg font-semibold">Motivos</h2>
      <p className="mb-3 text-sm text-texto-suave">
        Desmarcado, o motivo sai da escolha e continua nas perdas antigas. Clique no nome para mudar.
      </p>
      <ul className="mb-4 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
        {motivos.map((motivo) => (
          <li key={`${motivo.id}-${motivo.nome}`} className="flex items-end gap-2">
            <CaixaMarcar
              rotulo={`Ativo: ${motivo.nome}`}
              checked={motivo.ativo}
              disabled={salvando}
              onChange={(evento) =>
                void gravar(
                  () => atualizarMotivoPerda({ ...motivo, ativo: evento.target.checked }),
                  'Motivo atualizado.',
                )
              }
            />
            <Campo
              rotulo="Nome"
              maxLength={60}
              defaultValue={motivo.nome}
              onBlur={(evento) => {
                const nome = evento.target.value.trim()
                if (nome && nome !== motivo.nome)
                  void gravar(() => atualizarMotivoPerda({ ...motivo, nome }), 'Motivo atualizado.')
              }}
            />
          </li>
        ))}
      </ul>
      <form onSubmit={(evento) => void incluir(evento)} className="flex flex-wrap items-end gap-2">
        <Campo rotulo="Novo motivo" maxLength={60} value={novo} onChange={(e) => setNovo(e.target.value)} />
        <Botao type="submit" carregando={salvando}>
          Incluir
        </Botao>
      </form>
    </Cartao>
  )
}

function Regras({ atual, aoSalvar }: { atual: ConfiguracaoPerdas; aoSalvar: () => void }) {
  const { administrador } = useAutorizacoes()
  const [limite, setLimite] = useState(atual.limiteSenha === null ? '' : String(atual.limiteSenha).replace('.', ','))
  const [inventario, setInventario] = useState(atual.inventarioViraPerda)
  const [salvando, setSalvando] = useState(false)
  if (!administrador) return null

  const numero = limite.trim() === '' ? null : Number(limite.trim().replace(',', '.'))
  const invalido = numero !== null && !(numero >= 0)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    if (invalido) return
    setSalvando(true)
    try {
      await salvarConfiguracaoPerdas({ limiteSenha: numero, inventarioViraPerda: inventario })
      toast.success('Regras salvas.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Cartao>
      <h2 className="mb-2 text-lg font-semibold">Regras (só o administrador)</h2>
      <form onSubmit={(evento) => void salvar(evento)} noValidate className="flex flex-col gap-3">
        <Campo
          rotulo="Pedir a senha do gerente acima de (R$)"
          dica="Vazio não pede. Quem pode autorizar é escolhido em Configurações, na senha do gerente."
          inputMode="decimal"
          value={limite}
          erro={invalido ? 'Valor inválido.' : undefined}
          onChange={(evento) => setLimite(evento.target.value)}
        />
        <CaixaMarcar
          rotulo="Falta achada no inventário entra como perda"
          checked={inventario}
          onChange={(evento) => setInventario(evento.target.checked)}
        />
        <div>
          <Botao type="submit" carregando={salvando}>
            Salvar regras
          </Botao>
        </div>
      </form>
    </Cartao>
  )
}

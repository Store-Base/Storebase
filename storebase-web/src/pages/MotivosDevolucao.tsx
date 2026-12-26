import { Undo2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  Abas,
  Botao,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  DatasPeriodo,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  atualizarMotivoDevolucao,
  incluirMotivoDevolucao,
  listarMotivosDevolucao,
  relatorioDevolucoes,
} from '../services/paineis'
import type { Periodo } from '../types'
import type { LinhaDevolucao, MotivoDevolucao } from '../types/paineis'
import { erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarMoeda } from '../utils/formatadores'

type Corte = 'porMotivo' | 'porProduto' | 'porFornecedor'

const CORTES: [Corte, string, string][] = [
  ['porMotivo', 'Por motivo', 'Motivo'],
  ['porProduto', 'Por produto', 'Produto'],
  ['porFornecedor', 'Por fornecedor', 'Fornecedor'],
]

export default function MotivosDevolucao() {
  const [periodo, setPeriodo] = useState<Periodo>(() => ultimosDias(90))
  const [aba, setAba] = useState<Corte>('porMotivo')
  const erro = erroPeriodo(periodo)
  const consultar = useCallback(
    () =>
      erro
        ? Promise.resolve({ porMotivo: [], porProduto: [], porFornecedor: [] })
        : relatorioDevolucoes(periodo),
    [periodo, erro],
  )
  const { dados } = useConsulta(consultar)

  const tabela = (corte: Corte, titulo: string) => {
    const colunas: Coluna<LinhaDevolucao>[] = [
      { titulo, celula: (l) => <span className="font-medium">{l.rotulo}</span> },
      { titulo: 'Devoluções', numerica: true, celula: (l) => l.devolucoes },
      { titulo: 'Itens', numerica: true, celula: (l) => l.quantidade },
      { titulo: 'Valor', numerica: true, celula: (l) => formatarMoeda(l.valor) },
    ]
    return (
      <Tabela
        legenda={`Devoluções ${titulo.toLowerCase()}`}
        colunas={colunas}
        linhas={dados?.[corte] ?? []}
        chave={(l) => l.rotulo}
        vazio={<Vazio icone={Undo2} titulo="Nenhuma devolução no período" />}
      />
    )
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        {erro && <p className="mt-2 text-sm text-erro-texto">{erro}</p>}
      </Cartao>
      <Cartao>
        <Abas
          rotulo="Agrupar as devoluções"
          ativa={aba}
          aoMudar={setAba}
          abas={CORTES.map(([id, nome, coluna]) => ({ id, titulo: nome, conteudo: tabela(id, coluna) }))}
        />
        <p className="mt-2 text-sm text-texto-suave">
          O fornecedor é o da última entrada por nota do produto. Devoluções antigas aparecem como "Não informado".
        </p>
      </Cartao>
      <Lista />
    </div>
  )
}

function Lista() {
  const { dados, recarregar } = useConsulta(listarMotivosDevolucao)
  const [novo, setNovo] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function gravar(acao: () => Promise<unknown>, aviso: string) {
    setSalvando(true)
    try {
      await acao()
      toast.success(aviso)
      recarregar()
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
    if (await gravar(() => incluirMotivoDevolucao(novo), 'Motivo incluído.')) setNovo('')
  }

  const mudar = (motivo: MotivoDevolucao) =>
    void gravar(() => atualizarMotivoDevolucao(motivo), 'Motivo atualizado.')

  return (
    <Cartao>
      <h2 className="mb-2 text-lg font-semibold">Motivos para escolher</h2>
      <p className="mb-4 text-sm text-texto-suave">
        Aparecem na tela de devolução. Desmarcado, o motivo sai da escolha e continua nas devoluções antigas.
      </p>
      <ul className="mb-4 grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
        {(dados ?? []).map((motivo) => (
          <li key={motivo.id}>
            <CaixaMarcar
              rotulo={motivo.nome}
              checked={motivo.ativo}
              disabled={salvando}
              onChange={(evento) => mudar({ ...motivo, ativo: evento.target.checked })}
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

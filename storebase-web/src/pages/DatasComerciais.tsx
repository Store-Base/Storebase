import { Plus } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { AreaTexto, Botao, CaixaMarcar, Campo, Carregando, Cartao, Confirmacao, Etiqueta, Modal, Tabela } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { excluirDataComercial, listarDatasComerciais, prepararDataComercial, salvarDataComercial } from '../services/avisos'
import type { DataComercial } from '../types/avisos'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const NOVA: DataComercial = {
  id: 0,
  nome: '',
  regra: 'FIXA',
  dia: null,
  mes: null,
  antecedencia: 30,
  janela: 15,
  checklist: '',
  ligada: true,
  proxima: '',
  tarefaId: null,
  ultima: null,
}

function Resultado({ data }: { data: DataComercial }) {
  const u = data.ultima
  if (!u) return <span className="text-texto-suave">Sem vendas ainda</span>
  const variacao = u.totalAntes > 0 ? Math.round((u.total / u.totalAntes - 1) * 100) : null
  return (
    <span title={`${data.janela} dias até ${formatarData(u.dia)}`}>
      {formatarMoeda(u.total)} em {u.vendas} venda(s)
      {variacao !== null && ` (${variacao > 0 ? '+' : ''}${variacao}% sobre o ano anterior)`}
    </span>
  )
}

/** Datas do comércio: o que preparar com antecedência e como foi em relação ao ano anterior. */
export function DatasComerciais() {
  const { dados, recarregar } = useConsulta(listarDatasComerciais)
  const { pode } = useAcesso()
  const [editando, setEditando] = useState<DataComercial | null>(null)
  const [excluindo, setExcluindo] = useState<DataComercial | null>(null)
  if (!dados) return <Carregando />

  return (
    <Cartao
      titulo="Datas do ano"
      acoes={
        <Botao onClick={() => setEditando(NOVA)}>
          <Plus aria-hidden className="size-4" /> Data própria
        </Botao>
      }
    >
      <p className="mb-3 text-sm text-texto-suave">
        Ligue as que interessam a esta empresa. Na antecedência escolhida, o sistema cria a tarefa de preparo com a lista
        do que fazer, na Agenda e no Quadro.
      </p>
      <Tabela
        legenda="Datas comerciais"
        linhas={dados}
        chave={(d) => d.id}
        colunas={[
          { titulo: 'Data', celula: (d) => d.nome },
          { titulo: 'Próxima', celula: (d) => formatarData(d.proxima) },
          {
            titulo: 'Situação',
            celula: (d) => <Etiqueta tom={d.ligada ? 'sucesso' : 'neutro'}>{d.ligada ? 'Ligada' : 'Desligada'}</Etiqueta>,
          },
          { titulo: 'Da última vez', celula: (d) => <Resultado data={d} /> },
          {
            titulo: 'Preparo',
            celula: (d) =>
              d.tarefaId ? (
                pode('/quadro') ? (
                  <Link to="/quadro" className="underline">
                    Tarefa criada
                  </Link>
                ) : (
                  'Tarefa criada'
                )
              ) : (
                <Botao
                  variante="secundario"
                  onClick={() => {
                    prepararDataComercial(d.id).then(
                      () => {
                        toast.success('Tarefa de preparo criada.')
                        recarregar()
                      },
                      () => {},
                    )
                  }}
                >
                  Preparar agora
                </Botao>
              ),
          },
          {
            titulo: 'Ações',
            celula: (d) => (
              <div className="flex gap-1">
                <Botao variante="discreto" onClick={() => setEditando(d)}>
                  Alterar
                </Botao>
                <Botao variante="discreto" onClick={() => setExcluindo(d)}>
                  Excluir
                </Botao>
              </div>
            ),
          },
        ]}
      />
      {editando && (
        <Formulario
          inicial={editando}
          aoFechar={() => setEditando(null)}
          aoSalvar={() => {
            setEditando(null)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== null}
        titulo="Excluir data"
        mensagem={`Excluir "${excluindo?.nome}"?`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(null)}
        aoConfirmar={() => {
          excluirDataComercial(excluindo!.id).then(
            () => {
              toast.success('Data excluída.')
              setExcluindo(null)
              recarregar()
            },
            () => setExcluindo(null),
          )
        }}
      />
    </Cartao>
  )
}

function Formulario({ inicial, aoFechar, aoSalvar }: { inicial: DataComercial; aoFechar: () => void; aoSalvar: () => void }) {
  const [data, setData] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const mudar = (parte: Partial<DataComercial>) => setData((atual) => ({ ...atual, ...parte }))
  const numero = (texto: string) => (texto ? Number(texto) : null)

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await salvarDataComercial({ ...data, proxima: '', ultima: null })
      toast.success('Data salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={data.id ? 'Alterar data' : 'Data própria'} aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo rotulo="Nome" required maxLength={80} value={data.nome} onChange={(e) => mudar({ nome: e.target.value })} />
        {data.regra === 'FIXA' ? (
          <div className="flex gap-3">
            <Campo rotulo="Dia" type="number" min={1} max={31} required value={data.dia ?? ''} onChange={(e) => mudar({ dia: numero(e.target.value) })} />
            <Campo rotulo="Mês" type="number" min={1} max={12} required value={data.mes ?? ''} onChange={(e) => mudar({ mes: numero(e.target.value) })} />
          </div>
        ) : (
          <p className="text-sm text-texto-suave">O dia desta data muda a cada ano e é calculado pelo sistema.</p>
        )}
        <Campo
          rotulo="Preparar quantos dias antes"
          type="number"
          min={0}
          max={180}
          required
          value={data.antecedencia}
          onChange={(e) => mudar({ antecedencia: Number(e.target.value) })}
        />
        <Campo
          rotulo="Contar as vendas dos últimos quantos dias até a data"
          type="number"
          min={1}
          max={90}
          required
          value={data.janela}
          onChange={(e) => mudar({ janela: Number(e.target.value) })}
        />
        <AreaTexto
          rotulo="O que preparar (um item por linha)"
          rows={4}
          maxLength={1000}
          value={data.checklist ?? ''}
          onChange={(e) => mudar({ checklist: e.target.value })}
        />
        <CaixaMarcar
          rotulo="Ligada"
          dica="Quem liga a data recebe a tarefa de preparo."
          checked={data.ligada}
          onChange={(e) => mudar({ ligada: e.target.checked })}
        />
        <div className="flex justify-end">
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}

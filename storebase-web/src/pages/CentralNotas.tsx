import { Calculator, Eye, FileText } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { ExplicarImpostosModal } from '../components/impostos/ExplicarImpostosModal'
import { AcoesDaNota } from '../components/notas/AcoesDaNota'
import {
  Abas,
  AreaTexto,
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  DatasPeriodo,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  baixarXml,
  danfeDaCentral,
  inutilizar,
  listarInutilizacoes,
  listarNotas,
  listarSeries,
  resumoDifal,
} from '../services/notas'
import { explicarNota } from '../services/impostos'
import type { FiltroNotas, Inutilizacao, ResumoDifal, ResumoNota, SerieNotas } from '../types'
import { formatarData, formatarDataHora, formatarMoeda } from '../utils/formatadores'

const TIPOS: Record<ResumoNota['tipo'], string> = {
  VENDA: 'Pedido de venda',
  MANUAL: 'Manual',
  DEVOLUCAO_CLIENTE: 'Devolução de cliente',
  DEVOLUCAO_FORNECEDOR: 'Devolução a fornecedor',
  ENTRADA: 'Entrada',
}

const ORIGENS = { NFE: 'NF-e', NFCE: 'NFC-e', RECEBIDA: 'Recebida' }

export function CentralNotas() {
  const [aba, setAba] = useState<'notas' | 'series'>('notas')
  return (
    <Abas
      rotulo="Central de notas"
      ativa={aba}
      aoMudar={setAba}
      abas={[
        { id: 'notas', titulo: 'Notas', conteudo: <Notas /> },
        { id: 'series', titulo: 'Séries e inutilização', conteudo: aba === 'series' && <Series /> },
      ]}
    />
  )
}

/** O primeiro e o último dia do mês atual, como o servidor assume sem datas. */
function mesAtual() {
  const hoje = new Date()
  const texto = (data: Date) => data.toLocaleDateString('en-CA')
  return {
    inicio: texto(new Date(hoje.getFullYear(), hoje.getMonth(), 1)),
    fim: texto(new Date(hoje.getFullYear(), hoje.getMonth() + 1, 0)),
  }
}

/** @param origem fixa a lista em NF-e ou NFC-e, nas telas de cada uma */
export function Notas({ origem }: { origem?: 'NFE' | 'NFCE' }) {
  const [filtro, setFiltro] = useState<FiltroNotas>(() => ({ ...mesAtual(), origem }))
  const [detalhe, setDetalhe] = useState<ResumoNota>()
  const [explicando, setExplicando] = useState(false)
  const consultar = useCallback(() => listarNotas(filtro), [filtro])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)

  const colunas: Coluna<ResumoNota>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    { titulo: 'Nota', celula: ({ origem }) => ORIGENS[origem] },
    {
      titulo: 'Número',
      celula: ({ numero, serie }) => numero + (serie ? `, série ${serie}` : ''),
    },
    { titulo: 'Tipo', celula: ({ tipo }) => TIPOS[tipo] },
    {
      titulo: 'Cliente ou fornecedor',
      celula: ({ parceiro }) => <span className="font-medium">{parceiro ?? 'Avulso'}</span>,
    },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Situação',
      celula: ({ cancelada, correcoes }) =>
        cancelada ? (
          <Etiqueta tom="erro">Cancelada</Etiqueta>
        ) : correcoes > 0 ? (
          <Etiqueta tom="aviso">Com correção</Etiqueta>
        ) : (
          <Etiqueta tom="sucesso">Válida</Etiqueta>
        ),
    },
    {
      titulo: 'Ações',
      celula: (nota) => (
        <BotaoIcone
          icone={Eye}
          dica="Abrir"
          alvo={`nota ${nota.numero}`}
          onClick={() => setDetalhe(nota)}
        />
      ),
    },
  ]

  return (
    <Cartao>
      {origem !== 'NFCE' && <DifalDoPeriodo inicio={filtro.inicio ?? ''} fim={filtro.fim ?? ''} atualizado={dados} />}
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <DatasPeriodo
          periodo={{ dataInicio: filtro.inicio ?? '', dataFim: filtro.fim ?? '' }}
          aoMudar={({ dataInicio, dataFim }) =>
            setFiltro({ ...filtro, inicio: dataInicio, fim: dataFim })
          }
        />
        {!origem && (
          <Selecao
            rotulo="Nota"
            textoVazio="Todas"
            opcoes={Object.entries(ORIGENS).map(([valor, texto]) => ({ valor, texto }))}
            value={filtro.origem ?? ''}
            onChange={(evento) =>
              setFiltro({ ...filtro, origem: evento.target.value as FiltroNotas['origem'] })
            }
          />
        )}
        <Selecao
          rotulo="Situação"
          textoVazio="Todas"
          opcoes={[
            { valor: 'VALIDA', texto: 'Válidas' },
            { valor: 'CANCELADA', texto: 'Canceladas' },
          ]}
          value={filtro.situacao ?? ''}
          onChange={(evento) =>
            setFiltro({ ...filtro, situacao: evento.target.value as FiltroNotas['situacao'] })
          }
        />
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Número, chave, cliente ou fornecedor"
            value={filtro.busca ?? ''}
            onChange={(evento) => setFiltro({ ...filtro, busca: evento.target.value })}
          />
        </div>
      </div>
      <TabelaPaginada
        ajustavel
        key={JSON.stringify(filtro)}
        legenda={origem ? `Notas ${ORIGENS[origem]}` : 'Notas'}
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ origem, id }) => `${origem}-${id}`}
        carregando={carregando}
        vazio={
          <Vazio
            icone={FileText}
            titulo={falhou ? 'Não foi possível carregar as notas' : 'Nenhuma nota no período'}
          />
        }
      />
      {detalhe && (
        <Modal
          aberto
          titulo={`${ORIGENS[detalhe.origem]} ${detalhe.numero}`}
          aoFechar={() => setDetalhe(undefined)}
          rodape={
            <Botao variante="secundario" onClick={() => setDetalhe(undefined)}>
              Fechar
            </Botao>
          }
        >
          <div className="flex flex-col gap-3 text-sm">
            <p>
              {TIPOS[detalhe.tipo]} de {formatarDataHora(detalhe.data)},{' '}
              {detalhe.parceiro ?? 'avulso'}, {formatarMoeda(detalhe.valor)}.
              {detalhe.cancelada && ' Cancelada.'}
              {detalhe.correcoes > 0 && ` ${detalhe.correcoes} carta(s) de correção.`}
            </p>
            {detalhe.chave && <p className="break-all text-texto-suave">Chave {detalhe.chave}</p>}
            {!detalhe.temXml && (
              <p className="text-texto-suave">Esta nota foi digitada: não há XML guardado.</p>
            )}
            <AcoesDaNota
              danfe={
                detalhe.origem !== 'NFCE' && detalhe.temXml
                  ? () => danfeDaCentral(detalhe.origem, detalhe.id)
                  : undefined
              }
              xml={
                detalhe.temXml
                  ? {
                      rota: `/notas/${detalhe.origem}/${detalhe.id}/xml`,
                      nome: `${detalhe.chave ?? detalhe.numero}.xml`,
                    }
                  : undefined
              }
              chave={detalhe.origem === 'RECEBIDA' ? undefined : (detalhe.chave ?? undefined)}
              modelo={detalhe.modelo}
              cancelada={detalhe.cancelada}
              aoMudar={() => {
                setDetalhe(undefined)
                recarregar()
              }}
            />
            {detalhe.temXml && (
              <Botao variante="secundario" className="self-start" onClick={() => setExplicando(true)}>
                <Calculator aria-hidden className="size-4" /> Explicar o imposto
              </Botao>
            )}
            {explicando && (
              <Explicacao nota={detalhe} aoFechar={() => setExplicando(false)} />
            )}
            {detalhe.origem === 'NFCE' && detalhe.vendaId && (
              <p className="text-texto-suave">
                O cupom é impresso no detalhe do pedido de venda {detalhe.vendaId}.
              </p>
            )}
          </div>
        </Modal>
      )}
    </Cartao>
  )
}

function Explicacao({ nota, aoFechar }: { nota: ResumoNota; aoFechar: () => void }) {
  const consultar = useCallback(() => explicarNota(nota.origem, nota.id), [nota.origem, nota.id])
  return <ExplicarImpostosModal consultar={consultar} aoFechar={aoFechar} />
}

/** O que as NF-e do período destacaram para cada UF de destino. Sem nada, não aparece. */
function DifalDoPeriodo({
  inicio,
  fim,
  atualizado,
}: {
  inicio: string
  fim: string
  atualizado: unknown
}) {
  const consultar = useCallback(
    // "atualizado" muda quando as notas recarregam, como depois de um cancelamento.
    () => (inicio && fim && atualizado ? resumoDifal(inicio, fim) : Promise.resolve([])),
    [inicio, fim, atualizado],
  )
  const { dados } = useConsulta(consultar)
  if (!dados?.length) return null
  return (
    <div className="mb-4">
      <h2 className="mb-2 font-semibold">DIFAL das notas do período (simulado)</h2>
      <Tabela<ResumoDifal>
        legenda="DIFAL por UF"
        colunas={[
          { titulo: 'UF', celula: ({ uf }) => uf },
          { titulo: 'Notas de venda', numerica: true, celula: ({ notas }) => notas },
          { titulo: 'DIFAL', numerica: true, celula: ({ difal }) => formatarMoeda(difal) },
          { titulo: 'FCP', numerica: true, celula: ({ fcp }) => formatarMoeda(fcp) },
          {
            titulo: 'Em devoluções (DIFAL + FCP)',
            numerica: true,
            celula: ({ difalDevolvido, fcpDevolvido }) =>
              formatarMoeda(difalDevolvido + fcpDevolvido),
          },
        ]}
        linhas={dados}
        chave={({ uf }) => uf}
      />
    </div>
  )
}

const MODELOS = { 55: 'NF-e', 65: 'NFC-e' }

function Series() {
  const series = useConsulta(listarSeries)
  const inutilizacoes = useConsulta(listarInutilizacoes)
  const [pedido, setPedido] = useState({
    modelo: '55',
    serie: '1',
    numeroInicial: '',
    numeroFinal: '',
    justificativa: '',
  })
  const [confirmando, setConfirmando] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const campo = (nome: keyof typeof pedido) => ({
    value: pedido[nome],
    onChange: (evento: { target: { value: string } }) =>
      setPedido({ ...pedido, [nome]: evento.target.value }),
  })
  const incompleto =
    !pedido.serie || !pedido.numeroInicial || pedido.justificativa.trim().length < 15

  async function confirmar() {
    setOcupado(true)
    try {
      await inutilizar({
        modelo: Number(pedido.modelo) as 55 | 65,
        serie: Number(pedido.serie),
        numeroInicial: Number(pedido.numeroInicial),
        numeroFinal: Number(pedido.numeroFinal || pedido.numeroInicial),
        justificativa: pedido.justificativa,
      })
      toast.success('Numeração inutilizada em homologação simulada.')
      setPedido({ ...pedido, numeroInicial: '', numeroFinal: '', justificativa: '' })
      series.recarregar()
      inutilizacoes.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
      setConfirmando(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Séries usadas">
        <Tabela<SerieNotas>
          legenda="Séries"
          colunas={[
            { titulo: 'Nota', celula: ({ modelo }) => MODELOS[modelo] },
            { titulo: 'Série', numerica: true, celula: ({ serie }) => serie },
            { titulo: 'Último número', numerica: true, celula: ({ ultimoNumero }) => ultimoNumero },
            {
              titulo: 'Números sem nota',
              celula: ({ faltando }) =>
                faltando
                  .map((f) => (f.inicio === f.fim ? f.inicio : `${f.inicio} a ${f.fim}`))
                  .join(', ') || 'Nenhum',
            },
          ]}
          linhas={series.dados ?? []}
          chave={({ modelo, serie }) => `${modelo}-${serie}`}
        />
        <p className="mt-2 text-sm text-texto-suave">
          A série e o próximo número são definidos em Configurações.
        </p>
      </Cartao>
      <Cartao titulo="Inutilizar numeração (simulado)">
        <div className="grid gap-3 sm:grid-cols-4">
          <Selecao
            rotulo="Nota"
            opcoes={[
              { valor: '55', texto: 'NF-e' },
              { valor: '65', texto: 'NFC-e' },
            ]}
            {...campo('modelo')}
          />
          <Campo rotulo="Série" type="number" min={0} {...campo('serie')} />
          <Campo rotulo="Do número" type="number" min={1} {...campo('numeroInicial')} />
          <Campo
            rotulo="Até o número"
            type="number"
            min={1}
            dica="Vazio: só o primeiro."
            {...campo('numeroFinal')}
          />
          <div className="sm:col-span-4">
            <AreaTexto
              rotulo="Justificativa"
              dica="Pelo menos 15 caracteres."
              maxLength={255}
              {...campo('justificativa')}
            />
          </div>
        </div>
        <div className="mt-3 flex justify-end">
          <Botao disabled={incompleto} onClick={() => setConfirmando(true)}>
            Inutilizar
          </Botao>
        </div>
      </Cartao>
      <Cartao titulo="Inutilizações">
        <Tabela<Inutilizacao>
          legenda="Inutilizações"
          colunas={[
            { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
            { titulo: 'Nota', celula: ({ modelo }) => MODELOS[modelo] },
            { titulo: 'Série', numerica: true, celula: ({ serie }) => serie },
            {
              titulo: 'Números',
              celula: ({ numeroInicial, numeroFinal }) =>
                numeroInicial === numeroFinal ? numeroInicial : `${numeroInicial} a ${numeroFinal}`,
            },
            { titulo: 'Justificativa', celula: ({ justificativa }) => justificativa },
            {
              titulo: 'XML',
              celula: ({ id }) => (
                <Botao
                  variante="discreto"
                  onClick={() =>
                    void baixarXml(`/notas/inutilizacoes/${id}/xml`, `inutilizacao-${id}.xml`)
                  }
                >
                  Baixar
                </Botao>
              ),
            },
          ]}
          linhas={inutilizacoes.dados ?? []}
          chave={({ id }) => id}
        />
      </Cartao>
      <Confirmacao
        aberto={confirmando}
        titulo="Inutilizar numeração"
        mensagem="Os números não poderão mais ser usados em nota nenhuma. Não dá para desfazer."
        textoConfirmar="Inutilizar"
        perigo
        carregando={ocupado}
        aoConfirmar={() => void confirmar()}
        aoCancelar={() => setConfirmando(false)}
      />
    </div>
  )
}

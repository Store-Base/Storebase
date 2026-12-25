import { useCallback, useMemo, useState } from 'react'
import {
  Cartao,
  type Coluna,
  DatasPeriodo,
  Modal,
  ResultadoConsulta,
  Tabela,
  Vazio,
} from '../components/ui'
import { notasDosFornecedores } from '../services/analises'
import type { NotaFornecedor } from '../types/analise'
import { dataIso, erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const nota = (valor: number | null) =>
  valor === null ? <span className="text-texto-suave">dados insuficientes</span> : valor.toLocaleString('pt-BR', { minimumFractionDigits: 1 })
const percentual = (valor: number) => `${valor.toLocaleString('pt-BR')}%`

export default function NotaFornecedores() {
  const [periodo, setPeriodo] = useState(() => ({ ...ultimosDias(365), dataFim: dataIso(new Date()) }))
  const erro = erroPeriodo(periodo)
  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        <p className="mt-3 text-sm text-texto-suave">
          Notas de 0 a 10. Pontualidade: parte dos pedidos entregues até a previsão (precisa de 2 pedidos com
          previsão). Preço: 10 menos metade do aumento médio em percentual. Devolução: 10 menos o percentual
          devolvido. A geral pesa 40, 30 e 30, só com o que tem dados, e precisa de 3 entradas de nota no período.
        </p>
      </Cartao>
      {erro ? <Vazio titulo={erro} /> : <Resultado dataInicio={periodo.dataInicio} dataFim={periodo.dataFim} />}
    </div>
  )
}

function Resultado({ dataInicio, dataFim }: { dataInicio: string; dataFim: string }) {
  const periodo = useMemo(() => ({ dataInicio, dataFim }), [dataInicio, dataFim])
  const consultar = useCallback(() => notasDosFornecedores(periodo), [periodo])
  const [aberto, setAberto] = useState<NotaFornecedor>()

  const colunas: Coluna<NotaFornecedor>[] = [
    { titulo: 'Fornecedor', celula: (f) => <span className="font-medium">{f.fornecedor}</span> },
    { titulo: 'Nota', numerica: true, celula: (f) => <strong>{nota(f.nota)}</strong> },
    { titulo: 'Pontualidade', numerica: true, celula: (f) => nota(f.notaPontualidade) },
    { titulo: 'Preço', numerica: true, celula: (f) => nota(f.notaPreco) },
    { titulo: 'Devolução', numerica: true, celula: (f) => nota(f.notaDevolucao) },
    { titulo: 'Entradas', numerica: true, celula: (f) => f.compras },
    { titulo: 'Comprado', numerica: true, celula: (f) => formatarMoeda(f.comprado) },
    {
      titulo: 'Conta',
      celula: (f) => (
        <button type="button" className="font-medium text-destaque underline" onClick={() => setAberto(f)}>
          Ver
          <span className="sr-only"> a conta de {f.fornecedor}</span>
        </button>
      ),
    },
  ]

  return (
    <ResultadoConsulta consultar={consultar}>
      {(fornecedores) => (
        <>
          <Tabela
            legenda="Nota dos fornecedores"
            colunas={colunas}
            linhas={fornecedores}
            chave={(f) => f.fornecedorId}
            vazio={<Vazio titulo="Nenhuma compra no período" />}
          />
          {aberto && <Conta fornecedor={aberto} aoFechar={() => setAberto(undefined)} />}
        </>
      )}
    </ResultadoConsulta>
  )
}

function Conta({ fornecedor: f, aoFechar }: { fornecedor: NotaFornecedor; aoFechar: () => void }) {
  return (
    <Modal aberto titulo={f.fornecedor} aoFechar={aoFechar} largura="grande">
      <div className="flex flex-col gap-5 text-sm">
        <section>
          <h3 className="mb-2 font-semibold">
            Entregas: {f.noPrazo} de {f.entregas.length} no prazo
          </h3>
          <Tabela
            legenda="Pedidos com previsão no período"
            colunas={[
              { titulo: 'Pedido', celula: (e) => e.pedidoId },
              { titulo: 'Previsão', celula: (e) => formatarData(e.previsao) },
              { titulo: 'Recebido', celula: (e) => (e.recebidoEm ? formatarData(e.recebidoEm) : 'ainda não') },
              { titulo: 'Atraso', numerica: true, celula: (e) => `${e.diasDeAtraso} ${e.diasDeAtraso === 1 ? 'dia' : 'dias'}` },
            ]}
            linhas={f.entregas}
            chave={(e) => e.pedidoId}
            vazio={<p className="text-texto-suave">Nenhum pedido de compra com previsão no período.</p>}
          />
        </section>
        <section>
          <h3 className="mb-2 font-semibold">
            Preço: {f.aumentoMedio === null ? 'sem produto comprado em dois dias' : `variação média de ${percentual(f.aumentoMedio)}`}
          </h3>
          <Tabela
            legenda="Custo da primeira e da última entrada de cada produto"
            colunas={[
              { titulo: 'Produto', celula: (p) => p.produto },
              { titulo: 'Primeira', celula: (p) => `${formatarMoeda(p.primeiro)} em ${formatarData(p.primeiraData)}` },
              { titulo: 'Última', celula: (p) => `${formatarMoeda(p.ultimo)} em ${formatarData(p.ultimaData)}` },
              { titulo: 'Variação', numerica: true, celula: (p) => percentual(p.variacao) },
            ]}
            linhas={f.precos}
            chave={(p) => p.produto}
            vazio={<p className="text-texto-suave">Sem como comparar preços.</p>}
          />
        </section>
        <section>
          <h3 className="mb-2 font-semibold">
            Devoluções: {formatarMoeda(f.devolvido)}
            {f.percentualDevolvido !== null && ` (${percentual(f.percentualDevolvido)} do comprado)`}
          </h3>
          <Tabela
            legenda="Devoluções das compras do período"
            colunas={[
              { titulo: 'Data', celula: (d) => formatarData(d.data) },
              { titulo: 'Motivo', celula: (d) => d.motivo ?? '' },
              { titulo: 'Valor', numerica: true, celula: (d) => formatarMoeda(d.valor) },
            ]}
            linhas={f.devolucoes}
            chave={(d) => d.id}
            vazio={<p className="text-texto-suave">Nada devolvido.</p>}
          />
        </section>
      </div>
    </Modal>
  )
}

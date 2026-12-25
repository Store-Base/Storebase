import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  BotaoIcone,
  Campo,
  Cartao,
  Indicadores,
  Modal,
  ResultadoConsulta,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { calendarioFinanceiro } from '../services/analises'
import type { CalendarioFinanceiro as Dados, DiaFinanceiro, Vencimento } from '../types/analise'
import { dataIso } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const SEMANA = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb']

const TIPOS: Record<Vencimento['tipo'], { nome: string; caminho: string }> = {
  RECEBER: { nome: 'Conta a receber', caminho: '/receber' },
  CARTAO: { nome: 'Recebimento de cartão', caminho: '/maquininhas' },
  PAGAR: { nome: 'Conta a pagar', caminho: '/pagar' },
  FATURA: { nome: 'Fatura do cartão', caminho: '/cartao-empresa' },
  FIXA: { nome: 'Despesa fixa prevista', caminho: '/despesas-fixas' },
}

function somarMes(mes: string, quantos: number): string {
  const [ano, numero] = mes.split('-').map(Number)
  return dataIso(new Date(ano, numero - 1 + quantos, 1)).slice(0, 7)
}

export default function CalendarioFinanceiro() {
  const [mes, setMes] = useState(() => dataIso(new Date()).slice(0, 7))
  const consultar = useCallback(() => calendarioFinanceiro(mes), [mes])
  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-2">
          <BotaoIcone icone={ChevronLeft} dica="Mês anterior" alvo="o calendário" onClick={() => setMes(somarMes(mes, -1))} />
          <Campo rotulo="Mês" type="month" value={mes} onChange={(e) => e.target.value && setMes(e.target.value)} />
          <BotaoIcone icone={ChevronRight} dica="Mês seguinte" alvo="o calendário" onClick={() => setMes(somarMes(mes, 1))} />
        </div>
      </Cartao>
      <ResultadoConsulta consultar={consultar}>{(dados) => <Calendario dados={dados} />}</ResultadoConsulta>
    </div>
  )
}

function Calendario({ dados }: { dados: Dados }) {
  const [aberto, setAberto] = useState<DiaFinanceiro>()
  const [hoje] = useState(() => dataIso(new Date()))
  const somar = (campo: (d: DiaFinanceiro) => number) => dados.dias.reduce((soma, d) => soma + campo(d), 0)
  const ultimo = dados.dias.at(-1)
  const primeiroDaSemana = new Date(`${dados.dias[0].data}T00:00`).getDay()
  const negativo = dados.dias.find((d) => d.saldoPrevisto !== null && d.saldoPrevisto < 0)

  return (
    <>
      <Indicadores
        itens={[
          { nome: 'Entradas do mês', valor: formatarMoeda(somar((d) => d.entradas)), tom: 'sucesso' },
          { nome: 'Saídas do mês', valor: formatarMoeda(somar((d) => d.saidas)), tom: 'erro' },
          {
            nome: dados.temContas ? 'Saldo nas contas hoje' : 'Ponto de partida',
            valor: formatarMoeda(dados.saldoHoje),
            detalhe: dados.temContas
              ? 'contas bancárias ativas, sem o dinheiro do caixa'
              : 'sem conta bancária cadastrada, o saldo começa em zero',
          },
          {
            nome: 'Saldo previsto no fim do mês',
            valor: ultimo?.saldoPrevisto == null ? '-' : formatarMoeda(ultimo.saldoPrevisto),
            detalhe: negativo ? `fica negativo em ${formatarData(negativo.data)}` : undefined,
            tom: (ultimo?.saldoPrevisto ?? 0) < 0 ? 'erro' : 'neutro',
          },
        ]}
      />
      {(dados.atrasadoReceber > 0 || dados.atrasadoPagar > 0) && (
        <p className="rounded-md bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
          Vencido e ainda em aberto, fora do saldo previsto: {formatarMoeda(dados.atrasadoReceber)} a receber e{' '}
          {formatarMoeda(dados.atrasadoPagar)} a pagar.
        </p>
      )}
      <div role="region" aria-label="Calendário financeiro" tabIndex={0} className="overflow-x-auto">
        <div className="grid min-w-3xl grid-cols-7 gap-1">
          {SEMANA.map((nome) => (
            <div key={nome} className="px-2 py-1 text-sm font-semibold text-texto-suave">
              {nome}
            </div>
          ))}
          {Array.from({ length: primeiroDaSemana }, (_, i) => (
            <div key={i} />
          ))}
          {dados.dias.map((dia) => (
            <button
              key={dia.data}
              type="button"
              onClick={() => setAberto(dia)}
              aria-label={`${formatarData(dia.data)}: entradas ${formatarMoeda(dia.entradas)}, saídas ${formatarMoeda(dia.saidas)}${
                dia.saldoPrevisto === null ? '' : `, saldo previsto ${formatarMoeda(dia.saldoPrevisto)}`
              }`}
              className={`flex min-h-24 cursor-pointer flex-col items-start rounded-md border bg-superficie p-2 text-left text-xs tabular-nums hover:bg-realce ${
                dia.data === hoje ? 'border-2 border-primaria' : 'border-borda'
              }`}
            >
              <span className="text-sm font-bold">{Number(dia.data.slice(8))}</span>
              {dia.entradas > 0 && <span className="text-sucesso-texto">+ {formatarMoeda(dia.entradas)}</span>}
              {dia.saidas > 0 && <span className="text-erro-texto">- {formatarMoeda(dia.saidas)}</span>}
              {dia.saldoPrevisto !== null && (
                <span className={`mt-auto ${dia.saldoPrevisto < 0 ? 'font-bold text-erro-texto' : 'text-texto-suave'}`}>
                  saldo {formatarMoeda(dia.saldoPrevisto)}
                </span>
              )}
            </button>
          ))}
        </div>
      </div>
      {aberto && <Dia dia={aberto} aoFechar={() => setAberto(undefined)} />}
    </>
  )
}

function Dia({ dia, aoFechar }: { dia: DiaFinanceiro; aoFechar: () => void }) {
  const { pode } = useAcesso()
  return (
    <Modal aberto titulo={`Contas de ${formatarData(dia.data)}`} aoFechar={aoFechar} largura="grande">
      <Tabela
        legenda="Contas do dia"
        colunas={[
          {
            titulo: 'Tipo',
            celula: (v) =>
              pode(TIPOS[v.tipo].caminho) ? (
                <Link className="font-medium text-destaque underline" to={TIPOS[v.tipo].caminho}>
                  {TIPOS[v.tipo].nome}
                </Link>
              ) : (
                TIPOS[v.tipo].nome
              ),
          },
          { titulo: 'Descrição', celula: (v) => v.descricao },
          {
            titulo: 'Valor',
            numerica: true,
            celula: (v) => `${v.entrada ? '+' : '-'} ${formatarMoeda(v.valor)}`,
          },
          {
            titulo: 'Falta',
            numerica: true,
            celula: (v) => (v.pendente === 0 ? (v.entrada ? 'recebido' : 'pago') : formatarMoeda(v.pendente)),
          },
        ]}
        linhas={dia.vencimentos.map((v, chave) => ({ ...v, chave }))}
        chave={(v) => v.chave}
        vazio={<Vazio titulo="Nada vence neste dia" />}
      />
    </Modal>
  )
}

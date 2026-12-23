import { Copy } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { ProgressoMeta } from '../components/metas/ProgressoMeta'
import {
  Botao,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  ResultadoConsulta,
  Tabela,
  Vazio,
} from '../components/ui'
import { CLASSE_CONTROLE } from '../components/ui/controle'
import { buscarMetas, salvarMetas } from '../services/metas'
import type { AndamentoMeta, MetaFuncionario, MetasDoMes } from '../types'
import { NOME_CARGO } from '../utils/cargo'
import { dataIso, mesAnterior, nomeMes } from '../utils/datas'
import { formatarMoeda } from '../utils/formatadores'

export function Metas() {
  const [mes, setMes] = useState(() => dataIso(new Date()).slice(0, 7))
  /** Muda ao salvar, para consultar de novo e recomeçar o formulário. */
  const [versao, setVersao] = useState(0)
  const consultar = useCallback(() => buscarMetas(mes), [mes])
  const valido = /^\d{4}-(0[1-9]|1[0-2])$/.test(mes)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <Campo
          rotulo="Mês"
          type="month"
          // Sem o seletor de mês, como no Firefox, a pessoa digita.
          placeholder="AAAA-MM"
          className="max-w-xs"
          value={mes}
          erro={valido ? undefined : 'Informe o mês, como 2026-12.'}
          onChange={(evento) => setMes(evento.target.value)}
        />
      </Cartao>
      {valido && (
        <ResultadoConsulta key={versao} consultar={consultar}>
          {(metas) => (
            <Formulario key={metas.mes} metas={metas} aoSalvar={() => setVersao(versao + 1)} />
          )}
        </ResultadoConsulta>
      )}
    </div>
  )
}

const texto = (valor: number | null) => (valor === null ? '' : String(valor))
const numero = (digitado: string) => (Number(digitado) > 0 ? Number(digitado) : null)
const LOJA = 0

/** Os valores digitados, pelo id do funcionário. O da loja fica no zero. */
function valoresDe({ loja, funcionarios }: MetasDoMes): Record<number, string> {
  return {
    [LOJA]: texto(loja.valor),
    ...Object.fromEntries(funcionarios.map(({ id, valor }) => [id, texto(valor)])),
  }
}

function Formulario({ metas, aoSalvar }: { metas: MetasDoMes; aoSalvar: () => void }) {
  const [valores, setValores] = useState(() => valoresDe(metas))
  const [salvando, setSalvando] = useState(false)
  const [copiando, setCopiando] = useState(false)
  const invalido = Object.values(valores).some((valor) => Number(valor) < 0)
  const soma = metas.funcionarios.reduce((total, { id }) => total + (numero(valores[id]) ?? 0), 0)

  async function copiar() {
    setCopiando(true)
    try {
      const anterior = await buscarMetas(mesAnterior(metas.mes))
      const copiados = valoresDe(anterior)
      if (!Object.values(copiados).some(Boolean)) {
        toast.info(`Não há metas em ${nomeMes(anterior.mes)}.`)
        return
      }
      // Quem não está na lista deste mês, como quem saiu da loja, fica de fora.
      setValores((atuais) =>
        Object.fromEntries(
          Object.entries(atuais).map(([id, valor]) => [id, copiados[Number(id)] || valor]),
        ),
      )
      toast.success('Metas copiadas. Confira e salve.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setCopiando(false)
    }
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (invalido) return
    setSalvando(true)
    try {
      await salvarMetas(metas.mes, {
        loja: numero(valores[LOJA]),
        funcionarios: metas.funcionarios.map(({ id }) => ({ id, valor: numero(valores[id]) })),
      })
      toast.success('Metas salvas.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  const campoMeta = (id: number, nome: string) => (
    <input
      type="number"
      min={0}
      step={0.01}
      inputMode="decimal"
      placeholder="Sem meta"
      aria-label={`Meta: ${nome}`}
      aria-invalid={Number(valores[id]) < 0}
      style={{ width: '9rem' }}
      className={`${CLASSE_CONTROLE} text-right tabular-nums`}
      value={valores[id]}
      onChange={(evento) => setValores({ ...valores, [id]: evento.target.value })}
    />
  )

  type Linha = AndamentoMeta & Partial<MetaFuncionario> & { id: number; nome: string }
  const colunas: Coluna<Linha>[] = [
    {
      titulo: 'De quem',
      celula: ({ id, nome, cargo, ativo }) => (
        <>
          <span className="font-medium">{nome}</span>
          <span className="block text-xs text-texto-suave">
            {id === LOJA ? 'vendas de todos' : cargo && NOME_CARGO[cargo]}
          </span>
          {ativo === false && <Etiqueta tom="neutro">Inativo</Etiqueta>}
        </>
      ),
    },
    { titulo: 'Meta (R$)', celula: ({ id, nome }) => campoMeta(id, nome) },
    { titulo: 'Vendido', numerica: true, celula: ({ vendido }) => formatarMoeda(vendido) },
    {
      titulo: 'Andamento',
      celula: ({ id, nome, vendido }) => (
        <ProgressoMeta nome={nome} valor={numero(valores[id])} vendido={vendido} />
      ),
    },
  ]

  return (
    <Cartao
      titulo={`Metas de ${nomeMes(metas.mes)}`}
      acoes={
        <Botao variante="secundario" carregando={copiando} onClick={() => void copiar()}>
          <Copy aria-hidden className="size-4" /> Copiar do mês anterior
        </Botao>
      }
    >
      <form onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Tabela
          legenda="Metas do mês"
          colunas={colunas}
          linhas={[{ id: LOJA, nome: 'Loja', ...metas.loja }, ...metas.funcionarios]}
          chave={({ id }) => id}
          vazio={<Vazio titulo="Nenhum funcionário" />}
        />
        <p className="text-sm text-texto-suave">
          As metas dos funcionários somam {formatarMoeda(soma)}. Cada um vê só a própria, no
          Dashboard. O vendido desconta as devoluções e não conta as vendas canceladas.
        </p>
        {invalido && (
          <p role="alert" className="text-sm font-medium text-erro-texto">
            A meta não pode ser negativa.
          </p>
        )}
        <Botao type="submit" carregando={salvando} className="self-start">
          Salvar metas
        </Botao>
      </form>
    </Cartao>
  )
}

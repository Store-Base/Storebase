import { Calculator, Eye, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { apurarMes, excluirAjusteApuracao, incluirAjusteApuracao } from '../services/apuracao'
import type { AjusteApuracao, ApuracaoMes, ImpostoApurado, LinhaApuracao } from '../types/apuracao'
import { dataIso, nomeMes } from '../utils/datas'
import { formatarMoeda } from '../utils/formatadores'

const IMPOSTOS: [ImpostoApurado, string][] = [
  ['ICMS', 'ICMS'],
  ['ICMS_ST', 'ICMS por substituição tributária'],
  ['DIFAL', 'DIFAL e FCP'],
  ['IPI', 'IPI'],
  ['ISS', 'ISS'],
  ['PIS', 'PIS'],
  ['COFINS', 'Cofins'],
  ['CBS', 'CBS'],
  ['IBS', 'IBS'],
  ['IS', 'Imposto Seletivo'],
]

export default function Apuracao() {
  const [mes, setMes] = useState(() => dataIso(new Date()).slice(0, 7))
  const [versao, setVersao] = useState(0)
  const consultar = useCallback(
    () => (mes ? apurarMes(mes) : Promise.resolve(null)),
    // eslint-disable-next-line react-hooks/exhaustive-deps -- a versão refaz a consulta depois de gravar
    [mes, versao],
  )
  const { dados } = useConsulta(consultar)
  const recarregar = () => setVersao((atual) => atual + 1)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end justify-between gap-4">
          <Campo rotulo="Mês" type="month" value={mes} onChange={(evento) => setMes(evento.target.value)} />
          {dados && (
            <p className="text-sm">
              A recolher em {nomeMes(mes)}:{' '}
              <strong className="text-xl tabular-nums">{formatarMoeda(dados.totalRecolher)}</strong>
            </p>
          )}
        </div>
        <p className="mt-2 text-sm text-texto-suave">Simulação, sem valor fiscal.</p>
      </Cartao>
      {dados && <Resultado dados={dados} />}
      {dados && <Ajustes mes={mes} ajustes={dados.ajustes} aoMudar={recarregar} />}
    </div>
  )
}

function Resultado({ dados }: { dados: ApuracaoMes }) {
  const [aberta, setAberta] = useState<LinhaApuracao>()
  const colunas: Coluna<LinhaApuracao>[] = [
    {
      titulo: 'Imposto',
      celula: (l) => (
        <span className="flex flex-wrap items-center gap-2 font-medium">
          {l.nome}
          {l.estimativa && <Etiqueta tom="aviso">Estimativa</Etiqueta>}
          {l.noSimples && <Etiqueta tom="info">Na guia do Simples</Etiqueta>}
        </span>
      ),
    },
    { titulo: 'Débitos', numerica: true, celula: (l) => formatarMoeda(l.debitos) },
    { titulo: 'Créditos', numerica: true, celula: (l) => formatarMoeda(l.creditos) },
    { titulo: 'Saldo anterior', numerica: true, celula: (l) => formatarMoeda(l.saldoAnterior) },
    { titulo: 'A recolher', numerica: true, celula: (l) => <strong>{formatarMoeda(l.recolher)}</strong> },
    { titulo: 'Passa ao mês seguinte', numerica: true, celula: (l) => formatarMoeda(l.credorTransportar) },
    {
      titulo: 'Ações',
      celula: (l) => (
        <div className="relative">
          <BotaoIcone icone={Eye} dica="Ver a conta" alvo={l.nome} onClick={() => setAberta(l)} />
        </div>
      ),
    },
  ]
  const { irrf, csll, inss, iss } = dados.retido
  return (
    <>
      <Cartao>
        <h2 className="mb-2 text-lg font-semibold">Por imposto</h2>
        <Tabela
          legenda="Apuração por imposto"
          colunas={colunas}
          linhas={dados.linhas}
          chave={(l) => l.imposto}
          vazio={<Vazio icone={Calculator} titulo="Nada a apurar neste mês" />}
        />
        {irrf + csll + inss + iss > 0 && (
          <p className="mt-3 text-sm">
            Retido pelos clientes nas notas de serviço e fora das linhas acima: IRRF {formatarMoeda(irrf)}, CSLL{' '}
            {formatarMoeda(csll)}, INSS {formatarMoeda(inss)}, ISS {formatarMoeda(iss)}.
          </p>
        )}
        <ul className="mt-3 list-disc pl-5 text-sm text-texto-suave">
          {dados.avisos.map((aviso) => (
            <li key={aviso}>{aviso}</li>
          ))}
        </ul>
      </Cartao>
      <Modal aberto={!!aberta} titulo={`${aberta?.nome}: de onde veio`} aoFechar={() => setAberta(undefined)}>
        {aberta && (
          <dl className="flex flex-col gap-2 text-sm">
            {aberta.parcelas.map((parcela) => (
              <div key={parcela.origem + parcela.credito} className="flex justify-between gap-4">
                <dt>
                  {parcela.credito ? 'Crédito' : 'Débito'}: {parcela.origem}
                </dt>
                <dd className="tabular-nums">{formatarMoeda(parcela.valor)}</dd>
              </div>
            ))}
            <div className="flex justify-between gap-4 border-t border-borda pt-2">
              <dt>Saldo credor do mês anterior</dt>
              <dd className="tabular-nums">{formatarMoeda(aberta.saldoAnterior)}</dd>
            </div>
            <p className="text-texto-suave">
              {aberta.noSimples
                ? 'Este imposto entra na guia única do Simples Nacional: nada a recolher à parte.'
                : 'A recolher = débitos − créditos − saldo anterior. Se der negativo, o saldo passa ao mês seguinte.'}
            </p>
          </dl>
        )}
      </Modal>
    </>
  )
}

function Ajustes({ mes, ajustes, aoMudar }: { mes: string; ajustes: AjusteApuracao[]; aoMudar: () => void }) {
  const [imposto, setImposto] = useState<ImpostoApurado>('ICMS')
  const [credito, setCredito] = useState('nao')
  const [valor, setValor] = useState('')
  const [descricao, setDescricao] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const [excluindo, setExcluindo] = useState<AjusteApuracao>()
  const numero = Number(valor.trim().replace(',', '.'))

  async function incluir(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!(numero > 0) || !descricao.trim()) return
    setSalvando(true)
    try {
      await incluirAjusteApuracao({
        mes,
        imposto,
        credito: credito === 'sim',
        valor: numero,
        descricao: descricao.trim(),
      })
      toast.success('Ajuste incluído.')
      setValor('')
      setDescricao('')
      setTentou(false)
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  async function excluir(ajuste: AjusteApuracao) {
    try {
      await excluirAjusteApuracao(ajuste.id)
      toast.success('Ajuste excluído.')
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setExcluindo(undefined)
    }
  }

  const colunas: Coluna<AjusteApuracao>[] = [
    { titulo: 'Imposto', celula: (a) => IMPOSTOS.find(([id]) => id === a.imposto)?.[1] },
    { titulo: 'Tipo', celula: (a) => (a.credito ? 'Crédito' : 'Débito') },
    { titulo: 'Descrição', celula: (a) => a.descricao },
    { titulo: 'Quem', celula: (a) => a.usuario ?? 'Sistema' },
    { titulo: 'Valor', numerica: true, celula: (a) => formatarMoeda(a.valor) },
    {
      titulo: 'Ações',
      celula: (a) =>
        a.origem === 'MANUAL' && (
          <div className="relative">
            <BotaoIcone icone={Trash2} dica="Excluir" alvo={a.descricao} onClick={() => setExcluindo(a)} />
          </div>
        ),
    },
  ]

  return (
    <Cartao>
      <h2 className="mb-2 text-lg font-semibold">Ajustes do mês</h2>
      <Tabela
        legenda="Ajustes do mês"
        colunas={colunas}
        linhas={ajustes}
        chave={(a) => a.id}
        vazio={<Vazio icone={Calculator} titulo="Nenhum ajuste neste mês" />}
      />
      <form onSubmit={(evento) => void incluir(evento)} noValidate className="mt-4 flex flex-wrap items-end gap-3">
        <Selecao
          rotulo="Imposto"
          opcoes={IMPOSTOS.map(([id, nome]) => ({ valor: id, texto: nome }))}
          value={imposto}
          onChange={(evento) => setImposto(evento.target.value as ImpostoApurado)}
        />
        <Selecao
          rotulo="Tipo"
          opcoes={[
            { valor: 'nao', texto: 'Débito (soma)' },
            { valor: 'sim', texto: 'Crédito (abate)' },
          ]}
          value={credito}
          onChange={(evento) => setCredito(evento.target.value)}
        />
        <Campo
          rotulo="Valor (R$)"
          inputMode="decimal"
          value={valor}
          erro={tentou && !(numero > 0) ? 'Informe o valor.' : undefined}
          onChange={(evento) => setValor(evento.target.value)}
        />
        <Campo
          rotulo="Descrição"
          maxLength={200}
          value={descricao}
          erro={tentou && !descricao.trim() ? 'Explique o ajuste.' : undefined}
          onChange={(evento) => setDescricao(evento.target.value)}
        />
        <Botao type="submit" carregando={salvando}>
          Incluir ajuste
        </Botao>
      </form>
      <Confirmacao
        aberto={!!excluindo}
        titulo="Excluir ajuste"
        mensagem={`Excluir "${excluindo?.descricao}"?`}
        perigo
        textoConfirmar="Excluir"
        aoConfirmar={() => excluindo && void excluir(excluindo)}
        aoCancelar={() => setExcluindo(undefined)}
      />
    </Cartao>
  )
}

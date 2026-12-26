import { CreditCard, Pencil, Plus, Trash2, Undo2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { EscolherImagem } from '../components/bancos/CamposAparencia'
import { SeloBandeira } from '../components/bancos/Selo'
import {
  Abas,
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
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { opcoesDeConta } from '../services/bancos'
import {
  buscarOpcoesCartao,
  desfazerRecebimento,
  listarMaquininhas,
  listarRecebiveis,
  receberDaOperadora,
  salvarImagemBandeira,
  salvarMaquininha,
} from '../services/cartoes'
import type { Periodo } from '../types'
import type { Operadora, Recebivel, Taxa } from '../types/cartao'
import { BANDEIRAS } from '../utils/bandeiras'
import { dataIso, erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'

type Aba = 'receber' | 'maquininhas' | 'bandeiras'

export function Maquininhas() {
  const [aba, setAba] = useState<Aba>('receber')
  const opcoes = useConsulta(buscarOpcoesCartao)
  const imagem = (b: string | null) => opcoes.dados?.imagens.find((i) => i.bandeira === b)?.imagem

  return (
    <Cartao>
      <Abas
        rotulo="Maquininhas"
        ativa={aba}
        aoMudar={setAba}
        abas={[
          { id: 'receber', titulo: 'A receber', conteudo: <AReceber imagem={imagem} /> },
          { id: 'maquininhas', titulo: 'Maquininhas e taxas', conteudo: <Cadastro /> },
          {
            id: 'bandeiras',
            titulo: 'Ícones das bandeiras',
            conteudo: <Icones imagem={imagem} aoMudar={opcoes.recarregar} />,
          },
        ]}
      />
    </Cartao>
  )
}

const centavos = (linhas: Recebivel[], campo: 'bruto' | 'liquido' | 'valorTaxa') =>
  linhas.reduce((total, r) => total + Math.round(r[campo] * 100), 0) / 100

function AReceber({ imagem }: { imagem: (bandeira: string | null) => string | undefined }) {
  const [periodo, setPeriodo] = useState<Periodo>(() => ultimosDias(30))
  const [pedido, setPedido] = useState(periodo)
  const consultar = useCallback(() => listarRecebiveis(pedido), [pedido])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const { dados: contas } = useConsulta(opcoesDeConta)
  const [marcados, setMarcados] = useState<number[]>([])
  const [data, setData] = useState(() => dataIso(new Date()))
  const [contaId, setContaId] = useState('')
  const [salvando, setSalvando] = useState(false)

  const linhas = dados ?? []
  const abertos = linhas.filter((r) => !r.recebidoEm)
  const escolhidos = abertos.filter((r) => marcados.includes(r.id))
  const [hoje] = useState(() => dataIso(new Date()))
  const atrasados = abertos.filter((r) => r.dataPrevista < hoje)
  const porBandeira = [...new Set(abertos.map((r) => r.bandeira))].map((bandeira) => ({
    bandeira,
    liquido: centavos(
      abertos.filter((r) => r.bandeira === bandeira),
      'liquido',
    ),
  }))

  async function receber() {
    setSalvando(true)
    try {
      await receberDaOperadora({
        ids: escolhidos.map((r) => r.id),
        data,
        contaId: Number(contaId) || null,
      })
      toast.success('Recebimento registrado na conta.')
      setMarcados([])
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const colunas: Coluna<Recebivel>[] = [
    {
      titulo: 'Escolher',
      celula: (r) =>
        r.recebidoEm ? (
          <BotaoIcone
            icone={Undo2}
            dica="Desfazer recebimento"
            alvo={r.descricao}
            onClick={() => desfazerRecebimento(r.id).then(recarregar, () => {})}
          />
        ) : (
          <input
            type="checkbox"
            className="size-4"
            aria-label={`Escolher ${r.descricao}, parcela ${r.parcela}`}
            checked={marcados.includes(r.id)}
            onChange={(e) =>
              setMarcados(e.target.checked ? [...marcados, r.id] : marcados.filter((m) => m !== r.id))
            }
          />
        ),
    },
    { titulo: 'Previsto', celula: (r) => formatarData(r.dataPrevista) },
    { titulo: 'Maquininha', celula: (r) => r.operadora },
    {
      titulo: 'Cartão',
      celula: (r) => (
        <span className="inline-flex items-center gap-2">
          {r.modalidade === 'DEBITO' ? 'Débito' : 'Crédito'}
          <SeloBandeira bandeira={r.bandeira} imagem={imagem(r.bandeira)} />
        </span>
      ),
    },
    {
      titulo: 'Origem',
      celula: (r) => (
        <span className="block min-w-40">
          {r.descricao} ({r.parcela}/{r.parcelas})
        </span>
      ),
    },
    { titulo: 'Bruto', numerica: true, celula: (r) => formatarMoeda(r.bruto) },
    { titulo: 'Taxa', numerica: true, celula: (r) => `${formatarMoeda(r.valorTaxa)} (${r.taxa}%)` },
    { titulo: 'Líquido', numerica: true, celula: (r) => formatarMoeda(r.liquido) },
    {
      titulo: 'Situação',
      celula: (r) =>
        r.recebidoEm ? (
          <Etiqueta tom="sucesso">Recebido em {formatarData(r.recebidoEm)}</Etiqueta>
        ) : r.dataPrevista < hoje ? (
          <Etiqueta tom="aviso">Atrasado</Etiqueta>
        ) : (
          <Etiqueta>A receber</Etiqueta>
        ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <dl className="grid gap-2 text-sm sm:grid-cols-3">
        {[
          ['Líquido a receber', centavos(abertos, 'liquido')],
          ['Taxas sobre isso', centavos(abertos, 'valorTaxa')],
          ['Já passou da data', centavos(atrasados, 'liquido')],
        ].map(([rotulo, valor]) => (
          <div key={rotulo} className="rounded-md bg-rebaixado px-3 py-2">
            <dt className="text-texto-suave">{rotulo}</dt>
            <dd className="text-base font-semibold tabular-nums">{formatarMoeda(Number(valor))}</dd>
          </div>
        ))}
      </dl>
      {porBandeira.length > 0 && (
        <ul className="flex flex-wrap gap-3 text-sm" aria-label="A receber por bandeira">
          {porBandeira.map((p) => (
            <li key={p.bandeira ?? ''} className="flex items-center gap-2">
              {p.bandeira ? (
                <SeloBandeira bandeira={p.bandeira} imagem={imagem(p.bandeira)} />
              ) : (
                'Sem bandeira'
              )}
              <span className="tabular-nums">{formatarMoeda(p.liquido)}</span>
            </li>
          ))}
        </ul>
      )}
      <div className="flex flex-wrap items-end gap-3">
        <Campo rotulo="Data do depósito" type="date" value={data} onChange={(e) => setData(e.target.value)} />
        <Selecao
          rotulo="Conta"
          textoVazio="A da maquininha"
          opcoes={(contas ?? []).map((c) => ({ valor: String(c.id), texto: c.apelido }))}
          value={contaId}
          onChange={(e) => setContaId(e.target.value)}
        />
        <Botao disabled={!escolhidos.length} carregando={salvando} onClick={() => void receber()}>
          Marcar como recebido ({formatarMoeda(centavos(escolhidos, 'liquido'))})
        </Botao>
        <Botao
          variante="secundario"
          onClick={() =>
            setMarcados(abertos.filter((r) => r.dataPrevista <= data).map((r) => r.id))
          }
        >
          Marcar os previstos até a data
        </Botao>
      </div>
      <TabelaPaginada
        ajustavel
        legenda="Valores das maquininhas"
        colunas={colunas}
        linhas={linhas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={<Vazio icone={CreditCard} titulo="Nenhum valor de maquininha" />}
      />
      <div>
        <p className="mb-1 text-sm text-texto-suave">Os já recebidos aparecem pela data do pedido de venda:</p>
        <DatasPeriodo
          periodo={periodo}
          aoMudar={(novo) => {
            setPeriodo(novo)
            if (!erroPeriodo(novo)) setPedido(novo)
          }}
        />
      </div>
    </div>
  )
}

function Cadastro() {
  const { dados, carregando, recarregar } = useConsulta(listarMaquininhas)
  const [formulario, setFormulario] = useState<Operadora | 'nova'>()

  return (
    <div className="flex flex-col gap-4">
      <div className="flex justify-end">
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova maquininha
        </Botao>
      </div>
      {!dados?.length && !carregando && (
        <Vazio
          icone={CreditCard}
          titulo="Nenhuma maquininha"
          descricao="Sem maquininha, o pedido de venda no cartão segue direto para a conta escolhida em Contas bancárias."
        />
      )}
      <ul className="grid gap-3 md:grid-cols-2">
        {dados?.map((o) => (
          <li key={o.id} className="rounded-md border border-borda p-3">
            <div className="flex items-center justify-between gap-2">
              <span className="flex items-center gap-2 font-semibold">
                {o.nome}
                {o.padrao && <Etiqueta tom="info">Padrão</Etiqueta>}
                {!o.ativo && <Etiqueta>Desativada</Etiqueta>}
              </span>
              <BotaoIcone icone={Pencil} dica="Editar" alvo={o.nome} onClick={() => setFormulario(o)} />
            </div>
            <ul className="mt-2 text-sm text-texto-suave">
              {o.taxas.map((t, i) => (
                <li key={i}>
                  {t.modalidade === 'DEBITO' ? 'Débito' : `Crédito até ${t.parcelasAte}x`}
                  {t.bandeira && ` · ${BANDEIRAS.find((b) => b.codigo === t.bandeira)?.nome}`}: {t.taxa}% em{' '}
                  {t.prazoDias} dia(s){t.antecipado && ', tudo de uma vez'}
                </li>
              ))}
              {!o.taxas.length && <li>Sem taxas: débito em 1 dia e crédito em 30, sem desconto.</li>}
            </ul>
          </li>
        ))}
      </ul>
      {formulario && (
        <Formulario
          operadora={formulario === 'nova' ? undefined : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}

function Formulario({
  operadora,
  aoFechar,
  aoSalvar,
}: {
  operadora?: Operadora
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const id = useId()
  const { dados: contas } = useConsulta(opcoesDeConta)
  const [nome, setNome] = useState(operadora?.nome ?? '')
  const [contaId, setContaId] = useState(String(operadora?.contaBancariaId ?? ''))
  const [padrao, setPadrao] = useState(operadora?.padrao ?? false)
  const [ativo, setAtivo] = useState(operadora?.ativo ?? true)
  const [taxas, setTaxas] = useState<Taxa[]>(
    operadora?.taxas ?? [
      { modalidade: 'DEBITO', bandeira: null, parcelasAte: 1, taxa: 0, prazoDias: 1, antecipado: false },
      { modalidade: 'CREDITO', bandeira: null, parcelasAte: 1, taxa: 0, prazoDias: 30, antecipado: false },
    ],
  )
  const [salvando, setSalvando] = useState(false)
  const mudar = (i: number, parte: Partial<Taxa>) =>
    setTaxas(taxas.map((t, j) => (j === i ? { ...t, ...parte } : t)))

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!nome.trim()) {
      toast.error('Informe o nome.')
      return
    }
    setSalvando(true)
    try {
      await salvarMaquininha(
        { nome, contaBancariaId: Number(contaId) || null, padrao, ativo, taxas },
        operadora?.id,
      )
      toast.success('Maquininha gravada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="cheia"
      titulo={operadora ? 'Editar maquininha' : 'Nova maquininha'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={id} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={id} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <div className="grid items-start gap-4 sm:grid-cols-2">
          <Campo rotulo="Nome" required maxLength={60} value={nome} onChange={(e) => setNome(e.target.value)} />
          <Selecao
            rotulo="Deposita na conta"
            textoVazio="Escolher na hora"
            opcoes={(contas ?? []).map((c) => ({ valor: String(c.id), texto: c.apelido }))}
            value={contaId}
            onChange={(e) => setContaId(e.target.value)}
          />
          <CaixaMarcar rotulo="Usar como padrão" checked={padrao} onChange={(e) => setPadrao(e.target.checked)} />
          <CaixaMarcar rotulo="Ativa" checked={ativo} onChange={(e) => setAtivo(e.target.checked)} />
        </div>
        <fieldset className="flex flex-col gap-3">
          <legend className="text-sm font-semibold">Taxas e prazos (do seu contrato)</legend>
          {taxas.map((t, i) => (
            <div key={i} className="grid items-end gap-2 border-b border-borda pb-3 sm:grid-cols-6">
              <Selecao
                rotulo="Modalidade"
                opcoes={[
                  { valor: 'DEBITO', texto: 'Débito' },
                  { valor: 'CREDITO', texto: 'Crédito' },
                ]}
                value={t.modalidade}
                onChange={(e) => {
                  const modalidade = e.target.value as Taxa['modalidade']
                  mudar(i, { modalidade, parcelasAte: modalidade === 'DEBITO' ? 1 : t.parcelasAte })
                }}
              />
              <Selecao
                rotulo="Bandeira"
                textoVazio="Todas"
                opcoes={BANDEIRAS.map((b) => ({ valor: b.codigo, texto: b.nome }))}
                value={t.bandeira ?? ''}
                onChange={(e) => mudar(i, { bandeira: e.target.value || null })}
              />
              <Campo
                rotulo="Parcelas até"
                type="number"
                min={1}
                max={24}
                disabled={t.modalidade === 'DEBITO'}
                value={String(t.parcelasAte)}
                onChange={(e) => mudar(i, { parcelasAte: Number(e.target.value) })}
              />
              <Campo
                rotulo="Taxa (%)"
                type="number"
                min={0}
                step="0.01"
                value={String(t.taxa)}
                onChange={(e) => mudar(i, { taxa: Number(e.target.value) })}
              />
              <Campo
                rotulo="Prazo (dias)"
                type="number"
                min={0}
                value={String(t.prazoDias)}
                onChange={(e) => mudar(i, { prazoDias: Number(e.target.value) })}
              />
              <div className="flex items-center justify-between gap-1">
                <CaixaMarcar
                  rotulo="Antecipado"
                  checked={t.antecipado}
                  onChange={(e) => mudar(i, { antecipado: e.target.checked })}
                />
                <BotaoIcone
                  icone={Trash2}
                  dica="Tirar"
                  alvo={`taxa ${i + 1}`}
                  onClick={() => setTaxas(taxas.filter((_, j) => j !== i))}
                />
              </div>
            </div>
          ))}
          <div>
            <Botao
              variante="secundario"
              onClick={() =>
                setTaxas([
                  ...taxas,
                  { modalidade: 'CREDITO', bandeira: null, parcelasAte: 6, taxa: 0, prazoDias: 30, antecipado: false },
                ])
              }
            >
              <Plus aria-hidden className="size-4" /> Outra taxa
            </Botao>
          </div>
          <p className="text-sm text-texto-suave">
            Sem “Antecipado”, cada parcela cai no prazo vezes o número dela. Com ele, tudo cai no prazo
            informado.
          </p>
        </fieldset>
      </form>
    </Modal>
  )
}

function Icones({
  imagem,
  aoMudar,
}: {
  imagem: (bandeira: string | null) => string | undefined
  aoMudar: () => void
}) {
  return (
    <div className="flex flex-col gap-4">
      <p className="max-w-2xl text-sm text-texto-suave">
        O sistema desenha um selo com o nome. Se você tiver o direito de usar o ícone oficial (as marcas
        têm regras próprias), envie a imagem: ela fica só no banco de dados desta empresa.
      </p>
      <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {BANDEIRAS.map((b) => (
          <li key={b.codigo} className="flex flex-col gap-2 rounded-md border border-borda p-3">
            <SeloBandeira bandeira={b.codigo} imagem={imagem(b.codigo)} />
            <EscolherImagem
              rotulo={b.nome}
              imagem={imagem(b.codigo) ?? null}
              aoMudar={(nova) => salvarImagemBandeira(b.codigo, nova).then(aoMudar, () => {})}
            />
          </li>
        ))}
      </ul>
    </div>
  )
}

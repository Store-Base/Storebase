import { Ban, Barcode, FileDown, HandCoins, Plus, Printer, Settings2 } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { CamposDasCondicoes } from '../components/cobranca/CamposDasCondicoes'
import { type CondicoesNaTela, daTela, paraTela } from '../components/cobranca/condicoes'
import { EmitirBoletosModal } from '../components/cobranca/EmitirBoletosModal'
import { gerarPdfDosBoletos } from '../components/cobranca/pdfBoletos'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Indicadores,
  Modal,
  Selecao,
  TabelaPaginada,
  type TomEtiqueta,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { opcoesDeConta } from '../services/bancos'
import {
  buscarCondicoes,
  cancelarBoleto,
  listarBoletos,
  receberBoleto,
  salvarCondicoes,
} from '../services/cobranca'
import type { Boleto, SituacaoBoleto } from '../types/cobranca'
import { combinaComBusca } from '../utils/busca'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const SITUACAO_BOLETO: Record<SituacaoBoleto, { texto: string; tom: TomEtiqueta }> = {
  EMITIDO: { texto: 'Em aberto', tom: 'info' },
  VENCIDO: { texto: 'Vencido', tom: 'erro' },
  PAGO: { texto: 'Pago', tom: 'sucesso' },
  ESTORNADO: { texto: 'Baixa estornada', tom: 'aviso' },
  CANCELADO: { texto: 'Cancelado', tom: 'neutro' },
  ENCERRADO: { texto: 'Parcela já quitada ou cancelada', tom: 'neutro' },
}

const FILTROS = [
  { valor: 'abertos', texto: 'Em aberto e vencidos' },
  { valor: 'PAGO', texto: 'Pagos' },
  { valor: '', texto: 'Todos' },
]

const aberto = ({ situacao }: Boleto) => situacao === 'EMITIDO' || situacao === 'VENCIDO'
const somar = (boletos: Boleto[]) =>
  boletos.reduce((soma, b) => soma + Math.round(b.aPagar * 100), 0) / 100

export function Boletos() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarBoletos)
  const [busca, setBusca] = useState('')
  const [filtro, setFiltro] = useState('abertos')
  const [emitindo, setEmitindo] = useState(false)
  const [configurando, setConfigurando] = useState(false)
  const [aReceber, setAReceber] = useState<Boleto>()
  const [aCancelar, setACancelar] = useState<Boleto>()
  const [ocupado, setOcupado] = useState(false)
  const boletos = dados ?? []
  const abertos = boletos.filter(aberto)
  const vencidos = abertos.filter((b) => b.situacao === 'VENCIDO')
  const encontrados = boletos.filter(
    (b) =>
      (filtro === '' || (filtro === 'abertos' ? aberto(b) : b.situacao === filtro)) &&
      combinaComBusca(busca, b.nossoNumero, [b.cliente, b.descricao]),
  )

  async function cancelar(boleto: Boleto) {
    setOcupado(true)
    try {
      await cancelarBoleto(boleto.id)
      toast.success('Boleto cancelado. A parcela continua em aberto.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setOcupado(false)
    }
  }

  const colunas: Coluna<Boleto>[] = [
    { titulo: 'Nosso número', numerica: true, celula: ({ nossoNumero }) => nossoNumero },
    { titulo: 'Vencimento', celula: ({ vencimento }) => formatarData(vencimento) },
    { titulo: 'Cliente', celula: ({ cliente }) => <span className="font-medium">{cliente}</span> },
    { titulo: 'Parcela', celula: ({ descricao }) => descricao },
    { titulo: 'Conta', celula: ({ conta }) => conta },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'A pagar hoje',
      numerica: true,
      celula: (b) => (aberto(b) ? formatarMoeda(b.aPagar) : ''),
    },
    {
      titulo: 'Situação',
      celula: ({ situacao, pagoEm }) => (
        <>
          <Etiqueta tom={SITUACAO_BOLETO[situacao].tom}>{SITUACAO_BOLETO[situacao].texto}</Etiqueta>
          {situacao === 'PAGO' && pagoEm && (
            <span className="block text-texto-suave">em {formatarData(pagoEm)}</span>
          )}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: (boleto) => {
        const alvo = `boleto ${boleto.nossoNumero} de ${boleto.cliente}`
        return (
          <div className="flex gap-1">
            <BotaoIcone
              icone={FileDown}
              dica="Baixar PDF"
              alvo={alvo}
              onClick={() => gerarPdfDosBoletos([boleto])}
            />
            <BotaoIcone
              icone={Printer}
              dica="Imprimir"
              alvo={alvo}
              onClick={() => gerarPdfDosBoletos([boleto], true)}
            />
            {aberto(boleto) && (
              <>
                <BotaoIcone
                  icone={HandCoins}
                  dica="Dar baixa"
                  alvo={alvo}
                  onClick={() => setAReceber(boleto)}
                />
                <BotaoIcone
                  icone={Ban}
                  dica="Cancelar boleto"
                  alvo={alvo}
                  onClick={() => setACancelar(boleto)}
                />
              </>
            )}
          </div>
        )
      },
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <p role="note" className="rounded-md bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
        Simulação, sem valor para pagamento: o banco é fictício, o código de barras é inválido e
        todo boleto sai marcado “SIMULAÇÃO, NÃO PAGAR”.
      </p>
      <Indicadores
        itens={[
          { nome: 'Em aberto', valor: formatarMoeda(somar(abertos)), detalhe: `${abertos.length} boleto(s), com multa, juros e desconto de hoje` },
          { nome: 'Vencidos', valor: formatarMoeda(somar(vencidos)), detalhe: `${vencidos.length} boleto(s)`, tom: vencidos.length ? 'erro' : 'neutro' },
        ]}
      />
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-4">
          <div className="min-w-60 flex-1">
            <Campo
              rotulo="Buscar"
              type="search"
              placeholder="Cliente, parcela ou nosso número"
              value={busca}
              onChange={(evento) => setBusca(evento.target.value)}
            />
          </div>
          <Selecao
            rotulo="Situação"
            opcoes={FILTROS}
            value={filtro}
            onChange={(evento) => setFiltro(evento.target.value)}
          />
          <Botao variante="secundario" onClick={() => setConfigurando(true)}>
            <Settings2 aria-hidden className="size-4" /> Condições padrão
          </Botao>
          <Botao
            variante="secundario"
            disabled={!encontrados.some(aberto)}
            onClick={() => gerarPdfDosBoletos(encontrados.filter(aberto))}
          >
            <FileDown aria-hidden className="size-4" /> PDF dos abertos
          </Botao>
          <Botao onClick={() => setEmitindo(true)}>
            <Plus aria-hidden className="size-4" /> Emitir boleto
          </Botao>
        </div>
        <TabelaPaginada
          ajustavel
          key={`${filtro}|${busca}`}
          legenda="Boletos"
          colunas={colunas}
          linhas={encontrados}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={
            <Vazio
              icone={Barcode}
              titulo={falhou ? 'Não foi possível carregar' : 'Nenhum boleto nesta situação'}
            />
          }
        />
      </Cartao>

      {emitindo && (
        <EmitirBoletosModal
          aoFechar={() => setEmitindo(false)}
          aoEmitir={() => {
            setEmitindo(false)
            recarregar()
          }}
        />
      )}
      {configurando && <Condicoes aoFechar={() => setConfigurando(false)} />}
      {aReceber && (
        <Receber
          boleto={aReceber}
          aoFechar={() => setAReceber(undefined)}
          aoReceber={() => {
            setAReceber(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar boleto"
        mensagem={`O boleto ${aCancelar?.nossoNumero} deixa de valer. A parcela continua em aberto e pode ganhar outro.`}
        textoConfirmar="Cancelar boleto"
        perigo
        carregando={ocupado}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void cancelar(aCancelar)}
      />
    </div>
  )
}

function Condicoes({ aoFechar }: { aoFechar: () => void }) {
  const idForm = useId()
  const { dados } = useConsulta(buscarCondicoes)
  const [alteradas, setAlteradas] = useState<CondicoesNaTela>()
  const [salvando, setSalvando] = useState(false)
  const condicoes = alteradas ?? (dados ? paraTela(dados) : undefined)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!condicoes) return
    setSalvando(true)
    try {
      await salvarCondicoes(daTela(condicoes))
      toast.success('Condições gravadas.')
      aoFechar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Condições padrão do boleto"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          Valem para os próximos boletos. Os já emitidos não mudam.
        </p>
        {condicoes && <CamposDasCondicoes valor={condicoes} aoMudar={setAlteradas} />}
      </form>
    </Modal>
  )
}

function Receber({
  boleto,
  aoFechar,
  aoReceber,
}: {
  boleto: Boleto
  aoFechar: () => void
  aoReceber: () => void
}) {
  const idForm = useId()
  const { dados: contas } = useConsulta(opcoesDeConta)
  const [contaBancariaId, setContaBancariaId] = useState(String(boleto.contaBancariaId))
  const [juros, setJuros] = useState((boleto.multaHoje + boleto.jurosHoje).toFixed(2))
  const [desconto, setDesconto] = useState(boleto.descontoHoje.toFixed(2))
  const [salvando, setSalvando] = useState(false)
  // O que a parcela ainda deve entra no "a pagar" junto da multa, dos juros e do desconto de hoje.
  const principal = boleto.aPagar - boleto.multaHoje - boleto.jurosHoje + boleto.descontoHoje
  const total = principal + (Number(juros) || 0) - (Number(desconto) || 0)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (total < 0 || Number(juros) < 0 || Number(desconto) < 0) return
    setSalvando(true)
    try {
      await receberBoleto(boleto.id, {
        juros: Number(juros) || 0,
        desconto: Number(desconto) || 0,
        contaBancariaId: Number(contaBancariaId),
      })
      toast.success('Boleto baixado. O valor entrou na conta.')
      aoReceber()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Baixa do boleto ${boleto.nossoNumero}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Receber {formatarMoeda(Math.max(total, 0))}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <p className="text-sm sm:col-span-2">
          <span className="font-medium">{boleto.cliente}</span>, {boleto.descricao}, vencimento{' '}
          {formatarData(boleto.vencimento)}.
        </p>
        <div className="sm:col-span-2">
          <Selecao
            rotulo="Entra na conta"
            opcoes={(contas ?? []).map((c) => ({ valor: String(c.id), texto: c.apelido }))}
            value={contaBancariaId}
            onChange={(evento) => setContaBancariaId(evento.target.value)}
          />
        </div>
        <Campo
          rotulo="Multa e juros (R$)"
          type="number"
          step="0.01"
          min={0}
          inputMode="decimal"
          value={juros}
          onChange={(evento) => setJuros(evento.target.value)}
        />
        <Campo
          rotulo="Desconto (R$)"
          type="number"
          step="0.01"
          min={0}
          inputMode="decimal"
          value={desconto}
          onChange={(evento) => setDesconto(evento.target.value)}
          erro={total < 0 ? 'Maior que o valor.' : undefined}
        />
      </form>
    </Modal>
  )
}

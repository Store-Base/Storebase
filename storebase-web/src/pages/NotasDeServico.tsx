import { Eye, FilePlus2, FileText } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { CampoCliente, type ClienteEscolhido } from '../components/clientes/CampoCliente'
import { LinhasDeServico } from '../components/notas/LinhasDeServico'
import { itemDe, type LinhaServico, linhasValidas, totalDosServicos } from '../utils/linhaServico'
import { NfseEmitida } from '../components/notas/NfseEmitida'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  DatasPeriodo,
  Etiqueta,
  Modal,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { emitirNfseDaOrdem, emitirNfseManual, listarNfse, ordensSemNfse } from '../services/nfse'
import type { NotaServico, OrdemSemNota } from '../types'
import { dataIso } from '../utils/datas'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'

export function NotasDeServico() {
  const [periodo, setPeriodo] = useState(() => {
    const hoje = new Date()
    return { dataInicio: dataIso(new Date(hoje.getFullYear(), hoje.getMonth(), 1)), dataFim: dataIso(hoje) }
  })
  const [versao, setVersao] = useState(0)
  const [aberta, setAberta] = useState<NotaServico>()
  const [manual, setManual] = useState(false)
  const [emitindo, setEmitindo] = useState<number>()
  const consultar = useCallback(
    () =>
      Promise.all([listarNfse(periodo.dataInicio, periodo.dataFim), ordensSemNfse()]).then(
        ([notas, pendentes]) => ({ notas, pendentes, versao }),
      ),
    [periodo, versao],
  )
  const { ultimosDados, carregando, falhou } = useConsulta(consultar)
  const mudou = () => setVersao((v) => v + 1)

  async function emitir(ordemId: number) {
    setEmitindo(ordemId)
    try {
      await emitirNfseDaOrdem(ordemId)
      toast.success('NFS-e emitida em simulação.')
      mudou()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setEmitindo(undefined)
    }
  }

  const pendentes: Coluna<OrdemSemNota>[] = [
    { titulo: 'Ordem', celula: ({ ordemId }) => <span className="tabular-nums">{formatarCodigo(ordemId)}</span> },
    { titulo: 'Entregue em', celula: ({ entregueEm }) => formatarData(entregueEm) },
    { titulo: 'Cliente', celula: ({ cliente }) => cliente },
    { titulo: 'Equipamento', celula: ({ equipamento }) => equipamento },
    { titulo: 'Mão de obra', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Ações',
      celula: ({ ordemId }) => (
        <Botao variante="secundario" carregando={emitindo === ordemId} onClick={() => void emitir(ordemId)}>
          <FileText aria-hidden className="size-4" /> Emitir NFS-e
        </Botao>
      ),
    },
  ]

  const emitidas: Coluna<NotaServico>[] = [
    { titulo: 'Data', celula: ({ emitidaEm }) => formatarData(emitidaEm) },
    { titulo: 'Número', celula: ({ numero }) => numero },
    { titulo: 'Cliente', celula: ({ cliente }) => <span className="font-medium">{cliente}</span> },
    { titulo: 'Origem', celula: ({ ordemId }) => (ordemId ? `OS ${formatarCodigo(ordemId)}` : 'Manual') },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    { titulo: 'ISS', numerica: true, celula: ({ valorIss }) => formatarMoeda(valorIss) },
    { titulo: 'Retido', numerica: true, celula: ({ valor, liquido }) => formatarMoeda(valor - liquido) },
    { titulo: 'Líquido', numerica: true, celula: ({ liquido }) => formatarMoeda(liquido) },
    {
      titulo: 'Situação',
      celula: ({ canceladaEm }) =>
        canceladaEm ? <Etiqueta tom="erro">Cancelada</Etiqueta> : <Etiqueta tom="sucesso">Válida</Etiqueta>,
    },
    {
      titulo: 'Ações',
      celula: (nota) => <BotaoIcone icone={Eye} dica="Abrir" alvo={`NFS-e ${nota.numero}`} onClick={() => setAberta(nota)} />,
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
          <h2 className="text-lg font-semibold">Ordens entregues sem NFS-e</h2>
          <Botao onClick={() => setManual(true)}>
            <FilePlus2 aria-hidden className="size-4" /> NFS-e manual
          </Botao>
        </div>
        <TabelaPaginada
          legenda="Ordens sem NFS-e"
          colunas={pendentes}
          linhas={ultimosDados?.pendentes ?? []}
          chave={({ ordemId }) => ordemId}
          carregando={carregando && !ultimosDados}
          vazio={<Vazio titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma ordem esperando nota'} />}
        />
      </Cartao>
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-4">
          <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
        </div>
        <TabelaPaginada
          ajustavel
          legenda="NFS-e emitidas"
          colunas={emitidas}
          linhas={ultimosDados?.notas ?? []}
          chave={({ id }) => id}
          carregando={carregando && !ultimosDados}
          vazio={<Vazio icone={FileText} titulo="Nenhuma NFS-e no período" />}
        />
      </Cartao>
      {aberta && (
        <Modal aberto titulo={`NFS-e ${aberta.numero}`} aoFechar={() => setAberta(undefined)}>
          <NfseEmitida
            nota={aberta}
            aoMudar={() => {
              setAberta(undefined)
              mudou()
            }}
          />
        </Modal>
      )}
      {manual && (
        <NfseManual
          aoFechar={() => setManual(false)}
          aoEmitir={() => {
            setManual(false)
            mudou()
          }}
        />
      )}
    </div>
  )
}

function NfseManual({ aoFechar, aoEmitir }: { aoFechar: () => void; aoEmitir: () => void }) {
  const idForm = useId()
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(null)
  const [linhas, setLinhas] = useState<LinhaServico[]>([])
  const [gerarConta, setGerarConta] = useState(true)
  const [vencimento, setVencimento] = useState('')
  const [emitindo, setEmitindo] = useState(false)
  const pronta = !!cliente && linhas.length > 0 && linhasValidas(linhas)

  async function emitir(evento: FormEvent) {
    evento.preventDefault()
    if (!pronta) return
    setEmitindo(true)
    try {
      await emitirNfseManual({
        clienteId: cliente.id,
        servicos: linhas.map(itemDe),
        gerarConta,
        vencimento: vencimento || null,
      })
      toast.success('NFS-e emitida em simulação.')
      aoEmitir()
    } catch {
      setEmitindo(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo="NFS-e manual"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={emitindo} disabled={!pronta}>
            Emitir NFS-e
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={emitir} className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          Nota simulada, sem valor fiscal. Para o serviço de uma ordem, emita pela própria ordem.
        </p>
        <CampoCliente cliente={cliente} aoMudar={setCliente} required />
        <LinhasDeServico linhas={linhas} aoMudar={setLinhas} />
        <CaixaMarcar
          rotulo="Gerar conta a receber"
          dica="Desmarque se o dinheiro já foi lançado, para não contar duas vezes."
          checked={gerarConta}
          onChange={(e) => setGerarConta(e.target.checked)}
        />
        {gerarConta && (
          <Campo rotulo="Vencimento" type="date" dica="Sem data, vence hoje." value={vencimento} onChange={(e) => setVencimento(e.target.value)} />
        )}
        <p className="text-right text-lg font-semibold">Total {formatarMoeda(totalDosServicos(linhas))}</p>
      </form>
    </Modal>
  )
}

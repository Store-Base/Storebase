import { FileCheck2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { emitirNfce } from '../../services/nfce'
import { emitirNfeDe, revisarNota } from '../../services/notas'
import type { VendaSemNota } from '../../types'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { Botao, Etiqueta, Modal, type TomEtiqueta } from '../ui'

type Situacao = 'CONFERINDO' | 'PRONTA' | 'IMPEDIDA' | 'EMITINDO' | 'EMITIDA' | 'FALHOU'

interface Linha {
  venda: VendaSemNota
  situacao: Situacao
  detalhe: string
}

const ETIQUETA: Record<Situacao, [string, TomEtiqueta]> = {
  CONFERINDO: ['Conferindo', 'info'],
  PRONTA: ['Pronta', 'info'],
  IMPEDIDA: ['Não vai', 'aviso'],
  EMITINDO: ['Emitindo', 'info'],
  EMITIDA: ['Emitida', 'sucesso'],
  FALHOU: ['Falhou', 'erro'],
}

const motivo = (erro: unknown) => (erro instanceof Error ? erro.message : 'Erro inesperado.')

/** Revisa todos os pedidos primeiro e emite os que podem, um por um: uma falha não para os outros. */
export function EmitirVariasModal({
  modelo,
  vendas,
  aoFechar,
}: {
  modelo: 55 | 65
  vendas: VendaSemNota[]
  aoFechar: () => void
}) {
  const nome = modelo === 55 ? 'NF-e' : 'NFC-e'
  const [linhas, setLinhas] = useState<Linha[]>(() =>
    vendas.map((venda) => ({ venda, situacao: 'CONFERINDO', detalhe: '' })),
  )
  const [emitindo, setEmitindo] = useState(false)

  const mudar = (id: number, situacao: Situacao, detalhe: string) =>
    setLinhas((antes) => antes.map((l) => (l.venda.id === id ? { ...l, situacao, detalhe } : l)))

  useEffect(() => {
    let parado = false
    async function revisar() {
      for (const venda of vendas) {
        if (parado) return
        if (modelo === 55 && venda.clienteId === null) {
          mudar(venda.id, 'IMPEDIDA', 'Sem cliente: a NF-e precisa de destinatário. Emita pelo "Importar".')
          continue
        }
        try {
          const pendencias = await revisarNota(venda.id, modelo)
          if (parado) return
          const erros = pendencias.filter((p) => p.erro)
          const texto = (erros.length ? erros : pendencias).map((p) => p.mensagem).join(' ')
          mudar(venda.id, erros.length ? 'IMPEDIDA' : 'PRONTA', texto)
        } catch (erro) {
          mudar(venda.id, 'IMPEDIDA', motivo(erro))
        }
      }
    }
    void revisar()
    return () => {
      parado = true
    }
  }, [vendas, modelo])

  async function emitir() {
    setEmitindo(true)
    for (const { venda } of linhas.filter((l) => l.situacao === 'PRONTA')) {
      mudar(venda.id, 'EMITINDO', '')
      try {
        const nota =
          modelo === 55
            ? await emitirNfeDe('vendas', venda.id, { transporte: { modalidade: 9 } }, true)
            : await emitirNfce(venda.id, true)
        mudar(venda.id, 'EMITIDA', `Número ${nota.numero}`)
      } catch (erro) {
        mudar(venda.id, 'FALHOU', motivo(erro))
      }
    }
    setEmitindo(false)
  }

  const quantas = (situacao: Situacao) => linhas.filter((l) => l.situacao === situacao).length
  const prontas = quantas('PRONTA')
  const conferindo = quantas('CONFERINDO') > 0

  return (
    <Modal
      aberto
      titulo={`Emitir várias ${nome}`}
      // Fechar no meio deixaria notas saindo sem ninguém ver o resultado.
      aoFechar={() => !emitindo && aoFechar()}
      rodape={
        <>
          <Botao variante="secundario" disabled={emitindo} onClick={aoFechar}>
            Fechar
          </Botao>
          <Botao carregando={emitindo} disabled={conferindo || prontas === 0} onClick={() => void emitir()}>
            <FileCheck2 aria-hidden className="size-4" /> Emitir {prontas}
          </Botao>
        </>
      }
    >
      <p role="status" className="mb-3 text-sm">
        {quantas('EMITIDA')} emitida(s), {quantas('FALHOU')} com falha, {quantas('IMPEDIDA')} fora por pendência.
        {modelo === 55 && ' Sai sem frete e como venda com entrega; para outro caso, emita pelo "Importar".'}
      </p>
      <ul className="max-h-96 divide-y divide-borda overflow-y-auto text-sm">
        {linhas.map(({ venda, situacao, detalhe }) => (
          <li key={venda.id} className="flex items-start justify-between gap-3 py-2">
            <span>
              <span className="font-medium tabular-nums">{formatarCodigo(venda.id)}</span> {venda.cliente ?? 'Avulso'},{' '}
              {formatarMoeda(venda.valor)}
              {detalhe && <span className="block text-texto-suave">{detalhe}</span>}
            </span>
            <Etiqueta tom={ETIQUETA[situacao][1]}>{ETIQUETA[situacao][0]}</Etiqueta>
          </li>
        ))}
      </ul>
    </Modal>
  )
}

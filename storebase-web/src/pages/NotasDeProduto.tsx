import { FileInput, FilePlus2, FileStack } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { EmitirVariasModal } from '../components/notas/EmitirVariasModal'
import { NfeDaVenda } from '../components/notas/NfeDaVenda'
import { NotaManualModal } from '../components/notas/NotaManualModal'
import { NfceDaVenda } from '../components/vendas/NfceDaVenda'
import { Botao, Campo, Cartao, type Coluna, Modal, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { vendasSemNota } from '../services/notas'
import type { VendaSemNota } from '../types'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
import { Notas } from './CentralNotas'

/** As telas de NF-e e de NFC-e: importar um pedido de venda, preencher à mão e ver as emitidas. */
export function NotasDeProduto() {
  const modelo = useLocation().pathname === '/notas/nfe' ? 55 : 65
  // A chave zera o que estava aberto ao trocar de uma tela para a outra.
  return <Tela key={modelo} modelo={modelo} />
}

function Tela({ modelo }: { modelo: 55 | 65 }) {
  const nome = modelo === 55 ? 'NF-e' : 'NFC-e'
  const [busca, setBusca] = useState('')
  const [importada, setImportada] = useState<VendaSemNota>()
  const [manual, setManual] = useState(false)
  const [versao, setVersao] = useState(0)
  const [marcadas, setMarcadas] = useState<number[]>([])
  const [lote, setLote] = useState<VendaSemNota[]>()
  const consultar = useCallback(
    () => vendasSemNota(modelo, busca).then((vendas) => ({ vendas, versao })),
    [modelo, busca, versao],
  )
  const { ultimosDados, carregando, falhou } = useConsulta(consultar)
  const mudou = () => setVersao((v) => v + 1)
  const vendas = ultimosDados?.vendas ?? []
  // Pedido marcado que saiu da busca não é emitido sem aparecer.
  const escolhidas = vendas.filter(({ id }) => marcadas.includes(id))
  const todas = vendas.length > 0 && escolhidas.length === vendas.length

  const colunas: Coluna<VendaSemNota>[] = [
    {
      titulo: 'Marcar',
      celula: ({ id }) => (
        <input
          type="checkbox"
          className="size-4 accent-primaria"
          aria-label={`Marcar o pedido ${formatarCodigo(id)}`}
          checked={marcadas.includes(id)}
          onChange={(e) => setMarcadas(e.target.checked ? [...marcadas, id] : marcadas.filter((outro) => outro !== id))}
        />
      ),
    },
    { titulo: 'Pedido', celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span> },
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    { titulo: 'Cliente', celula: ({ cliente }) => cliente ?? 'Avulso' },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Ações',
      celula: (venda) => (
        <Botao variante="secundario" onClick={() => setImportada(venda)}>
          <FileInput aria-hidden className="size-4" /> Importar
        </Botao>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end justify-between gap-4">
          <div className="min-w-60 flex-1">
            <h2 className="mb-2 text-lg font-semibold">Pedidos de venda sem nota</h2>
            <Campo
              rotulo="Buscar"
              type="search"
              placeholder="Número do pedido ou cliente"
              value={busca}
              onChange={(e) => setBusca(e.target.value)}
            />
          </div>
          <Botao
            variante="secundario"
            disabled={vendas.length === 0}
            onClick={() => setMarcadas(todas ? [] : vendas.map(({ id }) => id))}
          >
            {todas ? 'Desmarcar todos' : `Marcar todos (${vendas.length})`}
          </Botao>
          <Botao variante="secundario" disabled={escolhidas.length === 0} onClick={() => setLote(escolhidas)}>
            <FileStack aria-hidden className="size-4" /> Emitir várias ({escolhidas.length})
          </Botao>
          <Botao onClick={() => setManual(true)}>
            <FilePlus2 aria-hidden className="size-4" /> {nome} manual
          </Botao>
        </div>
        <TabelaPaginada
          key={busca}
          legenda={`Pedidos de venda sem ${nome}`}
          colunas={colunas}
          linhas={vendas}
          chave={({ id }) => id}
          carregando={carregando && !ultimosDados}
          vazio={<Vazio titulo={falhou ? 'Não foi possível carregar os pedidos' : 'Nenhum pedido esperando nota'} />}
        />
      </Cartao>
      <Notas key={versao} origem={modelo === 55 ? 'NFE' : 'NFCE'} />
      {importada && (
        <Modal
          aberto
          titulo={`${nome} do pedido de venda ${formatarCodigo(importada.id)}`}
          aoFechar={() => {
            setImportada(undefined)
            mudou()
          }}
        >
          {modelo === 55 ? (
            <NfeDaVenda
              vendaId={importada.id}
              cancelada={false}
              semCliente={importada.clienteId === null}
              temCupom={false}
              aoMudar={mudou}
            />
          ) : (
            <NfceDaVenda vendaId={importada.id} cancelada={false} aoMudar={mudou} />
          )}
        </Modal>
      )}
      {lote && (
        <EmitirVariasModal
          modelo={modelo}
          vendas={lote}
          aoFechar={() => {
            setLote(undefined)
            setMarcadas([])
            mudou()
          }}
        />
      )}
      {manual && (
        <NotaManualModal
          modelo={modelo}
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

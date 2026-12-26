import { Printer, Truck } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Botao, Campo, CaixaMarcar, Carregando, Cartao, Selecao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useLocal } from '../hooks/useLocal'
import { useParametro } from '../hooks/useParametro'
import { buscarModeloDocumento } from '../services/modeloDocumento'
import { listarDestinatarios } from '../services/recursos'
import { formatarCodigo, formatarData } from '../utils/formatadores'
import { imprimirOuBaixar } from '../utils/imprimir'
import { enderecoDe, type FormatoEnvio, gerarEtiquetasDeEnvio } from '../utils/pdf/envio'

const CHAVE_FORMATO = 'storebase.etiqueta-envio'

export function EtiquetasEnvio() {
  const venda = Number(useParametro('venda')) || undefined
  const consultar = useCallback(
    () => Promise.all([listarDestinatarios(venda), buscarModeloDocumento()]),
    [venda],
  )
  const { dados } = useConsulta(consultar)
  const [marcados, setMarcados] = useState<number[]>(venda ? [venda] : [])
  const [busca, setBusca] = useState('')
  const [volumes, setVolumes] = useState('1')
  const [formato, setFormato] = useState<FormatoEnvio>(
    () => (localStorage.getItem(CHAVE_FORMATO) === 'A4' ? 'A4' : '10x15'),
  )
  const { empresas, empresaId } = useLocal()
  if (!dados) return <Carregando />
  const [destinatarios, { modelo }] = dados
  // Como no comprovante: sem nome personalizado, vale o da empresa.
  const remetente = { nome: modelo.nome || (empresas.find(({ id }) => id === empresaId)?.nome ?? ''), dados: modelo.dados }

  const termo = busca.trim().toLowerCase()
  const visiveis = destinatarios.filter(
    (d) => !termo || d.cliente.toLowerCase().includes(termo) || formatarCodigo(d.vendaId).includes(termo),
  )
  const escolhidos = destinatarios.filter((d) => marcados.includes(d.vendaId))
  const quantos = Math.min(99, Math.max(1, Number(volumes) || 1))

  const gerar = (imprimir: boolean) =>
    imprimirOuBaixar(
      async () => gerarEtiquetasDeEnvio(escolhidos, quantos, formato, remetente),
      'etiquetas-de-envio',
      imprimir,
    )

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-52 flex-1">
            <Campo rotulo="Buscar" type="search" placeholder="Cliente ou número do pedido" value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          <div className="w-32">
            <Campo rotulo="Volumes por pedido" type="number" min={1} max={99} value={volumes} onChange={(e) => setVolumes(e.target.value)} />
          </div>
          <Selecao
            rotulo="Papel"
            opcoes={[
              { valor: '10x15', texto: 'Etiqueta 10 x 15 cm' },
              { valor: 'A4', texto: 'A4 com 4 por folha' },
            ]}
            value={formato}
            onChange={(e) => {
              setFormato(e.target.value as FormatoEnvio)
              localStorage.setItem(CHAVE_FORMATO, e.target.value)
            }}
          />
          <Botao disabled={escolhidos.length === 0} onClick={() => void gerar(true)}>
            <Printer aria-hidden className="size-4" /> Imprimir ({escolhidos.length * quantos})
          </Botao>
          <Botao variante="secundario" disabled={escolhidos.length === 0} onClick={() => void gerar(false)}>
            Baixar PDF
          </Botao>
        </div>
        <p className="mt-2 text-sm text-texto-suave">
          O remetente são o nome e os dados da loja que saem no comprovante.
        </p>
      </Cartao>
      <Cartao titulo="Pedidos com cliente">
        {visiveis.length === 0 ? (
          <Vazio titulo="Nenhum pedido" icone={Truck} />
        ) : (
          <ul className="divide-y divide-borda">
            {visiveis.map((d) => {
              const endereco = enderecoDe(d).join(' · ')
              return (
                <li key={d.vendaId} className="py-2">
                  <CaixaMarcar
                    rotulo={`${formatarCodigo(d.vendaId)} · ${d.cliente} · ${formatarData(d.data)}`}
                    dica={endereco || 'Sem endereço no cadastro do cliente.'}
                    checked={marcados.includes(d.vendaId)}
                    disabled={!endereco}
                    onChange={(e) =>
                      setMarcados((a) => (e.target.checked ? [...a, d.vendaId] : a.filter((id) => id !== d.vendaId)))
                    }
                  />
                </li>
              )
            })}
          </ul>
        )}
      </Cartao>
    </div>
  )
}

import { useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarFornecedores } from '../../services/fornecedores'
import { listarSugestoes, registrarPedidoCompra } from '../../services/pedidosCompra'
import type { SugestaoCompra } from '../../types'
import { quantidadeSugerida } from '../../utils/compras'
import { formatarMoeda } from '../../utils/formatadores'
import { EtiquetaSituacao } from '../estoque/EtiquetaSituacao'
import { Botao, Campo, Cartao, type Coluna, Tabela, Vazio } from '../ui'
import { CLASSE_CONTROLE } from '../ui/controle'
import { lerQuantidade, quantidadeValida } from '../../utils/quantidade'

/** O que a pessoa mudou numa linha. O que não mudou segue a sugestão. */
interface Ajuste {
  marcado?: boolean
  quantidade?: string
  fornecedorId?: string
}

export function SugestaoDeCompra({
  produtoEscolhido,
  aoVoltar,
  aoGerar,
}: {
  /** Vindo do Estoque por um produto: só ele começa marcado. */
  produtoEscolhido?: number
  aoVoltar: () => void
  aoGerar: () => void
}) {
  const { dados, carregando, falhou } = useConsulta(listarSugestoes)
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  const ativos = (fornecedores ?? []).filter(({ ativo }) => ativo)
  const [vezes, setVezes] = useState('2')
  const [ajustes, setAjustes] = useState<Record<number, Ajuste>>({})
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const linhas = (dados ?? []).map((sugestao) => {
    const ajuste = ajustes[sugestao.produtoId] ?? {}
    const sugerida = quantidadeSugerida(sugestao, Number(vezes) || 1)
    const quantidade = ajuste.quantidade ?? String(sugerida)
    return {
      ...sugestao,
      quantidadeAPedir: quantidade,
      fornecedorEscolhido: ajuste.fornecedorId ?? String(sugestao.fornecedorId ?? ''),
      // De saída, o que está crítico e ainda não foi pedido.
      marcado:
        ajuste.marcado ??
        (produtoEscolhido
          ? sugestao.produtoId === produtoEscolhido
          : sugestao.situacao === 'CRITICO' && sugerida > 0),
    }
  })
  type Linha = (typeof linhas)[number]
  const marcadas = linhas.filter(({ marcado }) => marcado)
  const valida = ({ quantidadeAPedir, fornecedorEscolhido }: Linha) =>
    fornecedorEscolhido !== '' &&
    quantidadeValida(quantidadeAPedir)
  const fornecedoresMarcados = [...new Set(marcadas.map((linha) => linha.fornecedorEscolhido))]
  const total = marcadas.reduce((soma, linha) => soma + (lerQuantidade(linha.quantidadeAPedir) || 0) * linha.custo, 0)

  function ajustar({ produtoId }: SugestaoCompra, ajuste: Ajuste) {
    setAjustes((atuais) => ({ ...atuais, [produtoId]: { ...atuais[produtoId], ...ajuste } }))
  }

  async function gerar() {
    setTentou(true)
    if (marcadas.length === 0 || !marcadas.every(valida)) {
      toast.warning('Marque os produtos e informe quantidade e fornecedor de cada um.')
      return
    }
    setSalvando(true)
    let criados = 0
    try {
      // Um pedido por fornecedor.
      for (const fornecedorId of fornecedoresMarcados) {
        const doFornecedor = marcadas.filter((linha) => linha.fornecedorEscolhido === fornecedorId)
        await registrarPedidoCompra({
          fornecedorId: Number(fornecedorId),
          previsao: null,
          observacao: null,
          itens: doFornecedor.map(({ produtoId, quantidadeAPedir, custo }) => ({
            produtoId,
            quantidade: lerQuantidade(quantidadeAPedir),
            custoUnitario: custo,
          })),
        })
        criados++
      }
      toast.success(criados === 1 ? 'Pedido de compra gerado.' : `${criados} pedidos de compra gerados.`)
      aoGerar()
    } catch {
      // O que já foi criado aparece na lista.
      if (criados > 0) aoGerar()
      else setSalvando(false)
    }
  }

  const colunas: Coluna<Linha>[] = [
    {
      titulo: 'Pedir',
      celula: (linha) => (
        <input
          type="checkbox"
          className="size-4 accent-primaria"
          aria-label={`Pedir ${linha.nome}`}
          checked={linha.marcado}
          onChange={(evento) => ajustar(linha, { marcado: evento.target.checked })}
        />
      ),
    },
    { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Situação', celula: ({ situacao }) => <EtiquetaSituacao situacao={situacao} /> },
    { titulo: 'Estoque', numerica: true, celula: ({ quantidade }) => quantidade },
    { titulo: 'Mínimo', numerica: true, celula: ({ estoqueMinimo }) => estoqueMinimo },
    { titulo: 'Já pedido', numerica: true, celula: ({ jaPedido }) => jaPedido },
    {
      titulo: 'Quantidade',
      celula: (linha) => (
        <input
          type="text" inputMode="decimal"
          className={`${CLASSE_CONTROLE} w-24`}
          aria-label={`Quantidade de ${linha.nome}`}
          aria-invalid={tentou && linha.marcado && !quantidadeValida(linha.quantidadeAPedir)}
          value={linha.quantidadeAPedir}
          onChange={(evento) => ajustar(linha, { quantidade: evento.target.value })}
        />
      ),
    },
    { titulo: 'Custo', numerica: true, celula: ({ custo }) => formatarMoeda(custo) },
    {
      titulo: 'Fornecedor',
      celula: (linha) => (
        <select
          className={`${CLASSE_CONTROLE} min-w-44`}
          aria-label={`Fornecedor de ${linha.nome}`}
          aria-invalid={tentou && linha.marcado && !linha.fornecedorEscolhido}
          value={linha.fornecedorEscolhido}
          onChange={(evento) => ajustar(linha, { fornecedorId: evento.target.value })}
        >
          <option value="">Escolha</option>
          {ativos.map(({ id, nome }) => (
            <option key={id} value={id}>
              {nome}
            </option>
          ))}
        </select>
      ),
    },
  ]

  return (
    <Cartao titulo="Sugestão de compra pelo estoque baixo">
      <div className="mb-4 flex flex-wrap items-start justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          Vêm marcados os produtos críticos. O fornecedor sugerido é o da última compra. Sai um
          pedido para cada fornecedor.
        </p>
        <div className="w-56">
          <Campo
            rotulo="Repor até (vezes o mínimo)"
            type="number"
            min={1}
            step="0.5"
            value={vezes}
            onChange={(evento) => setVezes(evento.target.value)}
          />
        </div>
      </div>

      <Tabela
        legenda="Produtos abaixo do estoque mínimo"
        colunas={colunas}
        linhas={linhas}
        chave={({ produtoId }) => produtoId}
        carregando={carregando}
        vazio={
          <Vazio
            titulo={
              falhou ? 'Não foi possível carregar a sugestão' : 'Nenhum produto abaixo do mínimo'
            }
          />
        }
      />

      <div className="mt-4 flex flex-wrap items-center justify-end gap-3">
        <p className="mr-auto text-sm text-texto-suave tabular-nums">
          {marcadas.length} {marcadas.length === 1 ? 'produto marcado' : 'produtos marcados'},{' '}
          {formatarMoeda(total)}
        </p>
        <Botao variante="secundario" onClick={aoVoltar}>
          Voltar
        </Botao>
        <Botao carregando={salvando} disabled={marcadas.length === 0} onClick={() => void gerar()}>
          Gerar pedidos
        </Botao>
      </div>
    </Cartao>
  )
}

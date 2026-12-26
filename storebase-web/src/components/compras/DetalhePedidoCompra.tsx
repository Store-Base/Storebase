import { formatarQuantidade } from '../../utils/quantidade'
import { Send } from 'lucide-react'
import { useState } from 'react'
import { useAuth } from '../../hooks/useAuth'
import { useRecente } from '../../hooks/useRecente'
import { buscarEmitente } from '../../services/emitente'
import { http } from '../../services/http'
import { BotaoHistorico } from '../historico/BotaoHistorico'
import { MensagemModal } from '../envio/MensagemModal'
import type { Fornecedor, PedidoCompra } from '../../types'
import { NOME_STATUS_PEDIDO } from '../../utils/compras'
import { formatarDocumento } from '../../utils/documento'
import {
  formatarCodigo,
  formatarData,
  formatarDataHora,
  formatarMoeda,
  soNumeros,
} from '../../utils/formatadores'
import type { RelatorioPdf } from '../../utils/pdf/relatorio'
import { BotoesRelatorio } from '../relatorios/BotoesRelatorio'
import { Botao, type Coluna, Modal, Tabela } from '../ui'

const COLUNAS: Coluna<PedidoCompra['itens'][number]>[] = [
  { titulo: 'Produto', celula: ({ nome, codigo }) => `${nome} (${codigo})` },
  { titulo: 'Quantidade', numerica: true, celula: ({ quantidade }) => quantidade },
  {
    titulo: 'Custo por unidade',
    numerica: true,
    celula: ({ custoUnitario }) => formatarMoeda(custoUnitario),
  },
  {
    titulo: 'Total',
    numerica: true,
    celula: ({ quantidade, custoUnitario }) => formatarMoeda(quantidade * custoUnitario),
  },
]

/** O que vai para o fornecedor: PDF, impressão ou planilha do pedido. */
function paraImprimir(pedido: PedidoCompra): RelatorioPdf {
  return {
    titulo: `Pedido de compra ${formatarCodigo(pedido.id)}`,
    recorte: `Para ${pedido.fornecedor}, em ${formatarData(pedido.data)}`,
    indicadores: [
      { nome: 'Fornecedor', valor: pedido.fornecedor },
      {
        nome: 'Previsão de entrega',
        valor: pedido.previsao ? formatarData(pedido.previsao) : 'A combinar',
      },
      { nome: 'Total', valor: formatarMoeda(pedido.valorTotal) },
    ],
    secoes: [
      {
        titulo: 'Itens',
        colunas: [
          { titulo: 'Referência' },
          { titulo: 'Produto' },
          { titulo: 'Quantidade', numerica: true },
          { titulo: 'Custo por unidade', numerica: true },
          { titulo: 'Total', numerica: true },
        ],
        linhas: pedido.itens.map(({ codigo, nome, quantidade, custoUnitario, unidade, fator }) => [
          codigo,
          nome,
          unidade && fator
            ? `${formatarQuantidade(quantidade)} (${(quantidade / fator).toLocaleString('pt-BR')} ${unidade})`
            : formatarQuantidade(quantidade),
          formatarMoeda(custoUnitario),
          formatarMoeda(quantidade * custoUnitario),
        ]),
        total: ['', 'Total', '', '', formatarMoeda(pedido.valorTotal)],
      },
    ],
    observacao: pedido.observacao ?? undefined,
  }
}

export function DetalhePedidoCompra({
  pedido,
  aoFechar,
}: {
  pedido: PedidoCompra
  aoFechar: () => void
}) {
  const codigo = formatarCodigo(pedido.id)
  const { sessao } = useAuth()
  const [enviando, setEnviando] = useState(false)
  useRecente('PEDIDO_COMPRA', pedido.id)

  async function contato() {
    const fornecedores = await http
      .get<Fornecedor[]>('/fornecedores', { erroNaTela: true })
      .then((resposta) => resposta.data)
      .catch(() => [])
    const fornecedor = fornecedores.find(({ id }) => id === pedido.fornecedorId)
    const digitos = soNumeros(fornecedor?.telefone ?? '')
    return {
      nome: pedido.fornecedor,
      email: fornecedor?.email ?? '',
      whatsapp: digitos.length >= 10 && digitos.length <= 11 ? `55${digitos}` : digitos,
    }
  }

  async function gerar() {
    const [emitente, { gerarRelatorio }] = await Promise.all([
      buscarEmitente(),
      import('../../utils/pdf/relatorio'),
    ])
    return gerarRelatorio(paraImprimir(pedido), { emitente, emissor: sessao?.nome ?? '' })
  }

  return (
    <>
    <Modal
      aberto
      largura="grande"
      titulo={`Pedido de compra ${codigo}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <BotaoHistorico tipo="PEDIDO_COMPRA" id={pedido.id} nome={`pedido ${codigo}`} />
          {pedido.status === 'ABERTO' && (
            <Botao variante="secundario" onClick={() => setEnviando(true)}>
              <Send aria-hidden className="size-4" /> Enviar ao fornecedor
            </Botao>
          )}
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
        </>
      }
    >
      <dl className="mb-4 grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
        {[
          ['Fornecedor', pedido.fornecedor],
          ['CPF ou CNPJ', formatarDocumento(pedido.documentoFornecedor ?? '') || 'Não informado'],
          ['Feito em', `${formatarDataHora(pedido.data)}, por ${pedido.funcionario}`],
          ['Previsão', pedido.previsao ? formatarData(pedido.previsao) : 'Não informada'],
          ['Situação', NOME_STATUS_PEDIDO[pedido.status].texto],
          ...(pedido.entradaId
            ? [['Recebido na entrada', formatarCodigo(pedido.entradaId)]]
            : []),
          ...(pedido.observacao ? [['Observação', pedido.observacao]] : []),
          ['Total', formatarMoeda(pedido.valorTotal)],
        ].map(([nome, valor]) => (
          <div key={nome} className="contents">
            <dt className="text-texto-suave">{nome}</dt>
            <dd className="break-words">{valor}</dd>
          </div>
        ))}
      </dl>
      <Tabela
        legenda="Itens do pedido"
        colunas={COLUNAS}
        linhas={pedido.itens}
        chave={({ produtoId }) => produtoId}
      />
      <div className="mt-4 flex justify-end">
        <BotoesRelatorio arquivo={`pedido-compra-${codigo}`} montar={() => paraImprimir(pedido)} />
      </div>
    </Modal>
    {enviando && (
      <MensagemModal
        titulo={`Enviar o pedido ${codigo}`}
        assunto={`Pedido de compra ${codigo}`}
        modelo="mensagemPedido"
        valores={{ numero: codigo, total: formatarMoeda(pedido.valorTotal) }}
        chaveNome="fornecedor"
        arquivo={`pedido-compra-${codigo}`}
        contato={contato}
        gerar={gerar}
        aoFechar={() => setEnviando(false)}
      />
    )}
    </>
  )
}

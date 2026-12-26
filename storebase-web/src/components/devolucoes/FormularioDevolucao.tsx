import { listarMotivosDevolucao } from '../../services/paineis'
import { useConsulta } from '../../hooks/useConsulta'
import { useState } from 'react'
import { toast } from 'sonner'
import { useCaixaAberto } from '../../hooks/useCaixaAberto'
import { registrarDevolucao } from '../../services/devolucoes'
import type { Devolucao, ItemDisponivel, VendaDisponivel } from '../../types'
import { calcularDevolucao } from '../../utils/devolucao'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { textoPagamento } from '../../utils/pagamento'
import { EscolhaFormaDevolucao } from '../caixa/EscolhaFormaDevolucao'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { SelecaoTipo } from '../plano/SelecaoTipo'
import {
  Botao,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Selecao,
  Tabela,
} from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

interface FormularioDevolucaoProps {
  disponivel: VendaDisponivel
  nomeForma: (codigo: string | null) => string
  aoVoltar: () => void
  aoRegistrar: (devolucao: Devolucao) => void
}

export function FormularioDevolucao({
  disponivel: { venda, dinheiroDisponivel, aReceber, itens },
  nomeForma,
  aoVoltar,
  aoRegistrar,
}: FormularioDevolucaoProps) {
  /** Por produto. A quantidade fica como texto enquanto a pessoa digita. */
  const [quantidades, setQuantidades] = useState<Record<number, string>>({})
  const [semEstoque, setSemEstoque] = useState<number[]>([])
  const [destino, setDestino] = useState<'dinheiro' | 'credito'>('dinheiro')
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(null)
  const caixaAberto = useCaixaAberto()
  const [forma, setForma] = useState('')
  const [motivo, setMotivo] = useState('')
  const [motivoId, setMotivoId] = useState('')
  const { dados: motivos } = useConsulta(listarMotivosDevolucao)
  const [planoContaId, setPlanoContaId] = useState<number | null>(null)
  const [tentou, setTentou] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const restante = (item: ItemDisponivel) => item.quantidade - item.quantidadeDevolvida
  const escolhidos = itens.map((item) => ({
    item,
    quantidade: lerQuantidade(quantidades[item.produtoId] || 0),
  }))
  const erroDe = ({ item, quantidade }: (typeof escolhidos)[number]) =>
    quantidade >= 0 && quantidade <= restante(item)
      ? undefined
      : `De 0 a ${formatarQuantidade(restante(item))}.`
  const temErro = escolhidos.some(erroDe)
  const nenhum = escolhidos.every(({ quantidade }) => quantidade === 0)
  const valores = temErro
    ? { total: 0, abatido: 0, dinheiro: 0, credito: 0 }
    : calcularDevolucao(escolhidos, dinheiroDisponivel, destino === 'credito', aReceber)
  const nomeCliente = venda.cliente?.nome ?? cliente?.nome
  const faltaCliente = valores.credito > 0 && !nomeCliente

  function conferir() {
    setTentou(true)
    if (!temErro && !nenhum && !faltaCliente) setConfirmando(true)
  }

  async function registrar() {
    setSalvando(true)
    try {
      const devolucao = await registrarDevolucao({
        vendaId: venda.id,
        clienteId: cliente?.id ?? null,
        gerarCredito: destino === 'credito',
        motivo: motivo.trim() || motivos?.find((m) => String(m.id) === motivoId)?.nome || null,
        motivoId: Number(motivoId) || null,
        planoContaId,
        formaDevolucao: (caixaAberto && valores.dinheiro > 0 && forma) || undefined,
        itens: escolhidos
          .filter(({ quantidade }) => quantidade > 0)
          .map(({ item, quantidade }) => ({
            produtoId: item.produtoId,
            quantidade,
            voltaEstoque: !semEstoque.includes(item.produtoId),
          })),
      })
      toast.success('Devolução registrada.')
      aoRegistrar(devolucao)
    } catch {
      setSalvando(false)
      setConfirmando(false)
    }
  }

  const colunas: Coluna<(typeof escolhidos)[number]>[] = [
    {
      titulo: 'Produto',
      celula: ({ item }) => (
        <>
          <span className="font-medium">{item.nome}</span>
          <span className="block text-texto-suave">{item.codigo}</span>
        </>
      ),
    },
    {
      titulo: 'Vendidos',
      numerica: true,
      celula: ({ item }) => (
        <>
          {formatarQuantidade(item.quantidade)}
          {item.quantidadeDevolvida > 0 && (
            <span className="block text-xs text-texto-suave">
              {formatarQuantidade(item.quantidadeDevolvida)} já devolvidos
            </span>
          )}
        </>
      ),
    },
    {
      titulo: 'Pago por unidade',
      numerica: true,
      celula: ({ item }) => formatarMoeda(item.valorPago / item.quantidade),
    },
    {
      titulo: 'Devolver',
      celula: (linha) =>
        restante(linha.item) === 0 ? (
          <span className="text-texto-suave">Nada a devolver</span>
        ) : (
          <div className="w-28">
            <Campo
              rotulo="Quantidade"
              aria-label={`Quantidade a devolver: ${linha.item.nome}`}
              type="text"
              inputMode="decimal"
              value={quantidades[linha.item.produtoId] ?? ''}
              placeholder="0"
              erro={erroDe(linha)}
              onChange={(evento) =>
                setQuantidades({ ...quantidades, [linha.item.produtoId]: evento.target.value })
              }
            />
          </div>
        ),
    },
    {
      titulo: 'Estoque',
      celula: ({ item, quantidade }) =>
        restante(item) > 0 && (
          <CaixaMarcar
            rotulo="Volta"
            aria-label={`Volta ao estoque: ${item.nome}`}
            disabled={quantidade === 0}
            checked={!semEstoque.includes(item.produtoId)}
            onChange={(evento) =>
              setSemEstoque(
                evento.target.checked
                  ? semEstoque.filter((id) => id !== item.produtoId)
                  : [...semEstoque, item.produtoId],
              )
            }
          />
        ),
    },
  ]

  return (
    <div className="grid items-start gap-4 xl:grid-cols-[1fr_24rem]">
      <Cartao
        className="min-w-0"
        titulo={`Pedido de venda ${formatarCodigo(venda.id)}`}
        acoes={
          <Botao
            variante="secundario"
            onClick={() =>
              setQuantidades(
                Object.fromEntries(
                  itens.map((item) => [item.produtoId, String(restante(item) || '')]),
                ),
              )
            }
          >
            Devolver tudo
          </Botao>
        }
      >
        <p className="mb-4 text-sm text-texto-suave">
          {venda.clienteNome}, {formatarData(venda.data)}, {formatarMoeda(venda.total)} em{' '}
          {textoPagamento(venda, nomeForma)}.
        </p>
        <Tabela
          legenda="Itens do pedido de venda"
          colunas={colunas}
          linhas={escolhidos}
          chave={({ item }) => item.produtoId}
        />
        <p className="mt-3 text-sm text-texto-suave">
          O valor pago já considera os descontos, os impostos somados e os juros do pedido de venda. Desmarque
          &quot;Volta&quot; quando o produto vier com defeito e não puder ir
          para o estoque.
        </p>
      </Cartao>

      <Cartao titulo="Fechamento">
        <div className="flex flex-col gap-4">
          <Selecao
            rotulo="O que fazer com o valor"
            opcoes={[
              { valor: 'dinheiro', texto: 'Devolver o dinheiro' },
              { valor: 'credito', texto: 'Gerar crédito para o cliente' },
            ]}
            value={destino}
            onChange={(evento) => setDestino(evento.target.value as typeof destino)}
          />
          {!venda.cliente && destino === 'credito' && (
            <CampoCliente
              cliente={cliente}
              aoMudar={setCliente}
              required
              erro={tentou && faltaCliente ? 'Escolha quem recebe o crédito.' : undefined}
            />
          )}
          {caixaAberto && valores.dinheiro > 0 && (
            <EscolhaFormaDevolucao
              formaDaVenda={venda.formaPagamento}
              valor={forma}
              aoMudar={setForma}
            />
          )}
          <Selecao
            rotulo="Motivo"
            textoVazio="Não informado"
            opcoes={(motivos ?? []).filter((m) => m.ativo).map((m) => ({ valor: String(m.id), texto: m.nome }))}
            value={motivoId}
            onChange={(evento) => setMotivoId(evento.target.value)}
          />
          <Campo
            rotulo="Detalhe do motivo"
            maxLength={255}
            placeholder="Ex.: produto com defeito"
            value={motivo}
            onChange={(evento) => setMotivo(evento.target.value)}
          />
          <SelecaoTipo valor={planoContaId} aoMudar={setPlanoContaId} />
          <dl className="border-t border-borda pt-4 text-sm tabular-nums">
            {[
              ...(aReceber > 0 ? [['Abate do que o cliente deve', valores.abatido]] : []),
              ['Volta em dinheiro', valores.dinheiro],
              ['Vira crédito na loja', valores.credito],
            ].map(([nome, valor]) => (
              <div key={nome} className="flex justify-between gap-4 py-0.5 text-texto-suave">
                <dt>{nome}</dt>
                <dd>{formatarMoeda(Number(valor))}</dd>
              </div>
            ))}
            <div className="flex justify-between gap-4 pt-1 text-lg font-bold text-destaque">
              <dt>Total devolvido</dt>
              <dd>{formatarMoeda(valores.total)}</dd>
            </div>
          </dl>
          {destino === 'dinheiro' && valores.credito > 0 && (
            <p className="text-sm text-texto-suave">
              Parte do pedido de venda foi paga com crédito, e essa parte volta como crédito.
            </p>
          )}
          {tentou && nenhum && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Informe a quantidade de ao menos um item.
            </p>
          )}
          <Botao onClick={conferir}>Finalizar devolução</Botao>
          <Botao variante="secundario" onClick={aoVoltar}>
            Cancelar
          </Botao>
        </div>
      </Cartao>

      <Confirmacao
        aberto={confirmando}
        titulo="Finalizar devolução"
        mensagem={[
          valores.abatido > 0 &&
            `${formatarMoeda(valores.abatido)} deixam de ser cobrados das parcelas em aberto.`,
          valores.dinheiro > 0 &&
            `Entregue ${formatarMoeda(valores.dinheiro)} ao cliente. O sistema registra, mas não faz o PIX nem o estorno do cartão.`,
          valores.credito > 0 &&
            `${nomeCliente ?? ''} recebe ${formatarMoeda(valores.credito)} de crédito na loja.`,
          'A devolução não pode ser desfeita.',
        ]
          .filter(Boolean)
          .join(' ')}
        textoConfirmar="Confirmar devolução"
        carregando={salvando}
        aoConfirmar={() => void registrar()}
        aoCancelar={() => setConfirmando(false)}
      />
    </div>
  )
}

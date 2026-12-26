import { Plus, TriangleAlert } from 'lucide-react'
import { useRef, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarCategorias } from '../../services/categorias'
import { registrarEntradaNota } from '../../services/entradas'
import { listarPedidosCompra } from '../../services/pedidosCompra'
import type { NotaLida, PedidoCompra } from '../../types'
import { documentoValido, formatarDocumento, limparDocumento } from '../../utils/documento'
import {
  custoUnitario,
  errosDoItem,
  type ItemEntrada,
  itemDaNota,
  itemDoPedido,
  itemParaGravar,
  precoComMargem,
} from '../../utils/entrada'
import { type ParcelaDigitada, parcelaValida } from '../../utils/financeiro'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { ConferenciaXml } from '../impostos/ConferenciaXml'
import { Botao, CaixaMarcar, Campo, Cartao, Confirmacao, Selecao } from '../ui'
import { ContaAPagarDaNota } from './ContaAPagarDaNota'
import { ItemDaEntrada } from './ItemDaEntrada'

interface FormularioEntradaProps {
  /** Sem nota lida, a pessoa digita tudo. */
  nota: NotaLida | null
  /** O pedido de compra que está sendo recebido: já preenche fornecedor e itens. */
  pedido?: PedidoCompra
  aoVoltar: () => void
  aoRegistrar: () => void
}

function itemVazio(indice: number): ItemEntrada {
  return {
    chave: `digitado-${indice}`,
    descricao: null,
    codigoFornecedor: null,
    naNota: null,
    quantidade: '',
    valorTotal: '',
    produto: null,
    novo: null,
  }
}

export function FormularioEntrada({ nota, pedido, aoVoltar, aoRegistrar }: FormularioEntradaProps) {
  const [cabecalho, setCabecalho] = useState({
    numero: nota?.numero ?? '',
    serie: nota?.serie ?? '',
    chaveAcesso: nota?.chaveAcesso ?? '',
    fornecedor: nota?.fornecedor ?? pedido?.fornecedor ?? '',
    documentoFornecedor: formatarDocumento(
      nota?.documentoFornecedor ?? pedido?.documentoFornecedor ?? '',
    ),
    dataEmissao: nota?.dataEmissao ?? '',
  })
  const [itens, setItens] = useState<ItemEntrada[]>(
    () => nota?.itens.map(itemDaNota) ?? pedido?.itens.map(itemDoPedido) ?? [itemVazio(0)],
  )
  const proximo = useRef(1)
  // As duplicatas do XML já vêm como parcelas a pagar.
  const [parcelas, setParcelas] = useState<ParcelaDigitada[]>(
    () =>
      nota?.duplicatas.map(({ vencimento, valor }, chave) => ({
        chave,
        vencimento,
        valor: valor.toFixed(2),
      })) ?? [],
  )
  const [atualizarCusto, setAtualizarCusto] = useState(true)
  const [tentou, setTentou] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const { dados: categorias } = useConsulta(listarCategorias)
  const [pedidoId, setPedidoId] = useState(pedido ? String(pedido.id) : '')
  const { dados: pedidos } = useConsulta(listarPedidosCompra)

  const documento = cabecalho.documentoFornecedor.trim()
  const errosNota = {
    numero: cabecalho.numero.trim() ? undefined : 'Informe o número.',
    fornecedor: cabecalho.fornecedor.trim() ? undefined : 'Informe o fornecedor.',
    documentoFornecedor:
      documento && !documentoValido(documento) ? 'CPF ou CNPJ inválido.' : undefined,
  }
  const novos = itens.filter((item) => item.novo).length
  // Só os pedidos em aberto do mesmo fornecedor, quando a nota e o pedido têm o documento.
  const atendiveis = (pedidos ?? []).filter(
    ({ status, documentoFornecedor }) =>
      status === 'ABERTO' &&
      (!documento || !documentoFornecedor || documentoFornecedor === limparDocumento(documento)),
  )
  const total = itens.reduce((soma, item) => soma + Number(item.valorTotal), 0)

  function campo(
    nome: keyof typeof cabecalho,
    rotulo: string,
    extras: Partial<Parameters<typeof Campo>[0]> = {},
  ) {
    return (
      <Campo
        rotulo={rotulo}
        value={cabecalho[nome]}
        // O que veio do XML não muda: é o que está na nota.
        readOnly={Boolean(nota?.[nome])}
        className={nota?.[nome] ? 'bg-rebaixado' : ''}
        erro={tentou ? errosNota[nome as keyof typeof errosNota] : undefined}
        onChange={(evento) => setCabecalho({ ...cabecalho, [nome]: evento.target.value })}
        {...extras}
      />
    )
  }

  function conferir() {
    setTentou(true)
    if (itens.length === 0 || Object.values(errosNota).some(Boolean)) return
    if (itens.some((item) => Object.keys(errosDoItem(item)).length > 0)) return
    if (!parcelas.every(parcelaValida)) return
    setConfirmando(true)
  }

  async function registrar() {
    setSalvando(true)
    try {
      const { id } = await registrarEntradaNota({
        numero: cabecalho.numero.trim(),
        serie: cabecalho.serie.trim() || null,
        chaveAcesso: cabecalho.chaveAcesso.trim() || null,
        fornecedor: cabecalho.fornecedor.trim(),
        documentoFornecedor: documento || null,
        dataEmissao: cabecalho.dataEmissao || null,
        atualizarCusto,
        pedidoCompraId: atendiveis.find(({ id }) => String(id) === pedidoId)?.id ?? null,
        parcelas: parcelas.map(({ vencimento, valor }) => ({ vencimento, valor: Number(valor) })),
        itens: itens.map(itemParaGravar),
        // O servidor só aceita o XML quando a chave é a mesma.
        xml: nota?.xml && cabecalho.chaveAcesso.trim() === nota.chaveAcesso ? nota.xml : null,
      })
      toast.success(`Entrada ${formatarCodigo(id)} registrada. O estoque foi atualizado.`)
      aoRegistrar()
    } catch {
      setSalvando(false)
      setConfirmando(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      {nota && (nota.avisos.length > 0 || nota.entradaAnterior !== null) && (
        <div className="flex gap-3 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
          <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
          <ul>
            {nota.entradaAnterior !== null && (
              <li>
                <strong>
                  Esta nota já entrou no estoque, na entrada {formatarCodigo(nota.entradaAnterior)}.
                </strong>
              </li>
            )}
            {nota.avisos.map((aviso) => (
              <li key={aviso}>{aviso}</li>
            ))}
          </ul>
        </div>
      )}

      {nota?.xml && (
        <ConferenciaXml xml={nota.xml} fornecedor={nota.documentoFornecedor ?? ''} />
      )}

      <Cartao titulo="Dados da nota">
        <div className="grid items-start gap-4 sm:grid-cols-2 lg:grid-cols-6">
          <div className="lg:col-span-3">
            {campo('fornecedor', 'Fornecedor', { required: true, maxLength: 120 })}
          </div>
          <div className="lg:col-span-2">
            {campo('documentoFornecedor', 'CPF ou CNPJ', { maxLength: 18 })}
          </div>
          {campo('dataEmissao', 'Emissão', { type: 'date' })}
          <div className="lg:col-span-2">
            {campo('numero', 'Número da nota', { required: true, maxLength: 20 })}
          </div>
          {campo('serie', 'Série', { maxLength: 5 })}
          <div className="sm:col-span-2 lg:col-span-3">
            {campo('chaveAcesso', 'Chave de acesso', { maxLength: 60, placeholder: '44 caracteres' })}
          </div>
          {atendiveis.length > 0 && (
            <div className="sm:col-span-2 lg:col-span-3">
              <Selecao
                rotulo="Pedido de compra atendido"
                textoVazio="Nenhum"
                dica="O pedido escolhido passa para recebido."
                opcoes={atendiveis.map(({ id, fornecedor, valorTotal }) => ({
                  valor: String(id),
                  texto: `${formatarCodigo(id)}, ${fornecedor}, ${formatarMoeda(valorTotal)}`,
                }))}
                value={pedidoId}
                onChange={(evento) => setPedidoId(evento.target.value)}
              />
            </div>
          )}
        </div>
      </Cartao>

      <Cartao
        titulo="Itens"
        acoes={
          <p className="text-sm text-texto-suave tabular-nums">
            {itens.length} {itens.length === 1 ? 'item' : 'itens'}, {formatarMoeda(total)}
          </p>
        }
      >
        {novos > 1 && (
          <PreencherNovos
            quantos={novos}
            categorias={categorias?.map(({ nome }) => nome) ?? []}
            aoAplicar={(categoria, margem) =>
              setItens(
                itens.map((item) =>
                  item.novo
                    ? {
                        ...item,
                        novo: {
                          ...item.novo,
                          categoria: categoria || item.novo.categoria,
                          precoVenda:
                            // Sem a quantidade ainda não há custo.
                            margem === null || custoUnitario(item) === 0
                              ? item.novo.precoVenda
                              : precoComMargem(custoUnitario(item), margem).toFixed(2),
                        },
                      }
                    : item,
                ),
              )
            }
          />
        )}
        <ul className="flex flex-col gap-3">
          {itens.map((item, i) => (
            <ItemDaEntrada
              key={item.chave}
              item={item}
              erros={tentou ? errosDoItem(item) : {}}
              categorias={categorias ?? []}
              fornecedor={cabecalho.fornecedor}
              aoMudar={(mudado) => setItens(itens.with(i, mudado))}
              aoRemover={() => setItens(itens.toSpliced(i, 1))}
            />
          ))}
        </ul>
        {itens.length === 0 && (
          <p className={`text-sm ${tentou ? 'text-erro-texto' : 'text-texto-suave'}`}>
            Adicione ao menos um item.
          </p>
        )}
        <Botao
          variante="secundario"
          className="mt-3"
          onClick={() => setItens([...itens, itemVazio(proximo.current++)])}
        >
          <Plus aria-hidden className="size-4" /> Adicionar item
        </Botao>
      </Cartao>

      <ContaAPagarDaNota parcelas={parcelas} total={total} tentou={tentou} aoMudar={setParcelas} />

      <Cartao>
        <CaixaMarcar
          rotulo="Atualizar o custo dos produtos já cadastrados"
          dica="O custo passa a ser o desta nota, e a mudança fica no histórico de preços. O preço de venda não muda."
          checked={atualizarCusto}
          onChange={(evento) => setAtualizarCusto(evento.target.checked)}
        />
        <div className="mt-4 flex flex-wrap justify-end gap-2">
          <Botao variante="secundario" onClick={aoVoltar}>
            Cancelar
          </Botao>
          <Botao disabled={nota?.entradaAnterior != null} onClick={conferir}>
            Dar entrada
          </Botao>
        </div>
      </Cartao>

      <Confirmacao
        aberto={confirmando}
        titulo="Dar entrada no estoque"
        mensagem={`Nota ${cabecalho.numero} de ${cabecalho.fornecedor}: ${itens.length} ${itens.length === 1 ? 'item' : 'itens'}, ${formatarMoeda(total)}. ${novos > 0 ? `${novos} ${novos === 1 ? 'produto novo será cadastrado' : 'produtos novos serão cadastrados'}.` : ''}`}
        textoConfirmar="Confirmar entrada"
        carregando={salvando}
        aoConfirmar={() => void registrar()}
        aoCancelar={() => setConfirmando(false)}
      />
    </div>
  )
}

/** Categoria e margem de uma vez, para a nota com muitos produtos novos. */
function PreencherNovos({
  quantos,
  categorias,
  aoAplicar,
}: {
  quantos: number
  categorias: string[]
  aoAplicar: (categoria: string, margem: number | null) => void
}) {
  const [categoria, setCategoria] = useState('')
  const [margem, setMargem] = useState('')
  const invalida = margem !== '' && !(Number(margem) >= 0 && Number(margem) < 100)

  return (
    <div className="mb-4 flex flex-wrap items-start gap-3 rounded-md bg-rebaixado p-4">
      <p className="w-full text-sm">
        <strong>{quantos} produtos não estão no cadastro.</strong> Preencha todos de uma vez, ou um
        por um abaixo.
      </p>
      <Selecao
        rotulo="Categoria dos novos"
        textoVazio="Não mudar"
        opcoes={categorias.map((nome) => ({ valor: nome, texto: nome }))}
        value={categoria}
        onChange={(evento) => setCategoria(evento.target.value)}
      />
      <Campo
        rotulo="Margem sobre o preço (%)"
        type="number"
        min={0}
        max={99}
        inputMode="decimal"
        placeholder="Ex.: 40"
        value={margem}
        erro={invalida ? 'Informe de 0 a 99.' : undefined}
        onChange={(evento) => setMargem(evento.target.value)}
      />
      <Botao
        variante="secundario"
        className="mt-6"
        disabled={invalida || (!categoria && margem === '')}
        onClick={() => aoAplicar(categoria, margem === '' ? null : Number(margem))}
      >
        Aplicar aos novos
      </Botao>
    </div>
  )
}

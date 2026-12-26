import { useAcesso } from '../../hooks/useAcesso'
import type { ReactNode } from 'react'
import { type FormEvent, useId, useState } from 'react'
import type { ItemCarrinho } from '../../hooks/useCarrinho'
import { useAtalhos } from '../../hooks/useAtalhos'
import { useConsulta } from '../../hooks/useConsulta'
import type { VendaAberta } from '../../hooks/useVenda'
import { listarEspera } from '../../services/vendasEspera'
import { erroDescontoItem, type RegrasVenda } from '../../utils/desconto'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { CampoCliente } from '../clientes/CampoCliente'
import { AreaTexto, Botao, CaixaMarcar, Campo, Carregando, Modal, Vazio } from '../ui'
import { CampoDesconto } from '../vendas/CampoDesconto'
import { CamposPagamento } from '../vendas/CamposPagamento'
import { ImpostosDaVenda } from '../vendas/ImpostosDaVenda'
import { LiberarDesconto } from '../vendas/JanelasDaVenda'
import { ResumoPagamento } from '../vendas/ResumoPagamento'

export function JanelaQuantidade({
  item,
  aoMudar,
  aoFechar,
}: {
  item: ItemCarrinho
  aoMudar: (quantidade: number) => void
  aoFechar: () => void
}) {
  const idForm = useId()
  const [digitado, setDigitado] = useState(String(item.quantidade))
  const quantidade = Number(digitado)
  const valida = Number.isInteger(quantidade) && quantidade >= 1

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (valida) aoMudar(quantidade)
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo="Quantidade"
      aoFechar={aoFechar}
      rodape={
        <Botao type="submit" form={idForm} disabled={!valida}>
          Confirmar (Enter)
        </Botao>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate>
        <Campo
          rotulo={item.nome}
          type="number"
          min={1}
          step={1}
          inputMode="numeric"
          value={digitado}
          onFocus={(evento) => evento.target.select()}
          onChange={(evento) => setDigitado(evento.target.value)}
          erro={valida ? undefined : 'Informe um número inteiro a partir de 1.'}
        />
      </form>
    </Modal>
  )
}

export function JanelaDesconto({
  venda,
  regras,
  item,
  aoFechar,
}: {
  venda: VendaAberta
  regras: RegrasVenda
  item: ItemCarrinho
  aoFechar: () => void
}) {
  const id = useId()
  const { desconto } = venda
  return (
    <Modal
      aberto
      largura="pequena"
      titulo="Desconto"
      aoFechar={aoFechar}
      rodape={<Botao onClick={aoFechar}>Pronto</Botao>}
    >
      <div className="flex flex-col gap-2">
        {desconto.porItem ? (
          <>
            <p className="text-sm font-medium">
              {item.nome}, {formatarMoeda(item.precoUnitario)} por unidade
            </p>
            <CampoDesconto
              id={id}
              nome={`Desconto por unidade: ${item.nome}`}
              valor={item.desconto}
              emPercentual={item.descontoEmPercentual}
              erro={erroDescontoItem(item, regras.limites)}
              aoMudar={(valor) => venda.mudarItem(item.produtoId, { desconto: valor })}
              aoMudarEmPercentual={(descontoEmPercentual) =>
                venda.mudarItem(item.produtoId, { descontoEmPercentual, desconto: '' })
              }
            />
          </>
        ) : (
          <>
            <p className="text-sm font-medium">Desconto no total do pedido de venda</p>
            <CampoDesconto
              id={id}
              nome="Desconto no total"
              valor={desconto.digitado}
              emPercentual={desconto.emPercentual}
              erro={desconto.erro}
              dica={
                desconto.emPercentual && desconto.valor > 0
                  ? `Equivale a ${formatarMoeda(desconto.valor)}.`
                  : undefined
              }
              aoMudar={desconto.setDigitado}
              aoMudarEmPercentual={desconto.mudarEmPercentual}
            />
          </>
        )}
        <LiberarDesconto limite={venda.limite} />
      </div>
    </Modal>
  )
}

export function JanelaCliente({
  venda,
  podeGuardar,
  aoFechar,
}: {
  venda: VendaAberta
  podeGuardar: boolean
  aoFechar: () => void
}) {
  const { pode } = useAcesso()
  return (
    <Modal
      aberto
      titulo="Cliente e entrega"
      aoFechar={aoFechar}
      rodape={<Botao onClick={aoFechar}>Pronto</Botao>}
    >
      <div className="flex flex-col gap-4">
        <CampoCliente cliente={venda.cliente} aoMudar={venda.mudarCliente} />
        <CaixaMarcar
          rotulo="Pedido de venda com entrega"
          dica="O CFOP e os impostos seguem o endereço do cliente. Sem entrega, o da loja."
          checked={venda.entrega}
          onChange={(evento) => venda.setEntrega(evento.target.checked)}
        />
        {pode('/vendas/retiradas') && (
          <CaixaMarcar
            rotulo="Cliente vai retirar depois (aos poucos)"
            checked={venda.retiradaPosterior}
            onChange={(evento) => venda.setRetiradaPosterior(evento.target.checked)}
          />
        )}
        <AreaTexto
          rotulo="Observações"
          rows={2}
          value={venda.observacoes}
          onChange={(evento) => venda.setObservacoes(evento.target.value)}
        />
        {podeGuardar && (
          <Campo
            rotulo="Identificação para retomar (opcional)"
            placeholder="Ex.: moça da blusa azul"
            maxLength={80}
            value={venda.identificacao}
            onChange={(evento) => venda.setIdentificacao(evento.target.value)}
          />
        )}
      </div>
    </Modal>
  )
}

export function JanelaPagamento({
  venda,
  aoConfirmar,
  aoFechar,
  cobranca,
}: {
  venda: VendaAberta
  aoConfirmar: () => void
  aoFechar: () => void
  /** A cobrança por Stripe, quando ligada. */
  cobranca?: ReactNode
}) {
  const { tecla } = useAtalhos()
  const { tributos, tentou } = venda
  return (
    <Modal
      aberto
      titulo="Pagamento"
      largura="grande"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Voltar
          </Botao>
          <Botao carregando={venda.salvando || tributos.calculando} onClick={aoConfirmar}>
            Confirmar venda ({tecla('VENDA_FINALIZAR')})
          </Botao>
        </>
      }
    >
      <div className="grid items-start gap-6 md:grid-cols-2">
        <div className="flex flex-col gap-4">
          <CamposPagamento
            desconto={venda.desconto}
            pagamento={venda.pagamento}
            divisao={venda.divisao}
            cartoes={venda.cartoes}
            mostrarErros={tentou}
          />
        </div>
        <div className="flex flex-col gap-4">
          <p className="text-5xl font-bold text-destaque tabular-nums">
            {formatarMoeda(venda.total)}
          </p>
          {venda.semDevedor && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Escolha o cliente para vender a prazo.
            </p>
          )}
          {(venda.semDevedor || venda.cliente) && (
            <CampoCliente cliente={venda.cliente} aoMudar={venda.mudarCliente} />
          )}
          <LiberarDesconto limite={venda.limite} />
          {(venda.codigosErrados || tributos.falhou) && (
            <ImpostosDaVenda impostos={tributos} itens={venda.itens} aoMudar={venda.mudarItem} />
          )}
          {tentou && venda.semEstoque && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com quantidade acima do estoque.
            </p>
          )}
          <ResumoPagamento {...venda.pagamento.resumo} />
          {cobranca}
        </div>
      </div>
    </Modal>
  )
}

export function JanelaRetomar({
  temItens,
  aoRetomar,
  aoFechar,
}: {
  temItens: boolean
  aoRetomar: (id: number) => void
  aoFechar: () => void
}) {
  const { dados, carregando } = useConsulta(listarEspera)
  return (
    <Modal aberto titulo="Vendas em espera" aoFechar={aoFechar}>
      {temItens ? (
        <p className="text-sm">
          Há um pedido de venda aberto. Deixe em espera ou cancele antes de retomar outro.
        </p>
      ) : carregando ? (
        <Carregando />
      ) : !dados?.length ? (
        <Vazio titulo="Nenhum pedido de venda em espera" />
      ) : (
        <ul className="flex flex-col gap-2">
          {dados.map((espera) => (
            <li key={espera.id}>
              <Botao
                variante="secundario"
                className="w-full justify-between"
                onClick={() => aoRetomar(espera.id)}
              >
                <span>
                  {[espera.identificacao, espera.cliente].filter(Boolean).join(', ') ||
                    'Sem identificação'}
                </span>
                <span className="text-texto-suave">
                  {formatarDataHora(espera.atualizadaEm)} · {formatarMoeda(espera.valorItens)}
                </span>
              </Botao>
            </li>
          ))}
        </ul>
      )}
    </Modal>
  )
}

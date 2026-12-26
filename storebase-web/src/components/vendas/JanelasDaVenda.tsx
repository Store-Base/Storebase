import type { VendaAberta } from '../../hooks/useVenda'
import { useAtalhos } from '../../hooks/useAtalhos'
import { SenhaGerente } from '../autorizacao/SenhaGerente'
import { Botao, Confirmacao } from '../ui'

/** A senha do gerente e a confirmação, iguais na Nova Venda e no PDV. */
export function JanelasDaVenda({ venda }: { venda: VendaAberta }) {
  const { tecla } = useAtalhos()
  return (
    <>
      {venda.senha && (
        <SenhaGerente
          pedido={venda.senha.pedido}
          descricao={venda.senha.descricao}
          aoFechar={venda.fecharSenha}
          aoAutorizar={(autorizacao) => {
            venda.senha!.aoAutorizar(autorizacao)
            venda.fecharSenha()
          }}
        />
      )}
      <Confirmacao
        aberto={venda.confirmando}
        titulo="Finalizar pedido de venda"
        mensagem={venda.textoConfirmacao()}
        textoConfirmar={`Confirmar pedido de venda (${tecla('VENDA_FINALIZAR')})`}
        // O carrinho ainda muda com um produto lido logo antes do atalho.
        carregando={venda.salvando || venda.tributos.calculando}
        aoConfirmar={() => void venda.finalizar()}
        aoCancelar={venda.fecharConfirmacao}
      />
    </>
  )
}

/** Desconto acima do limite: o botão da senha, ou quem já liberou. */
export function LiberarDesconto({ limite }: { limite: VendaAberta['limite'] }) {
  if (limite.liberadoPor) {
    return (
      <p role="status" className="text-sm font-medium text-sucesso-texto">
        Desconto liberado por {limite.liberadoPor}. Se o carrinho mudar, peça de novo.
      </p>
    )
  }
  if (!limite.pode) return null
  return (
    <Botao variante="secundario" onClick={limite.pedir}>
      Pedir senha do gerente para o desconto
    </Botao>
  )
}

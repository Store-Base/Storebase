import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { Selecao } from '../ui'

/** Com o caixa aberto: por onde o dinheiro volta para o cliente. */
export function EscolhaFormaDevolucao({
  formaDaVenda,
  valor,
  aoMudar,
}: {
  formaDaVenda: string | null
  valor: string
  aoMudar: (forma: string) => void
}) {
  const { formas, nomeForma } = useFormasPagamento()
  // O que veio de uma venda a prazo volta em dinheiro, se nada for escolhido.
  const aPrazo = formas.some(({ codigo, aPrazo }) => codigo === formaDaVenda && aPrazo)
  return (
    <Selecao
      rotulo="Como o valor volta para o cliente"
      dica="Sai do caixa que está aberto agora."
      opcoes={[
        {
          valor: '',
          texto: aPrazo ? 'Em dinheiro' : `Como foi pago (${nomeForma(formaDaVenda)})`,
        },
        ...formas
          .filter(({ ativo, codigo, aPrazo }) => ativo && !aPrazo && codigo !== formaDaVenda)
          .map(({ codigo, nome }) => ({ valor: codigo, texto: nome })),
      ]}
      value={valor}
      onChange={(evento) => aoMudar(evento.target.value)}
    />
  )
}

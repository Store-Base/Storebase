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
  return (
    <Selecao
      rotulo="Como o valor volta para o cliente"
      dica="Sai do caixa que está aberto agora."
      opcoes={[
        { valor: '', texto: `Como foi pago (${nomeForma(formaDaVenda)})` },
        ...formas
          .filter(({ ativo, codigo }) => ativo && codigo !== formaDaVenda)
          .map(({ codigo, nome }) => ({ valor: codigo, texto: nome })),
      ]}
      value={valor}
      onChange={(evento) => aoMudar(evento.target.value)}
    />
  )
}

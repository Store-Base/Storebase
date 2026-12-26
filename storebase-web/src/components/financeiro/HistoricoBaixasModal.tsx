import { Undo2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { estornarBaixa, type Lado, listarBaixas } from '../../services/financeiro'
import type { Baixa } from '../../types'
import { type Conta, descreverConta } from '../../utils/financeiro'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { BotaoIcone, type Coluna, Confirmacao, Etiqueta, Modal, Tabela, Vazio } from '../ui'

/** As baixas de uma conta, com o estorno da que foi lançada por engano. */
export function HistoricoBaixasModal({
  lado,
  conta,
  aoFechar,
  aoEstornar,
}: {
  lado: Lado
  conta: Conta
  aoFechar: () => void
  aoEstornar: () => void
}) {
  const consultar = useCallback(() => listarBaixas(lado, conta.id), [lado, conta.id])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const { nomeForma } = useFormasPagamento()
  const [aDesfazer, setADesfazer] = useState<Baixa>()
  const [ocupado, setOcupado] = useState(false)

  async function estornar(baixa: Baixa) {
    setOcupado(true)
    try {
      await estornarBaixa(lado, baixa.id)
      toast.success('Baixa estornada.')
      recarregar()
      aoEstornar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setADesfazer(undefined)
      setOcupado(false)
    }
  }

  const colunas: Coluna<Baixa>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
    { titulo: 'Forma', celula: ({ formaPagamento }) => nomeForma(formaPagamento) },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    { titulo: 'Juros', numerica: true, celula: ({ juros }) => formatarMoeda(juros) },
    { titulo: 'Desconto', numerica: true, celula: ({ desconto }) => formatarMoeda(desconto) },
    { titulo: 'Por', celula: ({ funcionario }) => funcionario },
    {
      titulo: 'Ações',
      celula: (baixa) =>
        baixa.estornada ? (
          <Etiqueta>Estornada</Etiqueta>
        ) : baixa.automatica ? (
          <Etiqueta>Do pedido de venda</Etiqueta>
        ) : (
          <BotaoIcone
            icone={Undo2}
            dica="Estornar baixa"
            alvo={formatarMoeda(baixa.valor)}
            onClick={() => setADesfazer(baixa)}
          />
        ),
    },
  ]

  return (
    <Modal aberto largura="grande" titulo={descreverConta(conta)} aoFechar={aoFechar}>
      <Tabela
        legenda="Baixas da conta"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={<Vazio titulo="Nenhuma baixa nesta conta" />}
      />
      <Confirmacao
        aberto={aDesfazer !== undefined}
        titulo="Estornar baixa"
        mensagem="A conta volta a dever este valor, e o caixa aberto registra a saída ou a volta do dinheiro."
        textoConfirmar="Estornar"
        perigo
        carregando={ocupado}
        aoCancelar={() => setADesfazer(undefined)}
        aoConfirmar={() => aDesfazer && void estornar(aDesfazer)}
      />
    </Modal>
  )
}

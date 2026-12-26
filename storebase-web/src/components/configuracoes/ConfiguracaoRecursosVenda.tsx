import { useState } from 'react'
import { toast } from 'sonner'
import { useRegimeCaixa } from '../../hooks/useRegimeCaixa'
import { salvarRecursos } from '../../services/recursos'
import type { RecursosVenda } from '../../types/recursos'
import { Botao, CaixaMarcar, Campo } from '../ui'

/** Cada função de venda se liga aqui. Desligar só esconde: o que já foi cadastrado continua guardado. */
export function ConfiguracaoRecursosVenda({ inicial }: { inicial: RecursosVenda }) {
  const [recursos, setRecursos] = useState(inicial)
  const [mensagem, setMensagem] = useState(inicial.mensagemTelaCliente)
  const [valor, setValor] = useState(String(inicial.indicacaoValor || ''))
  const [minimo, setMinimo] = useState(String(inicial.indicacaoCompraMinima || ''))
  const [salvando, setSalvando] = useState(false)
  const { recarregar } = useRegimeCaixa()

  async function salvar(mudanca: Partial<RecursosVenda>, aviso: string) {
    setSalvando(true)
    try {
      setRecursos(await salvarRecursos(mudanca))
      recarregar()
      toast.success(aviso)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const ligar = (
    campo: 'telaCliente' | 'vendaRepetida' | 'versoesOrcamento' | 'leveJunto' | 'fotoTelaCliente',
    rotulo: string,
    dica: string,
  ) => (
    <CaixaMarcar
      rotulo={rotulo}
      dica={dica}
      checked={recursos[campo]}
      disabled={salvando}
      onChange={(evento) => void salvar({ [campo]: evento.target.checked }, 'Configuração salva.')}
    />
  )

  const numero = (texto: string) => Number(texto.replace(',', '.')) || 0
  const comIndicacao = (indicacao: boolean) =>
    salvar(
      { indicacao, indicacaoValor: numero(valor), indicacaoCompraMinima: numero(minimo) },
      'Indicação salva.',
    )

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-2">
        {ligar(
          'telaCliente',
          'Tela do cliente (segundo monitor)',
          'Abre pelo pedido de venda e pelo PDV. Mostra itens, preços, total e troco, sem custo nem lucro.',
        )}
        {recursos.telaCliente && (
          <div className="ml-7 flex flex-col gap-2">
            {ligar('fotoTelaCliente', 'Mostrar a foto do último produto', 'Só aparece se o produto tiver foto.')}
            <Campo
              rotulo="Mensagem de agradecimento"
              maxLength={160}
              value={mensagem}
              onChange={(evento) => setMensagem(evento.target.value)}
              onBlur={() => {
                if (mensagem !== recursos.mensagemTelaCliente)
                  void salvar({ mensagemTelaCliente: mensagem }, 'Mensagem salva.')
              }}
            />
          </div>
        )}
      </div>
      {ligar(
        'vendaRepetida',
        'Venda que se repete',
        'Para quem compra sempre a mesma coisa. Na data, o pedido abre preenchido com o preço do dia e só vale depois de confirmado.',
      )}
      {ligar(
        'versoesOrcamento',
        'Versões do orçamento',
        'Cada mudança guarda como o orçamento era antes, para comparar e aprovar.',
      )}
      {ligar(
        'leveJunto',
        'Leve junto',
        'Sugere até três produtos na venda, a partir do que costuma sair junto e do que você fixar.',
      )}
      <div className="flex flex-col gap-2">
        <CaixaMarcar
          rotulo="Indicação de clientes"
          dica="Quem indicou um cliente novo ganha crédito quando a compra dele é paga. Se ela for cancelada ou devolvida, o crédito sai."
          checked={recursos.indicacao}
          disabled={salvando}
          onChange={(evento) => void comIndicacao(evento.target.checked)}
        />
        <div className="ml-7 flex flex-wrap items-end gap-3">
          <Campo
            rotulo="Crédito de quem indicou (R$)"
            inputMode="decimal"
            value={valor}
            onChange={(evento) => setValor(evento.target.value)}
          />
          <Campo
            rotulo="Compra mínima do indicado (R$)"
            inputMode="decimal"
            value={minimo}
            onChange={(evento) => setMinimo(evento.target.value)}
          />
          <Botao variante="secundario" carregando={salvando} onClick={() => void comIndicacao(recursos.indicacao)}>
            Salvar valores
          </Botao>
        </div>
      </div>
    </div>
  )
}

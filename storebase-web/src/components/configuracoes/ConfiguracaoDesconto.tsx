import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { salvarConfiguracaoVenda } from '../../services/configuracaoVenda'
import { CaixaMarcar } from '../ui'

/** Salva assim que a pessoa marca ou desmarca. */
export function ConfiguracaoDesconto({ porItemInicial }: { porItemInicial: boolean }) {
  const [porItem, setPorItem] = useState(porItemInicial)
  const [salvando, setSalvando] = useState(false)

  async function mudar(descontoPorItem: boolean) {
    setSalvando(true)
    try {
      await salvarConfiguracaoVenda({ descontoPorItem })
      setPorItem(descontoPorItem)
      toast.success(
        descontoPorItem ? 'O desconto agora é por item.' : 'O desconto agora é no total.',
      )
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="flex flex-col gap-2">
      <CaixaMarcar
        rotulo="Desconto por item (unitário)"
        dica="Marcado: cada produto tem o seu campo de desconto, no pedido de venda e no orçamento. Desmarcado: um desconto só, no total."
        checked={porItem}
        disabled={salvando}
        onChange={(evento) => void mudar(evento.target.checked)}
      />
      <p className="text-sm text-texto-suave">
        Nos dois casos vale o limite da{' '}
        <Link to="/categorias" className="font-medium text-destaque underline">
          categoria
        </Link>{' '}
        do produto. O desconto no total é dividido entre os itens, na proporção do valor de cada um.
      </p>
    </div>
  )
}

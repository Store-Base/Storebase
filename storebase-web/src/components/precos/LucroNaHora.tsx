import { Eye, EyeOff } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useAuth } from '../../hooks/useAuth'
import { calcularLucro } from '../../services/precos'
import type { LucroVenda } from '../../types/preco'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao } from '../ui'

interface Item {
  produtoId: number
  quantidade: number
  preco: number
  desconto: number
}

/** Só para quem tem a permissão, e só quando pede: a tela costuma ficar à vista do cliente. */
export function LucroNaHora({ itens, desconto }: { itens: Item[]; desconto: number }) {
  const { sessao } = useAuth()
  const [visivel, setVisivel] = useState(false)
  const pode = sessao?.cargo === 'ADMINISTRADOR' || !!sessao?.telas.includes('LUCRO_NA_HORA')
  if (!pode || itens.length === 0) return null
  return (
    <div className="print:hidden">
      <Botao variante="secundario" aria-expanded={visivel} onClick={() => setVisivel(!visivel)}>
        {visivel ? <EyeOff aria-hidden className="size-4" /> : <Eye aria-hidden className="size-4" />}
        {visivel ? 'Esconder lucro' : 'Ver lucro'}
      </Botao>
      {visivel && <Valor chave={JSON.stringify([itens, desconto])} />}
    </div>
  )
}

function Valor({ chave }: { chave: string }) {
  const [resposta, setResposta] = useState<{ chave: string; lucro: LucroVenda | null }>()
  useEffect(() => {
    let atual = true
    const [itens, desconto] = JSON.parse(chave) as [Item[], number]
    calcularLucro(itens, desconto).then(
      (lucro) => atual && setResposta({ chave, lucro }),
      () => atual && setResposta({ chave, lucro: null }),
    )
    return () => {
      atual = false
    }
  }, [chave])
  if (resposta?.chave !== chave) return <p className="mt-2 text-sm text-texto-suave">Calculando...</p>
  const { lucro } = resposta
  if (!lucro) return null
  const semCusto = lucro.itens.filter((item) => item.lucro === null).map((item) => item.nome)
  return (
    <div role="status" className="mt-2 rounded-md bg-rebaixado p-3 text-sm">
      <p className="font-semibold">
        {semCusto.length === lucro.itens.length ? 'Sem custo cadastrado' : `Lucro: ${formatarMoeda(lucro.lucro)}`}
      </p>
      {semCusto.length > 0 && <p>Sem custo, fora da conta: {semCusto.join(', ')}.</p>}
      <p className="text-texto-suave">Preço menos desconto e custo, antes de impostos e taxa do cartão.</p>
    </div>
  )
}

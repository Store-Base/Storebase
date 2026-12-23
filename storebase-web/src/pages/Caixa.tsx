import { ArrowDownToLine, ArrowUpFromLine, Lock, Wallet } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { ConteudoCaixa } from '../components/caixa/ConteudoCaixa'
import { FecharCaixaModal } from '../components/caixa/FecharCaixaModal'
import { MovimentoCaixaModal } from '../components/caixa/MovimentoCaixaModal'
import { Botao, Campo, Carregando, Cartao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { abrirCaixa, buscarCaixaAberto } from '../services/caixa'
import type { Caixa as DadosCaixa } from '../types'
import { textoDiferenca } from '../utils/caixa'
import { formatarDataHora, formatarMoeda } from '../utils/formatadores'

export function Caixa() {
  const { dados, falhou, recarregar } = useConsulta(buscarCaixaAberto)
  if (falhou) {
    return (
      <Vazio
        titulo="Não foi possível carregar o caixa"
        acao={
          <Botao variante="secundario" onClick={recarregar}>
            Tentar novamente
          </Botao>
        }
      />
    )
  }
  if (!dados) return <Carregando />
  return dados.caixa ? (
    <CaixaAberto caixa={dados.caixa} aoMudar={recarregar} />
  ) : (
    <AbrirCaixa aoAbrir={recarregar} />
  )
}

function AbrirCaixa({ aoAbrir }: { aoAbrir: () => void }) {
  const [texto, setTexto] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const valido = texto !== '' && Number(texto) >= 0

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!valido) return
    setSalvando(true)
    try {
      await abrirCaixa(Number(texto))
      toast.success('Caixa aberto.')
      aoAbrir()
    } catch {
      setSalvando(false)
      // Outra pessoa pode ter aberto antes.
      aoAbrir()
    }
  }

  return (
    <Cartao titulo="Abrir caixa" className="max-w-xl">
      <form onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          Nenhum caixa aberto. Conte o dinheiro que já está na gaveta, para o troco. A partir daí,
          vendas, devoluções e cancelamentos entram sozinhos no caixa.
        </p>
        <Campo
          rotulo="Dinheiro na gaveta (R$)"
          required
          autoFocus
          type="number"
          min={0}
          step={0.01}
          inputMode="decimal"
          value={texto}
          erro={tentou && !valido ? 'Informe o valor, zero ou mais.' : undefined}
          onChange={(evento) => setTexto(evento.target.value)}
        />
        <Botao type="submit" carregando={salvando} className="self-start">
          <Wallet aria-hidden className="size-4" /> Abrir caixa
        </Botao>
      </form>
    </Cartao>
  )
}

function CaixaAberto({ caixa, aoMudar }: { caixa: DadosCaixa; aoMudar: () => void }) {
  const [janela, setJanela] = useState<'REFORCO' | 'RETIRADA' | 'fechar'>()

  function fechou({ valorContado, diferenca }: DadosCaixa) {
    toast.success(
      `Caixa fechado com ${formatarMoeda(valorContado ?? 0)}. ${textoDiferenca(diferenca ?? 0)}.`,
    )
    setJanela(undefined)
    aoMudar()
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="text-lg font-semibold">Caixa aberto</p>
            <p className="text-sm text-texto-suave">
              Desde {formatarDataHora(caixa.abertoEm)}, por {caixa.abertoPor}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Botao variante="secundario" onClick={() => setJanela('REFORCO')}>
              <ArrowDownToLine aria-hidden className="size-4" /> Reforço
            </Botao>
            <Botao variante="secundario" onClick={() => setJanela('RETIRADA')}>
              <ArrowUpFromLine aria-hidden className="size-4" /> Retirada
            </Botao>
            <Botao onClick={() => setJanela('fechar')}>
              <Lock aria-hidden className="size-4" /> Fechar caixa
            </Botao>
          </div>
        </div>
      </Cartao>
      <ConteudoCaixa caixa={caixa} />

      {(janela === 'REFORCO' || janela === 'RETIRADA') && (
        <MovimentoCaixaModal
          tipo={janela}
          disponivel={caixa.valorEsperado}
          aoFechar={() => setJanela(undefined)}
          aoSalvar={() => {
            setJanela(undefined)
            aoMudar()
          }}
        />
      )}
      {janela === 'fechar' && (
        <FecharCaixaModal
          caixa={caixa}
          aoFechar={() => setJanela(undefined)}
          aoSalvar={fechou}
        />
      )}
    </div>
  )
}

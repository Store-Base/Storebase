import { type FormEvent, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoTributaria } from '../../services/tributos'
import type { ConfiguracaoTributaria } from '../../types'
import { Botao, CaixaMarcar, Campo } from '../ui'

/** Antes desse dia a lei não deixa somar IBS, CBS e Imposto Seletivo ao total da nota. */
const PRIMEIRO_DIA_POSSIVEL = '2027-01-01'

/** A caixa salva assim que a pessoa marca ou desmarca. A data, só no botão. */
export function ConfiguracaoImpostos({ inicial }: { inicial: ConfiguracaoTributaria }) {
  const [gravada, setGravada] = useState(inicial)
  const [inicio, setInicio] = useState(inicial.inicioCobranca)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(inicio)

  async function salvar(nova: ConfiguracaoTributaria, aviso: string) {
    setSalvando(true)
    try {
      await salvarConfiguracaoTributaria(nova)
      setGravada(nova)
      if (nova.inicioCobranca === inicio) marcarSalvo()
      toast.success(aviso)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  function salvarData(evento: FormEvent) {
    evento.preventDefault()
    if (inicio) void salvar({ ...gravada, inicioCobranca: inicio }, 'Data salva.')
  }

  return (
    <div className="flex flex-col gap-4">
      <CaixaMarcar
        rotulo="Calcular os impostos no pedido de venda"
        dica="O pedido de venda separa os impostos que somam ao total, como IPI e ICMS-ST, dos que já estão no preço, como o ICMS da loja. O que soma entra no valor cobrado do cliente."
        checked={gravada.reformaAtiva}
        disabled={salvando}
        onChange={(evento) =>
          void salvar(
            { ...gravada, reformaAtiva: evento.target.checked },
            evento.target.checked
              ? 'Cálculo dos impostos ligado.'
              : 'Cálculo dos impostos desligado.',
          )
        }
      />
      <form onSubmit={salvarData} noValidate className="flex max-w-xl items-start gap-2">
        <div className="flex-1">
          <Campo
            rotulo="Início da cobrança de IBS, CBS e Imposto Seletivo"
            type="date"
            value={inicio}
            onChange={(evento) => setInicio(evento.target.value)}
            erro={inicio ? undefined : 'Informe a data.'}
            dica="Antes desse dia eles só aparecem, sem somar ao total. O acordo homologado no STF em 21/12/2026 marcou 01/03/2027, e a decisão ainda vai ao plenário."
          />
          {inicio && inicio < PRIMEIRO_DIA_POSSIVEL && (
            <p role="alert" className="mt-1 text-sm font-medium text-aviso-texto">
              Em 2026 esses impostos não são cobrados. Use uma data assim só para testar.
            </p>
          )}
        </div>
        <Botao
          type="submit"
          variante="secundario"
          className="mt-6"
          disabled={salvando || !inicio || inicio === gravada.inicioCobranca}
        >
          Salvar data
        </Botao>
      </form>
      <p className="text-sm text-texto-suave">
        Os códigos e as alíquotas vêm da{' '}
        <Link to="/matriz-tributaria" className="font-medium text-destaque underline">
          matriz tributária
        </Link>
        .
      </p>
    </div>
  )
}

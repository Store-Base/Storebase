import { useCallback, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ResultadoConsulta } from '../components/ui'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { FormularioVenda } from '../components/vendas/FormularioVenda'
import { useAcesso } from '../hooks/useAcesso'
import { buscarCliente } from '../services/clientes'
import { buscarRegrasVenda } from '../services/configuracaoVenda'
import { formatarCodigo } from '../utils/formatadores'
import { carregarRepeticao } from '../utils/repeticao'
import { carregarRetomada } from '../utils/retomada'

export function NovaVenda() {
  /** A última venda registrada. */
  const [registrada, setRegistrada] = useState<number>()
  const [detalheAberto, setDetalheAberto] = useState(false)
  /** Muda para começar outra venda do zero. */
  const [vez, setVez] = useState(0)
  const [parametros, setParametros] = useSearchParams()
  const podeGuardar = useAcesso().pode('/vendas/nao-finalizadas')
  const espera = podeGuardar ? Number(parametros.get('espera')) || undefined : undefined

  const clienteId = Number(parametros.get('cliente')) || undefined

  const repeticaoId = Number(parametros.get('repeticao')) || undefined

  const consultar = useCallback(async () => {
    const [regras, retomada, cliente, repeticao] = await Promise.all([
      buscarRegrasVenda(),
      espera === undefined ? undefined : carregarRetomada(espera),
      clienteId === undefined || espera !== undefined ? undefined : buscarCliente(clienteId),
      repeticaoId === undefined || espera !== undefined ? undefined : carregarRepeticao(repeticaoId),
    ])
    return { regras, retomada, repeticao, cliente: cliente?.ativo ? cliente : undefined }
  }, [espera, clienteId, repeticaoId])

  function recomecar() {
    // Só uma das duas mudanças: juntas, a venda que saiu da espera era buscada de novo.
    if (parametros.has('espera') || parametros.has('cliente') || parametros.has('repeticao')) setParametros({}, { replace: true })
    else setVez((atual) => atual + 1)
  }

  return (
    <>
      {podeGuardar && (
        <p className="mb-3 text-right text-sm">
          <Link className="font-medium underline" to="/vendas/nao-finalizadas">
            Ver vendas não finalizadas
          </Link>
        </p>
      )}
      <ResultadoConsulta key={`${espera} ${clienteId} ${repeticaoId} ${vez}`} consultar={consultar}>
        {({ regras, retomada, repeticao, cliente }) => (
          <>
            {retomada && retomada.fora.length > 0 && (
              <p role="alert" className="mb-3 text-sm font-medium text-erro-texto">
                Ficaram de fora por estarem inativos: {retomada.fora.join(', ')}.
              </p>
            )}
            {repeticao && repeticao.fora.length > 0 && (
              <p role="alert" className="mb-3 text-sm font-medium text-erro-texto">
                Ficaram de fora por estarem inativos: {repeticao.fora.join(', ')}.
              </p>
            )}
            <FormularioVenda
              repeticao={repeticao}
              regras={regras}
              retomada={retomada}
              clienteInicial={cliente}
              aoGuardar={podeGuardar ? recomecar : undefined}
              aoRegistrar={(id) => {
                setRegistrada(id)
                setDetalheAberto(true)
                recomecar()
              }}
            />
          </>
        )}
      </ResultadoConsulta>
      {registrada !== undefined && detalheAberto && (
        <DetalheVendaModal
          id={registrada}
          titulo={`Pedido de venda ${formatarCodigo(registrada)} registrado`}
          aoFechar={() => setDetalheAberto(false)}
        />
      )}
    </>
  )
}

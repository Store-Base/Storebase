import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { useLocal } from '../../hooks/useLocal'
import { buscarSaldos } from '../../services/bancos'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import { Cartao } from '../ui'

/** Saldo de cada conta, de cada empresa e no geral, para quem tem a tela de Contas bancárias. */
export function CartaoSaldos() {
  const { telas } = useAcesso()
  if (!telas.some((tela) => tela.caminho === '/contas-bancarias')) return null
  return <Saldos />
}

function Saldos() {
  const { dados } = useConsulta(buscarSaldos)
  const { empresaId, trocar } = useLocal()
  const empresas = dados?.empresas.filter((e) => e.contas.length > 0) ?? []
  if (!empresas.length) return null
  const varias = dados!.empresas.length > 1

  return (
    <Cartao
      titulo="Saldos"
      acoes={<strong className="text-lg tabular-nums">{formatarMoeda(dados!.total)}</strong>}
    >
      <div className="flex flex-col gap-4">
        {empresas.map((empresa) => (
          <section key={empresa.empresaId}>
            {varias && (
              <h3 className="mb-1 flex justify-between text-sm font-semibold">
                <span>{empresa.empresa}</span>
                <span className="tabular-nums">{formatarMoeda(empresa.total)}</span>
              </h3>
            )}
            <ul className="grid gap-2 sm:grid-cols-2 xl:grid-cols-3">
              {empresa.contas.map((conta) => (
                <li key={conta.id}>
                  <Link
                    to={`/contas-bancarias?conta=${conta.id}`}
                    // O extrato é da empresa da conta: entra nela antes de abrir.
                    onClick={(evento) => {
                      if (!varias || empresa.empresaId === empresaId) return
                      evento.preventDefault()
                      trocar(empresa.empresaId, `/contas-bancarias?conta=${conta.id}`)
                    }}
                    className="flex items-center justify-between gap-3 rounded-md border border-l-4 border-borda px-3 py-2 hover:bg-realce"
                    style={{ borderLeftColor: conta.cor }}
                  >
                    <span className="flex min-w-0 items-center gap-2">
                      {conta.imagem && <img src={conta.imagem} alt="" className="size-6 object-contain" />}
                      <span className="min-w-0">
                        <span className="block truncate text-sm font-medium">{conta.apelido}</span>
                        <span className="block text-xs text-texto-suave">
                          {conta.ultimaConciliacao
                            ? `Conciliada em ${formatarData(conta.ultimaConciliacao)}`
                            : 'Nunca conciliada'}
                        </span>
                      </span>
                    </span>
                    <span className="shrink-0 font-semibold tabular-nums">{formatarMoeda(conta.saldo)}</span>
                  </Link>
                </li>
              ))}
            </ul>
            {empresa.caixa !== null && (
              <p className="mt-1 text-sm text-texto-suave">
                Dinheiro no caixa aberto: {formatarMoeda(empresa.caixa)} (soma no total)
              </p>
            )}
          </section>
        ))}
      </div>
    </Cartao>
  )
}

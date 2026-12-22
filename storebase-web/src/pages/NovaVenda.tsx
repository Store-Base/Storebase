import { useState } from 'react'
import { ResultadoConsulta } from '../components/ui'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { FormularioVenda } from '../components/vendas/FormularioVenda'
import { buscarRegrasVenda } from '../services/configuracaoVenda'
import { formatarCodigo } from '../utils/formatadores'

export function NovaVenda() {
  /** A última venda registrada, também usada para limpar o formulário. */
  const [registrada, setRegistrada] = useState<number>()
  const [detalheAberto, setDetalheAberto] = useState(false)

  return (
    <>
      <ResultadoConsulta consultar={buscarRegrasVenda}>
        {(regras) => (
          <FormularioVenda
            key={registrada}
            regras={regras}
            aoRegistrar={(id) => {
              setRegistrada(id)
              setDetalheAberto(true)
            }}
          />
        )}
      </ResultadoConsulta>
      {registrada !== undefined && detalheAberto && (
        <DetalheVendaModal
          id={registrada}
          titulo={`Venda ${formatarCodigo(registrada)} registrada`}
          aoFechar={() => setDetalheAberto(false)}
        />
      )}
    </>
  )
}

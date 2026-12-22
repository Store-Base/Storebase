import { useState } from 'react'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { FormularioVenda } from '../components/vendas/FormularioVenda'
import { formatarCodigo } from '../utils/formatadores'

export function NovaVenda() {
  /** A última venda registrada, também usada para limpar o formulário. */
  const [registrada, setRegistrada] = useState<number>()
  const [detalheAberto, setDetalheAberto] = useState(false)

  return (
    <>
      <FormularioVenda
        key={registrada}
        aoRegistrar={(id) => {
          setRegistrada(id)
          setDetalheAberto(true)
        }}
      />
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

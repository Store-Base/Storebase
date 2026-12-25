import { useEffect, useRef } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { Carregando } from '../components/ui'
import { concluirPlanilha } from '../services/externos'

/** Para onde o Google devolve a pessoa depois de ela permitir o acesso. */
export function PlanilhasRetorno() {
  const [parametros] = useSearchParams()
  const navegar = useNavigate()
  /** O código vale uma vez só. */
  const enviado = useRef(false)

  useEffect(() => {
    if (enviado.current) return
    enviado.current = true
    const codigo = parametros.get('code')
    const estado = parametros.get('state')
    async function concluir() {
      try {
        if (codigo && estado) {
          await concluirPlanilha(codigo, estado)
          toast.success('Conta Google ligada.')
        } else {
          toast.error('O Google não liberou o acesso.')
        }
      } catch {
        // O http.ts já mostrou o aviso.
      }
      navegar('/planilhas', { replace: true })
    }
    void concluir()
  }, [parametros, navegar])

  return <Carregando />
}

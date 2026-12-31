import { Lock } from 'lucide-react'
import { Fragment, type ReactNode } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Carregando, Vazio } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { MODULOS } from '../utils/modulos'
import type { Tela } from './telas'

export function RotaPorTela({ tela, children }: { tela: Tela; children: ReactNode }) {
  const { pode, modulos, carregandoRegime } = useAcesso()
  const [parametros] = useSearchParams()
  // Um novo pedido da busca geral recomeça a tela, mesmo que ela já esteja aberta.
  if (pode(tela.caminho)) {
    return (
      <Fragment key={`${parametros.get('busca')} ${parametros.get('abrir')}`}>{children}</Fragment>
    )
  }
  if ((tela.regimeCaixa || tela.transferencia) && carregandoRegime) return <Carregando />
  const modulo = MODULOS.find(({ codigo }) =>
    (codigo === tela.modulo || codigo === tela.moduloAdicional) && modulos && !modulos.includes(codigo))
  if (modulo) {
    return (
      <Vazio
        icone={Lock}
        titulo={`O módulo ${modulo.nome} está desligado nesta empresa`}
        descricao="Nada foi apagado. Para voltar a usar, ligue o módulo em Empresas."
      />
    )
  }
  return (
    <Vazio
      icone={Lock}
      titulo="Você não tem acesso a esta tela"
      descricao={
        tela.regimeCaixa
          ? 'O administrador liga o regime de caixa em Configurações e libera a tela em Funcionários.'
          : tela.transferencia
            ? 'O administrador liga a transferência em Configurações e libera a tela em Funcionários.'
            : 'Escolha outra opção no menu ou peça ao administrador para liberar.'
      }
    />
  )
}

import type { TrocaSenha } from '../../hooks/useTrocaSenha'
import { DICA_SENHA } from '../../utils/senha'
import { Campo } from '../ui'

export function CamposTrocaSenha({ troca: { valores, erros, mudar } }: { troca: TrocaSenha }) {
  return (
    <>
      <Campo
        rotulo="Senha atual"
        required
        type="password"
        autoComplete="current-password"
        value={valores.atual}
        onChange={(evento) => mudar('atual', evento.target.value)}
        erro={erros.atual}
      />
      <Campo
        rotulo="Nova senha"
        required
        type="password"
        autoComplete="new-password"
        value={valores.nova}
        onChange={(evento) => mudar('nova', evento.target.value)}
        erro={erros.nova}
        dica={DICA_SENHA}
      />
      <Campo
        rotulo="Repita a nova senha"
        required
        type="password"
        autoComplete="new-password"
        value={valores.repetida}
        onChange={(evento) => mudar('repetida', evento.target.value)}
        erro={erros.repetida}
      />
    </>
  )
}

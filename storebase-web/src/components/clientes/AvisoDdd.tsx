import { useEffect, useState } from 'react'
import { useIntegracoes } from '../../hooks/useIntegracoes'
import { consultarDdd } from '../../services/paineis'
import { soNumeros } from '../../utils/formatadores'

/** Avisa, sem impedir, quando o DDD de um telefone não é do estado do endereço. Só o DDD é consultado. */
export function AvisoDdd({ telefones, uf }: { telefones: string[]; uf: string }) {
  const ligado = useIntegracoes()?.ddd
  const ddds = [
    ...new Set(
      telefones
        .map(soNumeros)
        .filter((numero) => numero.length >= 10)
        .map((numero) => numero.slice(0, 2)),
    ),
  ].join(',')
  const [estados, setEstados] = useState<Record<string, string>>({})

  useEffect(() => {
    if (!ligado || !ddds) return
    for (const ddd of ddds.split(',')) {
      // Sem internet ou com DDD que não existe, não há o que avisar.
      consultarDdd(ddd).then(
        (estado) => setEstados((atuais) => ({ ...atuais, [ddd]: estado })),
        () => {},
      )
    }
  }, [ligado, ddds])

  const fora = ligado && uf ? ddds.split(',').filter((ddd) => estados[ddd] && estados[ddd] !== uf.toUpperCase()) : []
  if (fora.length === 0) return null
  return (
    <p role="status" className="text-sm text-aviso-texto">
      {fora.map((ddd) => `O DDD ${ddd} é de ${estados[ddd]}`).join('; ')}, e o endereço é de {uf.toUpperCase()}.
      Confira o número. Você pode salvar assim mesmo.
    </p>
  )
}

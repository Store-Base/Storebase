import { MapPin, Route } from 'lucide-react'
import { linkMapa, linkRota } from '../../utils/mapas'

/** Abrir o endereço e a rota no Google Maps. */
export function LinksEndereco({ endereco, alvo }: { endereco: string; alvo: string }) {
  const classe = 'rounded-md p-2 text-texto-suave hover:bg-realce hover:text-texto'
  return (
    <span className="inline-flex">
      <a className={classe} href={linkMapa(endereco)} target="_blank" rel="noreferrer" title="Ver no mapa" aria-label={`Ver no mapa: ${alvo}`}>
        <MapPin aria-hidden className="size-4" />
      </a>
      <a className={classe} href={linkRota(endereco)} target="_blank" rel="noreferrer" title="Traçar rota" aria-label={`Traçar rota: ${alvo}`}>
        <Route aria-hidden className="size-4" />
      </a>
    </span>
  )
}

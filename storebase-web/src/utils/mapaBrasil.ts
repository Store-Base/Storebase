/** Código do IBGE de cada estado, como vem na malha. */
export const UF_POR_CODIGO: Record<string, string> = {
  11: 'RO', 12: 'AC', 13: 'AM', 14: 'RR', 15: 'PA', 16: 'AP', 17: 'TO', 21: 'MA', 22: 'PI', 23: 'CE', 24: 'RN',
  25: 'PB', 26: 'PE', 27: 'AL', 28: 'SE', 29: 'BA', 31: 'MG', 32: 'ES', 33: 'RJ', 35: 'SP', 41: 'PR', 42: 'SC',
  43: 'RS', 50: 'MS', 51: 'MT', 52: 'GO', 53: 'DF',
}

export const OPCOES_UF = Object.values(UF_POR_CODIGO).sort().map((uf) => ({ valor: uf, texto: uf }))

type Ponto = [number, number]

interface Malha {
  features: {
    properties: { codarea: string }
    geometry: { type: 'Polygon'; coordinates: Ponto[][] } | { type: 'MultiPolygon'; coordinates: Ponto[][][] }
  }[]
}

export interface DesenhoMapa {
  largura: number
  altura: number
  estados: { uf: string; caminho: string }[]
}

const LARGURA = 600

/** Transforma a malha em caminhos de SVG. Projeção plana, corrigida pela latitude do meio do país. */
export function desenharMapa(geojson: string): DesenhoMapa | null {
  const malha = JSON.parse(geojson) as Malha
  const ajuste = Math.cos((14 * Math.PI) / 180)
  const estados = malha.features.map(({ properties, geometry }) => ({
    uf: UF_POR_CODIGO[properties.codarea] ?? properties.codarea,
    aneis: (geometry.type === 'Polygon' ? geometry.coordinates : geometry.coordinates.flat()).map((anel) =>
      anel.map(([lon, lat]): Ponto => [lon * ajuste, -lat]),
    ),
  }))
  let [minX, minY, maxX, maxY] = [Infinity, Infinity, -Infinity, -Infinity]
  for (const { aneis } of estados) {
    for (const anel of aneis) {
      for (const [x, y] of anel) {
        minX = Math.min(minX, x)
        minY = Math.min(minY, y)
        maxX = Math.max(maxX, x)
        maxY = Math.max(maxY, y)
      }
    }
  }
  if (!(maxX > minX && maxY > minY)) return null
  const escala = LARGURA / (maxX - minX)
  const ponto = ([x, y]: Ponto) => `${((x - minX) * escala).toFixed(1)},${((y - minY) * escala).toFixed(1)}`
  return {
    largura: LARGURA,
    altura: Math.ceil((maxY - minY) * escala),
    estados: estados.map(({ uf, aneis }) => ({
      uf,
      caminho: aneis.map((anel) => `M${anel.map(ponto).join('L')}Z`).join(''),
    })),
  }
}

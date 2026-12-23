import type { Desenho } from '../../utils/etiqueta'

/** A etiqueta ampliada, sempre em papel branco, mesmo no tema escuro. */
export function PreviaEtiqueta({
  desenho,
  largura,
  altura,
}: {
  desenho: Desenho
  largura: number
  altura: number
}) {
  return (
    <svg
      viewBox={`0 0 ${largura} ${altura}`}
      role="img"
      aria-label={desenho.elementos
        .flatMap((elemento) => (elemento.tipo === 'texto' ? [elemento.texto] : []))
        .join(', ')}
      className="max-h-72 w-full max-w-sm rounded border border-borda bg-white text-black"
    >
      {desenho.elementos.map((elemento, i) =>
        elemento.tipo === 'barra' ? (
          <rect
            key={i}
            x={elemento.x}
            y={elemento.y}
            width={elemento.largura}
            height={elemento.altura}
            fill="currentColor"
          />
        ) : (
          <text
            key={i}
            x={largura / 2}
            y={elemento.y + elemento.tamanho * 0.85}
            fontSize={elemento.tamanho}
            fontWeight={elemento.negrito ? 700 : 400}
            fontFamily="Helvetica, Arial, sans-serif"
            textAnchor="middle"
            fill="currentColor"
          >
            {elemento.texto}
          </text>
        ),
      )}
    </svg>
  )
}

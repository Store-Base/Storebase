import { BANDEIRAS } from '../../utils/bandeiras'

/** A imagem que a empresa enviou ou, sem ela, um selo com o nome. */
export function SeloBandeira({
  bandeira,
  imagem,
}: {
  bandeira: string | null | undefined
  imagem?: string | null
}) {
  const dados = BANDEIRAS.find((b) => b.codigo === bandeira)
  if (!dados) return null
  if (imagem) {
    return <img src={imagem} alt={dados.nome} className="inline-block h-5 max-w-16 object-contain" />
  }
  return (
    <span
      className="inline-flex h-5 items-center rounded px-1.5 text-[11px] font-bold whitespace-nowrap text-white"
      style={{ backgroundColor: dados.cor }}
    >
      {dados.nome}
    </span>
  )
}

/** Desenho de uma conta ou de um cartão, na cor escolhida para ela. */
export function CartaoVisual({
  nome,
  banco,
  cor,
  imagem,
  rodape,
  selo,
  inativo,
}: {
  nome: string
  banco: string | null
  cor: string
  imagem: string | null
  rodape: string
  selo?: React.ReactNode
  inativo?: boolean
}) {
  return (
    <div
      className={`relative flex aspect-[1.7] w-full max-w-72 flex-col justify-between overflow-hidden rounded-xl p-4 text-white shadow ${
        inativo ? 'opacity-50' : ''
      }`}
      // O sombreado escuro por cima mantém o texto legível em qualquer cor escolhida.
      style={{
        backgroundColor: cor,
        backgroundImage: 'linear-gradient(135deg, rgb(0 0 0 / 15%), rgb(0 0 0 / 55%))',
      }}
    >
      <div className="flex items-start justify-between gap-2">
        <span className="min-w-0">
          <span className="block truncate font-bold">{nome}</span>
          <span className="block truncate text-xs">{banco ?? ''}</span>
        </span>
        {imagem && (
          <img src={imagem} alt="" className="h-9 max-w-20 rounded bg-white/90 object-contain p-1" />
        )}
      </div>
      <div className="flex items-end justify-between gap-2">
        <span className="font-mono text-sm">{rodape}</span>
        {selo}
      </div>
    </div>
  )
}

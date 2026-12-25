import { useId } from 'react'
import { toast } from 'sonner'
import { reduzirImagem } from '../../utils/imagem'
import { Botao, Campo } from '../ui'

/** Imagem pequena em data URL, como o servidor aceita. */
export function EscolherImagem({
  rotulo,
  imagem,
  aoMudar,
}: {
  rotulo: string
  imagem: string | null
  aoMudar: (imagem: string | null) => void
}) {
  const id = useId()

  async function escolher(arquivo: File | undefined) {
    if (!arquivo) return
    try {
      aoMudar(await reduzirImagem(arquivo, 240, 250_000))
    } catch {
      toast.error('Não foi possível ler a imagem.')
    }
  }

  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className="text-sm font-medium">
        {rotulo}
      </label>
      <div className="flex flex-wrap items-center gap-2">
        {imagem && <img src={imagem} alt="" className="h-8 max-w-24 object-contain" />}
        <input
          id={id}
          type="file"
          accept="image/png,image/jpeg,image/webp"
          className="max-w-full text-sm"
          onChange={(evento) => {
            void escolher(evento.target.files?.[0])
            evento.target.value = ''
          }}
        />
        {imagem && (
          <Botao variante="discreto" onClick={() => aoMudar(null)}>
            Tirar imagem
          </Botao>
        )}
      </div>
    </div>
  )
}

export function CamposAparencia({
  cor,
  aoMudarCor,
  imagem,
  aoMudarImagem,
}: {
  cor: string
  aoMudarCor: (cor: string) => void
  imagem: string | null
  aoMudarImagem: (imagem: string | null) => void
}) {
  return (
    <>
      <Campo rotulo="Cor" type="color" value={cor} onChange={(e) => aoMudarCor(e.target.value)} />
      <EscolherImagem rotulo="Imagem ou ícone (opcional)" imagem={imagem} aoMudar={aoMudarImagem} />
    </>
  )
}

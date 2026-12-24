import { ImagePlus, Trash2 } from 'lucide-react'
import { useCallback, useId } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarFotoProduto } from '../../services/produtos'
import { reduzirImagem } from '../../utils/imagem'
import { Botao } from '../ui'

/** A foto aparece no PDV e na consulta de preço. */
export function FotoDoProduto({
  produtoId,
  nova,
  aoMudar,
}: {
  produtoId?: number
  nova: string | null | undefined
  aoMudar: (imagem: string | null) => void
}) {
  const id = useId()
  const consultar = useCallback(
    async () => (produtoId === undefined ? null : buscarFotoProduto(produtoId)),
    [produtoId],
  )
  const { dados } = useConsulta(consultar)
  const foto = nova === undefined ? dados : nova

  return (
    <div className="flex flex-wrap items-center gap-3 sm:col-span-2">
      {foto && (
        <img
          src={foto}
          alt="Foto do produto"
          className="size-20 rounded-md border border-borda bg-white object-contain"
        />
      )}
      <input
        id={id}
        type="file"
        accept="image/png,image/jpeg,image/webp"
        className="peer sr-only"
        onChange={async (evento) => {
          const campo = evento.target
          const arquivo = campo.files?.[0]
          if (!arquivo) return
          try {
            aoMudar(await reduzirImagem(arquivo))
          } catch {
            toast.error('Não foi possível ler essa imagem.')
          }
          // Permite escolher o mesmo arquivo de novo.
          campo.value = ''
        }}
      />
      <label
        htmlFor={id}
        className="inline-flex min-h-10 cursor-pointer items-center gap-2 rounded-md border border-borda-campo px-4 py-2 text-sm font-medium hover:bg-realce peer-focus-visible:outline-2 peer-focus-visible:outline-foco"
      >
        <ImagePlus aria-hidden className="size-4" /> {foto ? 'Trocar foto' : 'Adicionar foto'}
      </label>
      {foto && (
        <Botao variante="discreto" onClick={() => aoMudar(null)}>
          <Trash2 aria-hidden className="size-4" /> Tirar foto
        </Botao>
      )}
    </div>
  )
}

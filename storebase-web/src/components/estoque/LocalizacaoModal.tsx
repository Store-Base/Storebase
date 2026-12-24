import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { mudarLocalizacao } from '../../services/localizacao'
import type { ItemEstoque, NomesLocalizacao } from '../../types'
import { Botao, Campo, Modal } from '../ui'

/** Muda só o lugar do produto, para quem cuida do estoque e não do cadastro. */
export function LocalizacaoModal({
  item,
  nomes,
  aoFechar,
  aoSalvar,
}: {
  item: ItemEstoque
  nomes: NomesLocalizacao
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [local, setLocal] = useState({
    corredor: item.corredor ?? '',
    prateleira: item.prateleira ?? '',
    gaveta: item.gaveta ?? '',
  })
  const [salvando, setSalvando] = useState(false)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await mudarLocalizacao(item.produtoId, local)
      toast.success('Localização salva.')
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={`Localização: ${item.nomeProduto}`} aoFechar={aoFechar}>
      <form onSubmit={salvar} className="grid gap-4 sm:grid-cols-3">
        {(['corredor', 'prateleira', 'gaveta'] as const).map((campo) => (
          <Campo
            key={campo}
            rotulo={nomes[campo]}
            maxLength={20}
            value={local[campo]}
            onChange={(evento) => setLocal({ ...local, [campo]: evento.target.value })}
          />
        ))}
        <div className="flex justify-end gap-2 sm:col-span-3">
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}

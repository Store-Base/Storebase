import { type ChangeEvent, type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarAparencia } from '../../services/aparencia'
import { buscarModeloDocumento } from '../../services/modeloDocumento'
import type { Aparencia } from '../../types'
import { NOMES_PALETAS, type NomePaleta, PALETAS } from '../../utils/paletas'
import { reduzirImagem } from '../../utils/imagem'
import { Botao } from '../ui'

const COR_PADRAO = '#1e3a5f'

export function ConfiguracaoAparencia({ inicial }: { inicial: Aparencia }) {
  const [cor, setCor] = useState(inicial.cor)
  const [tema, setTema] = useState<NomePaleta>(inicial.tema ?? 'azul')
  const amostra = cor ?? PALETAS[tema].claro.barra
  const [logo, setLogo] = useState(inicial.logo)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo([cor, tema, logo])

  async function escolherLogo(evento: ChangeEvent<HTMLInputElement>) {
    const arquivo = evento.target.files?.[0]
    evento.target.value = ''
    if (!arquivo) return
    try {
      setLogo(await reduzirImagem(arquivo, 400, 150_000))
    } catch {
      toast.error('Não foi possível ler a imagem. Use um arquivo PNG ou JPEG.')
    }
  }

  async function usarDoComprovante() {
    try {
      const { modelo } = await buscarModeloDocumento()
      if (modelo.logo) setLogo(modelo.logo)
      else toast.warning('O comprovante desta empresa não tem logo.')
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarAparencia({ cor, tema: cor || tema === 'azul' ? null : tema, logo })
      marcarSalvo()
      // Recarrega para o menu e os botões já saírem com a escolha.
      window.location.reload()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col items-start gap-4">
      <p className="text-sm text-texto-suave">
        Vale só para a empresa em que você está. Ajuda a saber na hora em qual delas está mexendo.
      </p>
      <fieldset>
        <legend className="mb-2 text-sm font-medium">Tema de cores</legend>
        <div className="flex flex-wrap items-center gap-2">
          {NOMES_PALETAS.map((nome) => (
            <button
              key={nome}
              type="button"
              aria-label={PALETAS[nome].nome}
              title={PALETAS[nome].nome}
              aria-pressed={!cor && tema === nome}
              onClick={() => {
                setTema(nome)
                setCor(null)
              }}
              style={{ backgroundColor: PALETAS[nome].claro.barra }}
              className={`size-10 rounded-md border border-borda ${!cor && tema === nome ? 'outline-2 outline-offset-2 outline-foco' : ''}`}
            />
          ))}
          <label className="flex items-center gap-2 text-sm">
            Outra cor
            <input
              type="color"
              value={cor ?? COR_PADRAO}
              onChange={(evento) => setCor(evento.target.value)}
              className={`h-10 w-14 rounded-md border border-borda-campo ${cor ? 'outline-2 outline-offset-2 outline-foco' : ''}`}
            />
          </label>
        </div>
        <p className="mt-2 text-sm text-texto-suave">
          Quem escolher as próprias cores em Minhas preferências vê as dele.
        </p>
      </fieldset>

      <fieldset>
        <legend className="mb-2 text-sm font-medium">Logo no alto do menu</legend>
        <div className="flex flex-wrap items-center gap-3">
          <div
            className="flex h-16 w-52 items-center justify-center rounded-md px-3 text-sm font-semibold text-white"
            style={{ backgroundColor: amostra }}
          >
            {logo ? <img src={logo} alt="Logo escolhido" className="max-h-12 max-w-full" /> : 'StoreBase'}
          </div>
          <label className="inline-flex min-h-10 cursor-pointer items-center rounded-md border border-borda-campo px-4 text-sm font-medium focus-within:outline-2 focus-within:outline-foco hover:bg-realce">
            Escolher imagem
            <input type="file" accept="image/png,image/jpeg" className="sr-only" onChange={escolherLogo} />
          </label>
          <Botao variante="secundario" onClick={() => void usarDoComprovante()}>
            Usar o logo do comprovante
          </Botao>
          {logo && (
            <Botao variante="discreto" onClick={() => setLogo(null)}>
              Tirar logo
            </Botao>
          )}
        </div>
      </fieldset>

      <Botao type="submit" carregando={salvando}>
        Salvar
      </Botao>
    </form>
  )
}

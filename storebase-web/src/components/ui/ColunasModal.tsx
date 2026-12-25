import { ArrowDown, ArrowUp } from 'lucide-react'
import { useState } from 'react'
import { type ColunaGuardada, LARGURAS, type Largura } from '../../utils/layoutLista'
import { Botao } from './Botao'
import { BotaoIcone } from './BotaoIcone'
import { Modal } from './Modal'
import { CLASSE_CONTROLE } from './controle'

interface ColunasModalProps {
  inicial: ColunaGuardada[]
  aoFechar: () => void
  /** Nulo volta ao padrão. */
  aoGuardar: (colunas: ColunaGuardada[] | null) => void
}

export function ColunasModal({ inicial, aoFechar, aoGuardar }: ColunasModalProps) {
  const [colunas, setColunas] = useState(inicial)

  function mover(posicao: number, passo: number) {
    const nova = [...colunas]
    ;[nova[posicao], nova[posicao + passo]] = [nova[posicao + passo], nova[posicao]]
    setColunas(nova)
  }

  const mudar = (posicao: number, mudanca: Partial<ColunaGuardada>) =>
    setColunas(colunas.map((coluna, i) => (i === posicao ? { ...coluna, ...mudanca } : coluna)))

  return (
    <Modal
      aberto
      titulo="Colunas da lista"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="discreto" onClick={() => aoGuardar(null)}>
            Voltar ao padrão
          </Botao>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao disabled={!colunas.some(({ visivel }) => visivel)} onClick={() => aoGuardar(colunas)}>
            Salvar
          </Botao>
        </>
      }
    >
      <p className="mb-3 text-sm text-texto-suave">Vale só para você. Marque o que quer ver, na ordem que quiser.</p>
      <ul className="flex flex-col divide-y divide-borda">
        {colunas.map((coluna, i) => (
          <li key={coluna.titulo} className="flex items-center gap-2 py-1.5">
            <label className="flex flex-1 items-center gap-2 text-sm font-medium">
              <input
                type="checkbox"
                className="size-4 accent-primaria"
                checked={coluna.visivel}
                onChange={(evento) => mudar(i, { visivel: evento.target.checked })}
              />
              {coluna.titulo}
            </label>
            <select
              aria-label={`Largura de ${coluna.titulo}`}
              className={`${CLASSE_CONTROLE} w-36!`}
              value={coluna.largura}
              onChange={(evento) => mudar(i, { largura: evento.target.value as Largura })}
            >
              {LARGURAS.map(({ valor, texto }) => (
                <option key={valor} value={valor}>
                  {texto}
                </option>
              ))}
            </select>
            <BotaoIcone icone={ArrowUp} dica="Subir" alvo={coluna.titulo} disabled={i === 0} onClick={() => mover(i, -1)} />
            <BotaoIcone
              icone={ArrowDown}
              dica="Descer"
              alvo={coluna.titulo}
              disabled={i === colunas.length - 1}
              onClick={() => mover(i, 1)}
            />
          </li>
        ))}
      </ul>
    </Modal>
  )
}

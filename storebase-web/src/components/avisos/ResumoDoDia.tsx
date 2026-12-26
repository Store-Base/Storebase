import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { buscarResumoDoDia, desligarResumoDoDia, marcarResumoVisto } from '../../services/avisos'
import type { ResumoDoDia as Resumo } from '../../types/avisos'
import { Botao, Modal } from '../ui'

/** Na primeira entrada do dia, o que pede atenção, conforme o acesso de cada um. */
export function ResumoDoDia() {
  const [resumo, setResumo] = useState<Resumo | null>(null)

  useEffect(() => {
    let atual = true
    buscarResumoDoDia().then(
      (dados) => atual && dados.mostrar && setResumo(dados),
      // Sem o resumo, o sistema abre normalmente.
      () => {},
    )
    return () => {
      atual = false
    }
  }, [])

  if (!resumo) return null

  function fechar() {
    setResumo(null)
    void marcarResumoVisto().catch(() => {})
  }

  return (
    <Modal
      aberto
      titulo="Resumo do dia"
      aoFechar={fechar}
      rodape={
        <>
          <Botao
            variante="discreto"
            onClick={() => {
              void desligarResumoDoDia(true).catch(() => {})
              fechar()
            }}
          >
            Não mostrar mais
          </Botao>
          <Botao onClick={fechar}>Entendi</Botao>
        </>
      }
    >
      <div className="flex max-h-[60dvh] flex-col gap-4 overflow-y-auto">
        {resumo.secoes.map((secao) => (
          <section key={secao.titulo}>
            <h3 className="font-semibold">
              <Link to={secao.caminho} onClick={fechar} className="hover:underline">
                {secao.titulo}
              </Link>
            </h3>
            <ul className="text-sm text-texto-suave">
              {secao.linhas.map((linha, indice) => (
                <li key={indice}>{linha}</li>
              ))}
            </ul>
          </section>
        ))}
        <p className="text-xs text-texto-suave">Dá para ligar de novo em Configurações, Minhas preferências.</p>
      </div>
    </Modal>
  )
}

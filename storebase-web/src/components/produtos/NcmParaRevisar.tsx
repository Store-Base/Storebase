import { useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { problemasNcm } from '../../services/notas'
import { Botao, Modal, Tabela } from '../ui'

/** Produtos sem NCM ou com um código que não está na tabela. Sem nenhum, não aparece. */
export function NcmParaRevisar({ aoEditar }: { aoEditar: (id: number) => void }) {
  const [aberto, setAberto] = useState(false)
  const { dados, recarregar } = useConsulta(problemasNcm)
  if (!dados?.length) return null

  return (
    <>
      <Botao
        variante="secundario"
        onClick={() => {
          recarregar()
          setAberto(true)
        }}
      >
        NCM para revisar ({dados.length})
      </Botao>
      {aberto && (
        <Modal aberto largura="grande" titulo="NCM para revisar" aoFechar={() => setAberto(false)}>
          <Tabela
            legenda="Produtos com NCM para revisar"
            colunas={[
              { titulo: 'Produto', celula: (p) => `${p.nome} (${p.codigo ?? ''})` },
              { titulo: 'NCM', celula: (p) => p.ncm ?? '' },
              { titulo: 'Problema', celula: (p) => p.motivo },
              {
                titulo: 'Ações',
                celula: (p) => (
                  <Botao
                    variante="secundario"
                    onClick={() => {
                      setAberto(false)
                      aoEditar(p.produtoId)
                    }}
                  >
                    Corrigir
                  </Botao>
                ),
              },
            ]}
            linhas={dados}
            chave={(p) => p.produtoId}
          />
        </Modal>
      )}
    </>
  )
}

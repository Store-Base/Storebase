import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarHistoricoPreco } from '../../services/produtos'
import type { HistoricoPreco, Produto } from '../../types'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { Botao, type Coluna, Modal, Tabela, Vazio } from '../ui'

const COLUNAS: Coluna<HistoricoPreco>[] = [
  { titulo: 'Data', celula: (linha) => formatarDataHora(linha.dataAlteracao) },
  { titulo: 'Preço anterior', numerica: true, celula: (l) => formatarMoeda(l.precoAnterior) },
  { titulo: 'Preço novo', numerica: true, celula: (l) => formatarMoeda(l.precoNovo) },
  { titulo: 'Custo anterior', numerica: true, celula: (l) => formatarMoeda(l.custoAnterior) },
  { titulo: 'Custo novo', numerica: true, celula: (l) => formatarMoeda(l.custoNovo) },
]

export function HistoricoPrecoModal({
  produto,
  aoFechar,
}: {
  produto: Produto
  aoFechar: () => void
}) {
  const consultar = useCallback(() => listarHistoricoPreco(produto.id), [produto.id])
  const { dados, carregando, falhou } = useConsulta(consultar)

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Histórico de preço: ${formatarCodigo(produto.id)} ${produto.nome}`}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      <Tabela
        legenda="Alterações de preço e custo"
        colunas={COLUNAS}
        linhas={dados ?? []}
        chave={(linha) => linha.id}
        carregando={carregando}
        vazio={
          <Vazio
            titulo={
              falhou
                ? 'Não foi possível carregar o histórico'
                : 'Nenhuma alteração de preço registrada'
            }
          />
        }
      />
    </Modal>
  )
}

import { Pencil, Plus, Tags, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { FormularioCategoria } from '../components/produtos/FormularioCategoria'
import {
  Botao,
  BotaoIcone,
  Cartao,
  type Coluna,
  Confirmacao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirCategoria, listarCategorias } from '../services/categorias'
import type { Categoria } from '../types'

function textoLimite(limite: number | null): string {
  if (limite === null) return 'Sem limite'
  return limite === 0 ? 'Não aceita desconto' : `Até ${limite.toLocaleString('pt-BR')}%`
}

export function Categorias() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarCategorias)
  /** Categoria em edição, ou "nova". */
  const [formulario, setFormulario] = useState<Categoria | 'nova'>()
  const [aExcluir, setAExcluir] = useState<Categoria>()
  const [ocupado, setOcupado] = useState(false)

  async function excluir(categoria: Categoria) {
    setOcupado(true)
    try {
      await excluirCategoria(categoria.id)
      toast.success('Categoria excluída.')
      setAExcluir(undefined)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const colunas: Coluna<Categoria>[] = [
    { titulo: 'Nome', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Limite de desconto', celula: ({ limiteDesconto }) => textoLimite(limiteDesconto) },
    { titulo: 'Produtos', numerica: true, celula: ({ produtos }) => produtos },
    {
      titulo: 'Ações',
      celula: (categoria) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={categoria.nome}
            onClick={() => setFormulario(categoria)}
          />
          <BotaoIcone
            icone={Trash2}
            dica={categoria.produtos > 0 ? 'Categoria em uso' : 'Excluir'}
            alvo={categoria.nome}
            disabled={categoria.produtos > 0}
            onClick={() => setAExcluir(categoria)}
          />
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          O limite vale para todos os produtos da categoria. Desconto acima dele não passa no pedido de venda
          nem no orçamento.
        </p>
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova categoria
        </Botao>
      </div>
      <Tabela
        ajustavel
        legenda="Categorias"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as categorias"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Tags} titulo="Nenhuma categoria cadastrada" />
          )
        }
      />

      {formulario && (
        <FormularioCategoria
          categoria={formulario === 'nova' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir categoria"
        mensagem={`"${aExcluir?.nome}" sai do cadastro. Nenhum produto usa essa categoria.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && void excluir(aExcluir)}
      />
    </Cartao>
  )
}

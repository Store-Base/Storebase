import { Factory, Plus } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { FormularioReceita } from '../components/producao/FormularioReceita'
import { Produzir } from '../components/producao/Produzir'
import { Botao, Cartao, Confirmacao, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirReceita, listarProducoes, listarReceitas } from '../services/v45'
import type { Receita } from '../types/v45'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../utils/formatadores'
import { formatarQuantidade } from '../utils/quantidade'

export function Producao() {
  const receitas = useConsulta(listarReceitas)
  const feitas = useConsulta(listarProducoes)
  const [editando, setEditando] = useState<Receita | null>()
  const [produzindo, setProduzindo] = useState<Receita>()
  const [excluindo, setExcluindo] = useState<Receita>()

  async function excluir() {
    try {
      await excluirReceita(excluindo!.id)
      toast.success('Receita excluída.')
      receitas.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
    setExcluindo(undefined)
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao
        titulo="Receitas"
        acoes={
          <Botao onClick={() => setEditando(null)}>
            <Plus aria-hidden className="size-4" /> Nova receita
          </Botao>
        }
      >
        <TabelaPaginada
          ajustavel
          legenda="Receitas"
          linhas={receitas.dados ?? []}
          chave={({ id }) => id}
          carregando={receitas.carregando}
          vazio={<Vazio icone={Factory} titulo="Nenhuma receita ainda" />}
          colunas={[
            { titulo: 'Produto', celula: ({ produto }) => <span className="font-medium">{produto}</span> },
            { titulo: 'Unidades por lote', numerica: true, celula: ({ rendimento }) => rendimento },
            { titulo: 'Matérias-primas', celula: ({ itens }) => itens.map((i) => `${formatarQuantidade(i.quantidade)} ${i.nome}`).join(', ') },
            {
              titulo: 'Ações',
              celula: (receita) => (
                <div className="flex flex-wrap gap-2">
                  <Botao onClick={() => setProduzindo(receita)}>Produzir</Botao>
                  <Botao variante="secundario" onClick={() => setEditando(receita)}>
                    Editar
                  </Botao>
                  <Botao variante="discreto" onClick={() => setExcluindo(receita)}>
                    Excluir
                  </Botao>
                </div>
              ),
            },
          ]}
        />
      </Cartao>
      <Cartao titulo="Produções feitas">
        <TabelaPaginada
          ajustavel
          legenda="Produções"
          linhas={feitas.dados ?? []}
          chave={({ id }) => id}
          carregando={feitas.carregando}
          colunas={[
            { titulo: 'Número', celula: ({ id }) => formatarCodigo(id) },
            { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
            { titulo: 'Produto', celula: ({ produto }) => produto },
            { titulo: 'Unidades', numerica: true, celula: ({ quantidade }) => quantidade },
            { titulo: 'Custo por unidade', numerica: true, celula: ({ custoUnitario }) => formatarMoeda(custoUnitario) },
            { titulo: 'Por', celula: ({ funcionario }) => funcionario },
          ]}
        />
      </Cartao>
      {editando !== undefined && (
        <FormularioReceita
          receita={editando}
          aoFechar={() => setEditando(undefined)}
          aoSalvar={() => {
            setEditando(undefined)
            receitas.recarregar()
          }}
        />
      )}
      {produzindo && (
        <Produzir
          receita={produzindo}
          aoFechar={() => setProduzindo(undefined)}
          aoProduzir={() => {
            setProduzindo(undefined)
            receitas.recarregar()
            feitas.recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== undefined}
        titulo="Excluir receita"
        mensagem={`A receita de ${excluindo?.produto ?? ''} sai da lista. As produções já feitas continuam.`}
        textoConfirmar="Excluir"
        aoConfirmar={() => void excluir()}
        aoCancelar={() => setExcluindo(undefined)}
      />
    </div>
  )
}

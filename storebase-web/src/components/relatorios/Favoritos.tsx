import { Star, Trash2 } from 'lucide-react'
import { type FormEvent, use, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { FavoritosContext } from '../../contexts/FavoritosContext'
import { excluirFavorito, salvarFavorito } from '../../services/favoritos'
import type { Favorito, FiltrosFavorito } from '../../types/favorito'
import { Botao, Campo, Confirmacao, Modal, Selecao } from '../ui'

interface Props {
  /** O que está na tela agora. `fixo` guarda as datas, sem acompanhar o calendário. */
  filtros: (fixo: boolean) => FiltrosFavorito
  /** Há datas que podem acompanhar o dia de hoje ou ficar fixas. */
  perguntarSeAcompanha?: boolean
}

/** Escolher, salvar, atualizar e excluir os favoritos de um relatório. O aberto fica no endereço. */
export function Favoritos({ filtros, perguntarSeAcompanha = false }: Props) {
  const { pathname } = useLocation()
  const [parametros, setParametros] = useSearchParams()
  const { favoritos, recarregar } = use(FavoritosContext)
  const daTela = favoritos.filter((favorito) => favorito.tela === pathname)
  const atual = daTela.find(({ id }) => id === Number(parametros.get('favorito')))
  const [janela, setJanela] = useState<'novo' | 'alterar'>()
  const [excluindo, setExcluindo] = useState(false)

  function marcar(id?: number) {
    setParametros(
      (anteriores) => {
        const novos = new URLSearchParams(anteriores)
        if (id) novos.set('favorito', String(id))
        else novos.delete('favorito')
        return novos
      },
      { replace: true },
    )
  }

  async function excluir(favorito: Favorito) {
    try {
      await excluirFavorito(favorito.id)
      toast.success('Favorito excluído.')
      marcar()
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setExcluindo(false)
    }
  }

  return (
    <div className="flex flex-wrap items-end gap-2">
      {daTela.length > 0 && (
        <Selecao
          rotulo="Favorito"
          textoVazio="Nenhum"
          opcoes={daTela.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
          value={atual ? String(atual.id) : ''}
          onChange={(evento) => marcar(Number(evento.target.value) || undefined)}
        />
      )}
      <Botao variante="secundario" onClick={() => setJanela('novo')}>
        <Star aria-hidden className="size-4" /> Salvar como favorito
      </Botao>
      {atual && (
        <>
          <Botao variante="secundario" onClick={() => setJanela('alterar')}>
            Atualizar favorito
          </Botao>
          <Botao variante="discreto" onClick={() => setExcluindo(true)}>
            <Trash2 aria-hidden className="size-4" /> Excluir favorito
          </Botao>
        </>
      )}
      {janela && (
        <Formulario
          favorito={janela === 'alterar' ? atual : undefined}
          tela={pathname}
          filtros={filtros}
          perguntarSeAcompanha={perguntarSeAcompanha}
          aoFechar={() => setJanela(undefined)}
          aoSalvar={(id) => {
            setJanela(undefined)
            recarregar()
            marcar(id)
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo && atual !== undefined}
        titulo="Excluir favorito"
        mensagem={`"${atual?.nome}" sai dos seus favoritos. O que aparece na tela continua igual.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(false)}
        aoConfirmar={() => atual && void excluir(atual)}
      />
    </div>
  )
}

function Formulario({
  favorito,
  tela,
  filtros,
  perguntarSeAcompanha,
  aoFechar,
  aoSalvar,
}: {
  favorito?: Favorito
  tela: string
  filtros: (fixo: boolean) => FiltrosFavorito
  perguntarSeAcompanha: boolean
  aoFechar: () => void
  aoSalvar: (id: number) => void
}) {
  const [nome, setNome] = useState(favorito?.nome ?? '')
  const [datas, setDatas] = useState('acompanhar')
  const [salvando, setSalvando] = useState(false)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      const dados = { tela, nome, filtros: filtros(datas === 'fixas') }
      const id = await salvarFavorito(dados, favorito?.id)
      toast.success(tela === '/quadro' ? 'Favorito salvo.' : 'Favorito salvo. Ele aparece no menu Relatórios.')
      aoSalvar(id)
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={favorito ? 'Atualizar favorito' : 'Salvar como favorito'} aoFechar={aoFechar}>
      <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col gap-4">
        <Campo
          rotulo="Nome"
          required
          maxLength={60}
          placeholder="Vendas do mês"
          value={nome}
          onChange={(evento) => setNome(evento.target.value)}
        />
        {perguntarSeAcompanha && (
          <Selecao
            rotulo="Datas"
            opcoes={[
              { valor: 'acompanhar', texto: 'Acompanhar o dia de hoje' },
              { valor: 'fixas', texto: 'Guardar exatamente estas' },
            ]}
            value={datas}
            onChange={(evento) => setDatas(evento.target.value)}
          />
        )}
        <p className="text-sm text-texto-suave">
          Guarda os filtros que estão na tela. O favorito é só seu.
        </p>
        <div className="flex justify-end gap-2">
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

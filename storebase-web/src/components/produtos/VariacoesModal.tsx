import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { gerarVariacoes, listarVariacoes } from '../../services/produtos'
import type { Produto } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, type Coluna, Modal, Selecao, Tabela, Vazio } from '../ui'

/** Separados por vírgula, sem repetidos. */
function lista(texto: string): string[] {
  const vistos = new Set<string>()
  return texto
    .split(',')
    .map((parte) => parte.trim())
    .filter((parte) => parte && !vistos.has(parte.toLowerCase()) && vistos.add(parte.toLowerCase()))
}

export function VariacoesModal({
  produto,
  aoFechar,
  aoMudar,
}: {
  produto: Produto
  aoFechar: () => void
  aoMudar: () => void
}) {
  const consultar = useCallback(() => listarVariacoes(produto.id), [produto.id])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [tamanhos, setTamanhos] = useState('')
  const [cores, setCores] = useState('')
  const [atualTamanho, setAtualTamanho] = useState('')
  const [atualCor, setAtualCor] = useState('')
  const [gerando, setGerando] = useState(false)
  const primeira = dados?.length === 0
  const opcoes = (textos: string[]) => textos.map((texto) => ({ valor: texto, texto }))

  async function gerar(evento: FormEvent) {
    evento.preventDefault()
    const grade = { tamanhos: lista(tamanhos), cores: lista(cores) }
    if (grade.tamanhos.length + grade.cores.length === 0) {
      toast.warning('Informe ao menos um tamanho ou uma cor.')
      return
    }
    if (primeira && ((grade.tamanhos.length > 0 && !atualTamanho) || (grade.cores.length > 0 && !atualCor))) {
      toast.warning('Diga qual tamanho e cor é o produto já cadastrado.')
      return
    }
    setGerando(true)
    try {
      const criadas = await gerarVariacoes(produto.id, {
        ...grade,
        atualTamanho: atualTamanho || null,
        atualCor: atualCor || null,
      })
      toast.success(`${criadas} ${criadas === 1 ? 'variação criada' : 'variações criadas'}.`)
      setTamanhos('')
      setCores('')
      recarregar()
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setGerando(false)
    }
  }

  const colunas: Coluna<Produto>[] = [
    { titulo: 'Cor', celula: ({ cor }) => cor },
    { titulo: 'Tamanho', celula: ({ tamanho }) => tamanho },
    { titulo: 'Referência', celula: ({ codigo }) => codigo },
    { titulo: 'Preço', numerica: true, celula: ({ precoVenda }) => formatarMoeda(precoVenda) },
    { titulo: 'Estoque', numerica: true, celula: ({ quantidadeEstoque }) => quantidadeEstoque },
  ]

  return (
    <Modal aberto titulo={`Variações: ${produto.nomeModelo ?? produto.nome}`} largura="grande" aoFechar={aoFechar}>
      <Tabela
        legenda="Variações do produto"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={<Vazio titulo="Este produto ainda não tem variações" />}
      />
      <form onSubmit={gerar} noValidate className="mt-4 grid gap-4 sm:grid-cols-2">
        <Campo
          rotulo="Tamanhos"
          placeholder="P, M, G"
          dica="Separados por vírgula."
          value={tamanhos}
          onChange={(e) => {
            setTamanhos(e.target.value)
            setAtualTamanho('')
          }}
        />
        <Campo
          rotulo="Cores"
          placeholder="Azul, Preto"
          dica="Separadas por vírgula."
          value={cores}
          onChange={(e) => {
            setCores(e.target.value)
            setAtualCor('')
          }}
        />
        {primeira && lista(tamanhos).length > 0 && (
          <Selecao
            rotulo="Tamanho do produto já cadastrado"
            textoVazio="Escolha"
            opcoes={opcoes(lista(tamanhos))}
            value={atualTamanho}
            onChange={(e) => setAtualTamanho(e.target.value)}
          />
        )}
        {primeira && lista(cores).length > 0 && (
          <Selecao
            rotulo="Cor do produto já cadastrado"
            textoVazio="Escolha"
            opcoes={opcoes(lista(cores))}
            value={atualCor}
            onChange={(e) => setAtualCor(e.target.value)}
          />
        )}
        <p className="text-sm text-texto-suave sm:col-span-2">
          Cada combinação vira um produto, com estoque, referência e preço próprios.
          {primeira && ' O estoque atual fica com a combinação que você escolher para o produto já cadastrado, e o nome dele ganha a cor e o tamanho.'}
          {' '}Para mudar o preço de todas, use Produtos, Reajuste.
        </p>
        <div className="sm:col-span-2">
          <Botao type="submit" carregando={gerando}>
            Criar variações
          </Botao>
        </div>
      </form>
    </Modal>
  )
}

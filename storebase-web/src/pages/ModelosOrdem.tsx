import { ClipboardList, Pencil, Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { LinhasDeServico } from '../components/notas/LinhasDeServico'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import {
  AreaTexto,
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Modal,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirModelo, listarModelos, salvarModelo } from '../services/ordens'
import type { ModeloOrdem, Produto } from '../types'
import { combinaComBusca } from '../utils/busca'
import { itemDe, linhaDe, type LinhaServico, linhasValidas } from '../utils/linhaServico'
import { formatarQuantidade, lerQuantidade, quantidadeValida } from '../utils/quantidade'

/** Os serviços que se repetem: a ordem aberta por um modelo já vem com peças, mão de obra e conferência. */
export function ModelosOrdem() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarModelos)
  const [busca, setBusca] = useState('')
  const [aberto, setAberto] = useState<ModeloOrdem | 'novo'>()
  const [aExcluir, setAExcluir] = useState<ModeloOrdem>()

  const colunas: Coluna<ModeloOrdem>[] = [
    { titulo: 'Modelo', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Equipamento', celula: ({ equipamento }) => equipamento },
    { titulo: 'Peças', numerica: true, celula: ({ itens }) => itens.length },
    { titulo: 'Serviços', numerica: true, celula: ({ servicos }) => servicos.length },
    { titulo: 'Conferência', numerica: true, celula: ({ conferencia }) => conferencia.length },
    {
      titulo: 'Ações',
      celula: (modelo) => (
        <div className="flex gap-1">
          <BotaoIcone icone={Pencil} dica="Editar" alvo={modelo.nome} onClick={() => setAberto(modelo)} />
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={modelo.nome} onClick={() => setAExcluir(modelo)} />
        </div>
      ),
    },
  ]

  async function excluir() {
    try {
      await excluirModelo(aExcluir!.id)
      toast.success('Modelo excluído.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(undefined)
    }
  }

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo rotulo="Buscar" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} />
        </div>
        <Botao onClick={() => setAberto('novo')}>
          <Plus aria-hidden className="size-4" /> Novo modelo
        </Botao>
      </div>
      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Modelos de ordem"
        colunas={colunas}
        linhas={(dados ?? []).filter((m) => combinaComBusca(busca, m.id, [m.nome, m.equipamento]))}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio icone={ClipboardList} titulo={falhou ? 'Não foi possível carregar' : 'Nenhum modelo cadastrado'} />
        }
      />
      {aberto && (
        <Formulario
          modelo={aberto === 'novo' ? null : aberto}
          aoFechar={() => setAberto(undefined)}
          aoSalvar={() => {
            setAberto(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir modelo"
        mensagem={`Excluir ${aExcluir?.nome}? As ordens já abertas continuam como estão.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => void excluir()}
      />
    </Cartao>
  )
}

function Formulario({
  modelo,
  aoFechar,
  aoSalvar,
}: {
  modelo: ModeloOrdem | null
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [campos, setCampos] = useState({
    nome: modelo?.nome ?? '',
    equipamento: modelo?.equipamento ?? '',
    defeito: modelo?.defeito ?? '',
    servico: modelo?.servico ?? '',
    garantiaDias: String(modelo?.garantiaDias ?? ''),
    conferencia: modelo?.conferencia.join('\n') ?? '',
  })
  const [servicos, setServicos] = useState<LinhaServico[]>(modelo?.servicos.map(linhaDe) ?? [])
  const [pecas, setPecas] = useState(
    modelo?.itens.map((p) => ({ produtoId: p.produtoId, nome: p.nome, quantidade: formatarQuantidade(p.quantidade) })) ??
      [],
  )
  const [salvando, setSalvando] = useState(false)
  const campo = (nome: keyof typeof campos) => ({
    value: campos[nome],
    onChange: (e: { target: { value: string } }) => setCampos((a) => ({ ...a, [nome]: e.target.value })),
  })
  const valido = linhasValidas(servicos) && pecas.every((p) => quantidadeValida(p.quantidade))

  function adicionar(produto: Produto) {
    setPecas((atuais) =>
      atuais.some((p) => p.produtoId === produto.id)
        ? atuais
        : [...atuais, { produtoId: produto.id, nome: produto.nome, quantidade: '1' }],
    )
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!valido) {
      toast.error('Confira as quantidades e as linhas de serviço.')
      return
    }
    setSalvando(true)
    try {
      await salvarModelo(
        {
          nome: campos.nome,
          equipamento: campos.equipamento || null,
          defeito: campos.defeito || null,
          servico: campos.servico || null,
          garantiaDias: campos.garantiaDias ? Number(campos.garantiaDias) : null,
          itens: pecas.map((p) => ({ produtoId: p.produtoId, quantidade: lerQuantidade(p.quantidade) })),
          servicos: servicos.map(itemDe),
          conferencia: campos.conferencia.split('\n').map((l) => l.trim()).filter(Boolean),
        },
        modelo?.id,
      )
      toast.success('Modelo salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={modelo ? 'Editar modelo' : 'Novo modelo'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} className="flex flex-col gap-4">
        <Campo rotulo="Nome do modelo" required maxLength={120} placeholder="Troca de tela" {...campo('nome')} />
        <div className="grid gap-4 sm:grid-cols-[1fr_10rem]">
          <Campo rotulo="Equipamento ou serviço" maxLength={160} {...campo('equipamento')} />
          <Campo rotulo="Garantia (dias)" type="number" min={0} step={1} {...campo('garantiaDias')} />
        </div>
        <AreaTexto rotulo="Defeito ou pedido" maxLength={1000} {...campo('defeito')} />
        <AreaTexto rotulo="Serviço executado" maxLength={1000} {...campo('servico')} />
        <LinhasDeServico linhas={servicos} aoMudar={setServicos} />
        <BuscaProduto rotulo="Adicionar peça" aoEscolher={adicionar} />
        {pecas.length > 0 && (
          <ul aria-label="Peças" className="flex flex-col gap-2">
            {pecas.map((peca) => (
              <li key={peca.produtoId} className="flex items-end gap-2 rounded-md border border-borda px-3 py-2">
                <p className="flex-1 text-sm font-medium">{peca.nome}</p>
                <div className="w-24">
                  <Campo
                    rotulo="Qtd."
                    inputMode="decimal"
                    value={peca.quantidade}
                    onChange={(e) =>
                      setPecas((atuais) =>
                        atuais.map((p) => (p.produtoId === peca.produtoId ? { ...p, quantidade: e.target.value } : p)),
                      )
                    }
                  />
                </div>
                <BotaoIcone
                  icone={Trash2}
                  dica="Remover"
                  alvo={peca.nome}
                  onClick={() => setPecas((atuais) => atuais.filter((p) => p.produtoId !== peca.produtoId))}
                />
              </li>
            ))}
          </ul>
        )}
        <AreaTexto
          rotulo="Lista de conferência"
          dica="Um item por linha. A ordem nova recebe a lista para marcar."
          rows={5}
          {...campo('conferencia')}
        />
      </form>
    </Modal>
  )
}

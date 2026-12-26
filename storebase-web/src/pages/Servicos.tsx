import { Pencil, Plus, Trash2, Wrench } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { Botao, BotaoIcone, Campo, Cartao, type Coluna, Confirmacao, Modal, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirServico, listarServicos, salvarServico } from '../services/nfse'
import type { Servico } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarMoeda } from '../utils/formatadores'

/** A tabela de serviços, que a ordem e a NFS-e usam. */
export function Servicos() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarServicos)
  const [busca, setBusca] = useState('')
  const [aberto, setAberto] = useState<Servico | 'novo'>()
  const [aExcluir, setAExcluir] = useState<Servico>()

  const colunas: Coluna<Servico>[] = [
    { titulo: 'Serviço', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Tempo', celula: ({ minutos }) => minutos && `${minutos} min` },
    { titulo: 'Código LC 116', celula: ({ codigo }) => codigo },
    { titulo: 'ISS', numerica: true, celula: ({ aliquotaIss }) => aliquotaIss !== null && `${aliquotaIss}%` },
    { titulo: 'Preço', numerica: true, celula: ({ preco }) => formatarMoeda(preco) },
    {
      titulo: 'Ações',
      celula: (servico) => (
        <div className="flex gap-1">
          <BotaoIcone icone={Pencil} dica="Editar" alvo={servico.nome} onClick={() => setAberto(servico)} />
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={servico.nome} onClick={() => setAExcluir(servico)} />
        </div>
      ),
    },
  ]

  async function excluir() {
    try {
      await excluirServico(aExcluir!.id)
      toast.success('Serviço excluído.')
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
          <Plus aria-hidden className="size-4" /> Novo serviço
        </Botao>
      </div>
      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Serviços"
        colunas={colunas}
        linhas={(dados ?? []).filter((s) => combinaComBusca(busca, s.id, [s.nome, s.codigo]))}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio icone={Wrench} titulo={falhou ? 'Não foi possível carregar' : 'Nenhum serviço cadastrado'} />
        }
      />
      {aberto && (
        <Formulario
          servico={aberto === 'novo' ? null : aberto}
          aoFechar={() => setAberto(undefined)}
          aoSalvar={() => {
            setAberto(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir serviço"
        mensagem={`Excluir ${aExcluir?.nome}? As ordens antigas continuam como estão.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => void excluir()}
      />
    </Cartao>
  )
}

function Formulario({
  servico,
  aoFechar,
  aoSalvar,
}: {
  servico: Servico | null
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [campos, setCampos] = useState({
    nome: servico?.nome ?? '',
    preco: String(servico?.preco ?? ''),
    minutos: String(servico?.minutos ?? ''),
    codigo: servico?.codigo ?? '',
    aliquotaIss: String(servico?.aliquotaIss ?? ''),
  })
  const [salvando, setSalvando] = useState(false)
  const campo = (nome: keyof typeof campos) => ({
    value: campos[nome],
    onChange: (e: { target: { value: string } }) => setCampos((a) => ({ ...a, [nome]: e.target.value })),
  })
  const numero = (texto: string) => (texto === '' ? null : Number(texto))

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarServico({
        id: servico?.id,
        nome: campos.nome,
        preco: Number(campos.preco),
        minutos: numero(campos.minutos),
        codigo: campos.codigo || null,
        aliquotaIss: numero(campos.aliquotaIss),
      })
      toast.success('Serviço salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={servico ? 'Editar serviço' : 'Novo serviço'}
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
        <Campo rotulo="Nome" required maxLength={120} {...campo('nome')} />
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo rotulo="Preço (R$)" type="number" min={0} step="0.01" required {...campo('preco')} />
          <Campo rotulo="Tempo (minutos)" type="number" min={1} step={1} {...campo('minutos')} />
          <Campo
            rotulo="Código da LC 116"
            maxLength={6}
            placeholder="14.01"
            dica="Item da lista de serviços. Confirme com o contador."
            {...campo('codigo')}
          />
          <Campo
            rotulo="Alíquota do ISS (%)"
            type="number"
            min={0}
            max={5}
            step="0.01"
            dica="Vazio, vale a padrão da NFS-e."
            {...campo('aliquotaIss')}
          />
        </div>
      </form>
    </Modal>
  )
}

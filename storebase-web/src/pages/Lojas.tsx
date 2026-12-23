import { Pencil, Plus, Store } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Modal,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useLocal } from '../hooks/useLocal'
import { atualizarLoja, cadastrarLoja, listarLojas } from '../services/empresas'
import type { Loja } from '../types'

export function Lojas() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarLojas)
  const local = useLocal()
  /** Loja em edição, ou "nova". */
  const [formulario, setFormulario] = useState<Loja | 'nova'>()

  const colunas: Coluna<Loja>[] = [
    {
      titulo: 'Nome',
      celula: ({ id, nome }) => (
        <span className="font-medium">
          {nome}
          {id === local.lojaId && (
            <span className="ml-2 font-normal text-texto-suave">você está nesta</span>
          )}
        </span>
      ),
    },
    { titulo: 'Endereço', celula: ({ endereco }) => endereco ?? '' },
    {
      titulo: 'Situação',
      celula: ({ ativa }) => (
        <Etiqueta tom={ativa ? 'sucesso' : 'neutro'}>{ativa ? 'Ativa' : 'Desativada'}</Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (loja) => (
        <BotaoIcone
          icone={Pencil}
          dica="Editar"
          alvo={loja.nome}
          onClick={() => setFormulario(loja)}
        />
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          Cada loja tem o seu estoque e o seu caixa. Produtos, preços e clientes são os mesmos em
          todas as lojas desta empresa. Loja nova começa sem estoque: leve mercadoria em Estoque,
          Transferência.
        </p>
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova loja
        </Botao>
      </div>
      <Tabela
        legenda="Lojas"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as lojas"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Store} titulo="Nenhuma loja cadastrada" />
          )
        }
      />

      {formulario && (
        <FormularioLoja
          loja={formulario === 'nova' ? null : formulario}
          atual={formulario !== 'nova' && formulario.id === local.lojaId}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
            local.recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

function FormularioLoja({
  loja,
  atual,
  aoFechar,
  aoSalvar,
}: {
  loja: Loja | null
  atual: boolean
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [nome, setNome] = useState(loja?.nome ?? '')
  const [endereco, setEndereco] = useState(loja?.endereco ?? '')
  const [ativa, setAtiva] = useState(loja?.ativa ?? true)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!nome.trim()) return
    const entrada = { nome: nome.trim(), endereco: endereco.trim(), ativa }
    setSalvando(true)
    try {
      if (loja) await atualizarLoja(loja.id, entrada)
      else await cadastrarLoja(entrada)
      toast.success(loja ? 'Loja atualizada.' : 'Loja cadastrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={loja ? 'Editar loja' : 'Nova loja'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {loja ? 'Salvar alterações' : 'Cadastrar loja'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Campo
          rotulo="Nome"
          required
          maxLength={80}
          value={nome}
          onChange={(evento) => setNome(evento.target.value)}
          erro={tentou && !nome.trim() ? 'Informe o nome.' : undefined}
        />
        <Campo
          rotulo="Endereço"
          maxLength={255}
          value={endereco}
          onChange={(evento) => setEndereco(evento.target.value)}
        />
        {/* A loja principal e a que está em uso não podem ser desativadas. */}
        {loja && loja.id !== 1 && !atual && (
          <CaixaMarcar
            rotulo="Ativa"
            checked={ativa}
            onChange={(evento) => setAtiva(evento.target.checked)}
            dica="Para desativar, a loja não pode ter estoque nem caixa aberto."
          />
        )}
      </form>
    </Modal>
  )
}

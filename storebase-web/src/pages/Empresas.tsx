import { Building2, Pencil, Plus } from 'lucide-react'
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
import { atualizarEmpresa, cadastrarEmpresa, listarEmpresas } from '../services/empresas'
import type { Empresa } from '../types'

export function Empresas() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarEmpresas)
  const local = useLocal()
  /** Empresa em edição, ou "nova". */
  const [formulario, setFormulario] = useState<Empresa | 'nova'>()

  const colunas: Coluna<Empresa>[] = [
    {
      titulo: 'Nome',
      celula: ({ id, nome }) => (
        <span className="font-medium">
          {nome}
          {id === local.empresaId && (
            <span className="ml-2 font-normal text-texto-suave">você está nesta</span>
          )}
        </span>
      ),
    },
    {
      titulo: 'Situação',
      celula: ({ ativa }) => (
        <Etiqueta tom={ativa ? 'sucesso' : 'neutro'}>{ativa ? 'Ativa' : 'Desativada'}</Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (empresa) => (
        <BotaoIcone
          icone={Pencil}
          dica="Editar"
          alvo={empresa.nome}
          onClick={() => setFormulario(empresa)}
        />
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          Cada empresa tem os próprios produtos, clientes, estoque, vendas, financeiro e
          configurações. Os funcionários são os mesmos: marque em Funcionários em quais empresas
          cada um entra. A troca de empresa fica no alto da tela.
        </p>
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova empresa
        </Botao>
      </div>
      <Tabela
        legenda="Empresas"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as empresas"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Building2} titulo="Nenhuma empresa cadastrada" />
          )
        }
      />

      {formulario && (
        <FormularioEmpresa
          empresa={formulario === 'nova' ? null : formulario}
          atual={formulario !== 'nova' && formulario.id === local.empresaId}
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

function FormularioEmpresa({
  empresa,
  atual,
  aoFechar,
  aoSalvar,
}: {
  empresa: Empresa | null
  atual: boolean
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [nome, setNome] = useState(empresa?.nome ?? '')
  const [ativa, setAtiva] = useState(empresa?.ativa ?? true)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!nome.trim()) return
    setSalvando(true)
    try {
      if (empresa) await atualizarEmpresa(empresa.id, nome.trim(), ativa)
      else await cadastrarEmpresa(nome.trim())
      toast.success(empresa ? 'Empresa atualizada.' : 'Empresa cadastrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={empresa ? 'Editar empresa' : 'Nova empresa'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {empresa ? 'Salvar alterações' : 'Cadastrar empresa'}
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
          dica={empresa ? undefined : 'Começa vazia, só com a loja principal. Cadastre os dados dela em Configurações.'}
        />
        {/* A primeira empresa e a que está em uso não podem ser desativadas. */}
        {empresa && empresa.id !== 1 && !atual && (
          <CaixaMarcar
            rotulo="Ativa"
            checked={ativa}
            onChange={(evento) => setAtiva(evento.target.checked)}
            dica="Desativada, ninguém entra nela. Os dados continuam guardados."
          />
        )}
      </form>
    </Modal>
  )
}

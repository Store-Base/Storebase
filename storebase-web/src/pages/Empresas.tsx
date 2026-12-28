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
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useLocal } from '../hooks/useLocal'
import { atualizarEmpresa, cadastrarEmpresa, listarEmpresas } from '../services/empresas'
import type { Empresa, Modulo, Ramo } from '../types'
import { MODULOS, nomeDoRamo, RAMOS, TODOS_OS_MODULOS } from '../utils/modulos'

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
      titulo: 'Ramo',
      celula: ({ ramo, modulos }) => (
        <span>
          {nomeDoRamo(ramo)}
          <span className="block text-sm text-texto-suave">
            {modulos.length} de {MODULOS.length} módulos
          </span>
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
  const [ramo, setRamo] = useState<Ramo>(empresa?.ramo ?? 'TUDO')
  const [modulos, setModulos] = useState<Modulo[]>(empresa?.modulos ?? TODOS_OS_MODULOS)

  function escolherRamo(escolhido: Ramo) {
    setRamo(escolhido)
    const sugeridos = RAMOS.find(({ codigo }) => codigo === escolhido)?.modulos
    if (sugeridos) setModulos(sugeridos)
  }

  function alternar(modulo: Modulo, ligado: boolean) {
    setRamo('PERSONALIZADO')
    setModulos(TODOS_OS_MODULOS.filter((codigo) => (codigo === modulo ? ligado : modulos.includes(codigo))))
  }
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!nome.trim()) return
    setSalvando(true)
    try {
      if (empresa) await atualizarEmpresa(empresa.id, { nome: nome.trim(), ativa, ramo, modulos })
      else await cadastrarEmpresa(nome.trim(), ramo, modulos)
      toast.success(empresa ? 'Empresa atualizada.' : 'Empresa cadastrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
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
          dica={empresa ? undefined : 'Começa vazia. Cadastre os dados dela em Configurações.'}
        />
        <Selecao
          rotulo="Ramo"
          value={ramo}
          onChange={(evento) => escolherRamo(evento.target.value as Ramo)}
          opcoes={RAMOS.map(({ codigo, nome }) => ({ valor: codigo, texto: nome }))}
          dica="Só marca os módulos que combinam. Dá para mudar quando quiser."
        />
        <fieldset>
          <legend className="text-sm font-semibold">Módulos desta empresa</legend>
          <p className="mb-2 text-sm text-texto-suave">
            Vendas, orçamentos, clientes, produtos, estoque, financeiro e relatórios são de todas. Desligar um
            módulo só esconde as telas dele: nada é apagado, e o que já roda sozinho continua.
          </p>
          <div className="grid gap-x-4 sm:grid-cols-2">
            {MODULOS.map(({ codigo, nome, descricao }) => (
              <CaixaMarcar
                key={codigo}
                rotulo={nome}
                dica={descricao}
                checked={modulos.includes(codigo)}
                onChange={(evento) => alternar(codigo, evento.target.checked)}
              />
            ))}
          </div>
        </fieldset>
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

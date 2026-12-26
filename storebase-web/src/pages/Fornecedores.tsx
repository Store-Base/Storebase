import { BotaoHistorico } from '../components/historico/BotaoHistorico'
import { useRecente } from '../hooks/useRecente'
import { Contact, Pencil, Plus, Trash2, Truck } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { FormularioFornecedor } from '../components/fornecedores/FormularioFornecedor'
import { LinksEndereco } from '../components/integracoes/LinksEndereco'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useParametro } from '../hooks/useParametro'
import { useConsulta } from '../hooks/useConsulta'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { excluirFornecedor, listarFornecedores } from '../services/fornecedores'
import { baixarContato } from '../services/integracoes'
import type { Fornecedor } from '../types'
import { combinaComBusca } from '../utils/busca'
import { formatarDocumento } from '../utils/documento'
import { formatarCodigo } from '../utils/formatadores'
import { enderecoEmLinha } from '../utils/mapas'

export function Fornecedores() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarFornecedores)
  const [busca, setBusca] = useState(useParametro('busca'))
  /** Fornecedor em edição, ou "novo". */
  const [formulario, setFormulario] = useState<Fornecedor | 'novo'>()
  useRecente('FORNECEDOR', typeof formulario === 'object' ? formulario.id : null)
  const [aExcluir, setAExcluir] = useState<Fornecedor>()
  const [ocupado, setOcupado] = useState(false)
  const integracoes = useIntegracoes()

  async function excluir(fornecedor: Fornecedor) {
    setOcupado(true)
    try {
      await excluirFornecedor(fornecedor.id)
      toast.success('Fornecedor excluído.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(undefined)
      setOcupado(false)
    }
  }

  const encontrados = (dados ?? []).filter((fornecedor) =>
    combinaComBusca(busca, fornecedor.id, [
      fornecedor.nome,
      fornecedor.documento,
      formatarDocumento(fornecedor.documento ?? ''),
      fornecedor.contato,
      fornecedor.email,
    ]),
  )

  const colunas: Coluna<Fornecedor>[] = [
    {
      titulo: 'Código',
      celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
    },
    { titulo: 'Nome', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    {
      titulo: 'CPF ou CNPJ',
      celula: ({ documento }) => (
        <span className="whitespace-nowrap tabular-nums">{formatarDocumento(documento ?? '')}</span>
      ),
    },
    {
      titulo: 'Contato',
      celula: ({ contato, telefone, email }) => (
        <>
          <span className="block">{[contato, telefone].filter(Boolean).join(', ')}</span>
          <span className="block text-texto-suave">{email}</span>
        </>
      ),
    },
    {
      titulo: 'Situação',
      celula: ({ ativo }) => (
        <Etiqueta tom={ativo ? 'sucesso' : 'neutro'}>{ativo ? 'Ativo' : 'Inativo'}</Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (fornecedor) => (
        <div className="flex gap-1">
          {integracoes?.mapas && enderecoEmLinha(fornecedor) && (
            <LinksEndereco endereco={enderecoEmLinha(fornecedor)} alvo={fornecedor.nome} />
          )}
          {integracoes?.contatos && (
            <BotaoIcone
              icone={Contact}
              dica="Salvar contato (vCard)"
              alvo={fornecedor.nome}
              onClick={() => void baixarContato('fornecedor', fornecedor.id)}
            />
          )}
          <BotaoHistorico tipo="FORNECEDOR" id={fornecedor.id} nome={fornecedor.nome} icone />
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={fornecedor.nome}
            onClick={() => setFormulario(fornecedor)}
          />
          <BotaoIcone
            icone={Trash2}
            dica="Excluir"
            alvo={fornecedor.nome}
            onClick={() => setAExcluir(fornecedor)}
          />
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Nome, código, CPF, CNPJ, contato ou e-mail"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Botao onClick={() => setFormulario('novo')}>
          <Plus aria-hidden className="size-4" /> Novo fornecedor
        </Botao>
      </div>

      <TabelaPaginada
        ajustavel
        key={busca}
        legenda="Fornecedores"
        colunas={colunas}
        linhas={encontrados}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar os fornecedores"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={Truck} titulo="Nenhum fornecedor encontrado" />
          )
        }
      />

      {formulario && (
        <FormularioFornecedor
          fornecedor={formulario === 'novo' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir fornecedor"
        mensagem={`"${aExcluir?.nome}" sai do cadastro. Quem já tem entrada ou pedido não pode ser excluído, só inativado.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && void excluir(aExcluir)}
      />
    </Cartao>
  )
}

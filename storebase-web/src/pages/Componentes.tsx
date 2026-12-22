import { Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { AlternarTema } from '../components/layout/AlternarTema'
import {
  Botao,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'

interface Exemplo {
  id: number
  nome: string
  quantidade: number
}

const LINHAS: Exemplo[] = [
  { id: 1, nome: 'Produto de exemplo A', quantidade: 24 },
  { id: 2, nome: 'Produto de exemplo B', quantidade: 7 },
  { id: 3, nome: 'Produto de exemplo C', quantidade: 3 },
]

const COLUNAS: Coluna<Exemplo>[] = [
  { titulo: 'Produto', celula: (linha) => linha.nome },
  { titulo: 'Quantidade', numerica: true, celula: (linha) => linha.quantidade },
  {
    titulo: 'Situação',
    celula: ({ quantidade }) =>
      quantidade < 5 ? (
        <Etiqueta tom="erro">Crítico</Etiqueta>
      ) : quantidade < 10 ? (
        <Etiqueta tom="aviso">Baixo</Etiqueta>
      ) : (
        <Etiqueta tom="sucesso">OK</Etiqueta>
      ),
  },
]

/** Página de exemplo dos componentes. Só existe em desenvolvimento, em /componentes. */
export default function Componentes() {
  const [nome, setNome] = useState('')
  const [erroNome, setErroNome] = useState<string>()
  const [modalAberto, setModalAberto] = useState(false)
  const [confirmando, setConfirmando] = useState(false)

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    const vazio = nome.trim() === ''
    setErroNome(vazio ? 'Informe o nome.' : undefined)
    if (!vazio) toast.success('Formulário válido.')
  }

  return (
    <main className="mx-auto flex max-w-5xl flex-col gap-6 p-6">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Componentes</h1>
        <AlternarTema />
      </div>

      <Cartao titulo="Botao">
        <div className="flex flex-wrap gap-2">
          <Botao>Primário</Botao>
          <Botao variante="secundario">Secundário</Botao>
          <Botao variante="perigo">
            <Trash2 aria-hidden className="size-4" /> Perigo
          </Botao>
          <Botao variante="discreto">Discreto</Botao>
          <Botao disabled>Desativado</Botao>
          <Botao carregando>Salvando</Botao>
        </div>
      </Cartao>

      <Cartao titulo="Campo e Selecao">
        <form onSubmit={enviar} noValidate className="grid gap-4 sm:grid-cols-2">
          <Campo
            rotulo="Nome"
            required
            value={nome}
            onChange={(evento) => setNome(evento.target.value)}
            erro={erroNome}
            dica="Envie vazio para ver a mensagem de erro."
          />
          <Selecao
            rotulo="Forma de pagamento"
            textoVazio="Escolha uma opção"
            opcoes={[
              { valor: 'PIX', texto: 'PIX' },
              { valor: 'DINHEIRO', texto: 'Dinheiro' },
            ]}
          />
          <div>
            <Botao type="submit">Validar</Botao>
          </div>
        </form>
      </Cartao>

      <Cartao titulo="Modal e Confirmacao">
        <div className="flex flex-wrap gap-2">
          <Botao onClick={() => setModalAberto(true)}>Abrir modal</Botao>
          <Botao variante="perigo" onClick={() => setConfirmando(true)}>
            Excluir
          </Botao>
        </div>
      </Cartao>

      <Cartao titulo="Etiqueta">
        <div className="flex flex-wrap gap-2">
          <Etiqueta>Neutro</Etiqueta>
          <Etiqueta tom="sucesso">Sucesso</Etiqueta>
          <Etiqueta tom="aviso">Aviso</Etiqueta>
          <Etiqueta tom="erro">Erro</Etiqueta>
          <Etiqueta tom="info">Info</Etiqueta>
          <Etiqueta tom="roxo">Roxo</Etiqueta>
        </div>
      </Cartao>

      <Cartao titulo="Tabela">
        <Tabela
          legenda="Estoque de exemplo"
          colunas={COLUNAS}
          linhas={LINHAS}
          chave={(linha) => linha.id}
        />
      </Cartao>

      <div className="grid gap-6 sm:grid-cols-2">
        <Cartao titulo="Carregando">
          <Carregando />
        </Cartao>
        <Cartao titulo="Vazio">
          <Vazio
            titulo="Nenhum produto cadastrado"
            descricao="Cadastre o primeiro produto para começar."
            acao={<Botao variante="secundario">Cadastrar produto</Botao>}
          />
        </Cartao>
      </div>

      <Modal
        aberto={modalAberto}
        titulo="Modal de exemplo"
        aoFechar={() => setModalAberto(false)}
        rodape={
          <>
            <Botao variante="secundario" onClick={() => setModalAberto(false)}>
              Fechar
            </Botao>
            <Botao onClick={() => toast.error('Exemplo de erro ao salvar.')}>Mostrar erro</Botao>
          </>
        }
      >
        <Campo rotulo="Campo dentro do modal" />
      </Modal>

      <Confirmacao
        aberto={confirmando}
        titulo="Excluir registro"
        mensagem="Esta ação não pode ser desfeita. Deseja continuar?"
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setConfirmando(false)}
        aoConfirmar={() => {
          setConfirmando(false)
          toast.success('Registro de exemplo excluído.')
        }}
      />
    </main>
  )
}

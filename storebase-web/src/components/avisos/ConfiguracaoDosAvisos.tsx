import { useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarConfiguracaoAvisos, salvarRegraDeAviso } from '../../services/avisos'
import type { ConfiguracaoAvisos, RegraDeAviso } from '../../types/avisos'
import { Botao, CaixaMarcar, Campo, Carregando, Cartao, Modal, Selecao, Tabela } from '../ui'

const HORAS = Array.from({ length: 24 }, (_, hora) => ({ valor: String(hora), texto: `${hora}h` }))

/** O quê, para quem, por qual canal e a que horas. Só o administrador. */
export function ConfiguracaoDosAvisos() {
  const { dados, recarregar } = useConsulta(buscarConfiguracaoAvisos)
  const [editando, setEditando] = useState<RegraDeAviso | null>(null)
  if (!dados) return <Carregando />

  const paraQuem = (regra: RegraDeAviso) =>
    regra.destinatarios.length === 0
      ? 'Quem tem a tela'
      : dados.pessoas
          .filter((pessoa) => regra.destinatarios.includes(pessoa.id))
          .map((pessoa) => pessoa.nome)
          .join(', ')
  const canais = (regra: RegraDeAviso) =>
    ['Central', regra.telegram && 'Telegram', regra.email && 'E-mail'].filter(Boolean).join(', ')

  return (
    <Cartao>
      <p className="mb-3 text-sm text-texto-suave">
        Os avisos aparecem na central para quem pode ver cada assunto. Telegram e e-mail são opcionais, saem uma vez por
        dia, na hora escolhida, só com o sistema ligado, e levam os títulos, sem nomes de clientes.
      </p>
      <Tabela
        legenda="O que avisar"
        linhas={dados.regras}
        chave={(regra) => regra.tipo}
        colunas={[
          { titulo: 'Aviso', celula: (r) => r.titulo },
          { titulo: 'Situação', celula: (r) => (r.ligado ? 'Ligado' : 'Desligado') },
          { titulo: 'Para quem', celula: paraQuem },
          { titulo: 'Canais', celula: canais },
          { titulo: 'Envio', celula: (r) => (r.telegram || r.email ? `${r.hora}h` : '-') },
          {
            titulo: 'Ações',
            celula: (r) => (
              <Botao variante="secundario" onClick={() => setEditando(r)}>
                Alterar
              </Botao>
            ),
          },
        ]}
      />
      {editando && (
        <Formulario
          inicial={editando}
          configuracao={dados}
          aoFechar={() => setEditando(null)}
          aoSalvar={() => {
            setEditando(null)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

function Formulario({
  inicial,
  configuracao,
  aoFechar,
  aoSalvar,
}: {
  inicial: RegraDeAviso
  configuracao: ConfiguracaoAvisos
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [regra, setRegra] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const mudar = (parte: Partial<RegraDeAviso>) => setRegra((atual) => ({ ...atual, ...parte }))

  async function salvar() {
    setSalvando(true)
    try {
      await salvarRegraDeAviso(regra)
      toast.success('Aviso salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={regra.titulo}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao carregando={salvando} onClick={() => void salvar()}>
            Salvar
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-3">
        <CaixaMarcar rotulo="Avisar" checked={regra.ligado} onChange={(e) => mudar({ ligado: e.target.checked })} />
        <fieldset>
          <legend className="text-sm font-medium">Para quem (sem marcar ninguém, todos com acesso ao assunto)</legend>
          <div className="flex max-h-40 flex-col overflow-y-auto">
            {configuracao.pessoas.map((pessoa) => (
              <CaixaMarcar
                key={pessoa.id}
                rotulo={pessoa.nome}
                checked={regra.destinatarios.includes(pessoa.id)}
                onChange={(e) =>
                  mudar({
                    destinatarios: e.target.checked
                      ? [...regra.destinatarios, pessoa.id]
                      : regra.destinatarios.filter((id) => id !== pessoa.id),
                  })
                }
              />
            ))}
          </div>
        </fieldset>
        <CaixaMarcar
          rotulo="Também pelo Telegram"
          dica={configuracao.telegramLigado ? undefined : 'O Telegram está desligado em Configurações, Integrações.'}
          checked={regra.telegram}
          onChange={(e) => mudar({ telegram: e.target.checked })}
        />
        <CaixaMarcar
          rotulo="Também por e-mail"
          dica={configuracao.emailDisponivel ? undefined : 'O servidor de e-mail não está configurado neste computador.'}
          checked={regra.email}
          onChange={(e) => mudar({ email: e.target.checked })}
        />
        {regra.email && (
          <Campo
            rotulo="E-mails que recebem"
            dica="Separados por vírgula."
            value={regra.emails}
            onChange={(e) => mudar({ emails: e.target.value })}
          />
        )}
        {(regra.telegram || regra.email) && (
          <Selecao
            rotulo="A que horas"
            opcoes={HORAS}
            value={String(regra.hora)}
            onChange={(e) => mudar({ hora: Number(e.target.value) })}
          />
        )}
      </div>
    </Modal>
  )
}

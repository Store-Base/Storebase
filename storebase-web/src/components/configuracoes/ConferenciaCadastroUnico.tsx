import { useState } from 'react'
import { toast } from 'sonner'
import { conferirCadastro, unificarCadastro } from '../../services/cadastroCompartilhado'
import type { ConferenciaCadastro, TipoCadastro } from '../../types/cadastro'
import { Botao, CaixaMarcar, Modal, ResultadoConsulta } from '../ui'

const NOMES = {
  PRODUTO: { um: 'produto', varios: 'produtos', chave: 'Código' },
  CLIENTE: { um: 'cliente', varios: 'clientes', chave: 'CPF/CNPJ' },
}

// Uma lista enorme trava a tela; o botão "usar em todos" resolve o resto.
const NA_TELA = 100

/** O que precisa ser decidido antes de o cadastro virar um só. */
export function ConferenciaCadastroUnico({
  tipo,
  aoFechar,
  aoUnificar,
}: {
  tipo: TipoCadastro
  aoFechar: () => void
  aoUnificar: () => void
}) {
  return (
    <Modal aberto titulo={`Juntar o cadastro de ${NOMES[tipo].varios}`} aoFechar={aoFechar} largura="grande">
      <ResultadoConsulta consultar={() => conferirCadastro(tipo)}>
        {(conferencia) => (
          <Escolhas tipo={tipo} conferencia={conferencia} aoFechar={aoFechar} aoUnificar={aoUnificar} />
        )}
      </ResultadoConsulta>
    </Modal>
  )
}

function Escolhas({
  tipo,
  conferencia,
  aoFechar,
  aoUnificar,
}: {
  tipo: TipoCadastro
  conferencia: ConferenciaCadastro
  aoFechar: () => void
  aoUnificar: () => void
}) {
  const nomes = NOMES[tipo]
  const { conflitos, parecidos, impedimentos, total, novos } = conferencia
  // Começa pela primeira empresa da lista; a pessoa muda o que quiser antes de juntar.
  const [escolhidas, setEscolhidas] = useState<Record<string, number>>(() =>
    Object.fromEntries(conflitos.map((c) => [c.chave, c.versoes[0].empresaId])),
  )
  const [separados, setSeparados] = useState<Set<string>>(new Set())
  const [ocupado, setOcupado] = useState(false)

  const empresas = [...new Map(conflitos.flatMap((c) => c.versoes.map((v) => [v.empresaId, v.empresa])))]

  function usarEmTodos(empresaId: number) {
    setEscolhidas((atuais) =>
      Object.fromEntries(
        conflitos.map((c) => [
          c.chave,
          c.versoes.some((v) => v.empresaId === empresaId) ? empresaId : atuais[c.chave],
        ]),
      ),
    )
  }

  function separar(chave: string, marcado: boolean) {
    setSeparados((atuais) => {
      const novos = new Set(atuais)
      if (marcado) novos.add(chave)
      else novos.delete(chave)
      return novos
    })
  }

  async function unificar() {
    setOcupado(true)
    try {
      await unificarCadastro(
        tipo,
        conflitos.map((c) => ({
          chave: c.chave,
          empresaId: escolhidas[c.chave],
          separar: separados.has(c.chave),
        })),
      )
      toast.success(`O cadastro de ${nomes.varios} agora é um só.`)
      aoUnificar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  return (
    <div className="flex flex-col gap-4 text-sm">
      <p>
        {total} {total === 1 ? nomes.um : nomes.varios} no cadastro único, com {novos}{' '}
        {novos === 1 ? 'cópia nova' : 'cópias novas'} nas empresas que ainda não têm. Faça um backup antes: os
        dados de quem perder a escolha são substituídos.
      </p>

      {impedimentos.length > 0 && (
        <ul role="alert" className="rounded-md border border-perigo p-3 text-perigo">
          {impedimentos.map((texto) => (
            <li key={texto}>{texto}</li>
          ))}
        </ul>
      )}

      {conflitos.length > 0 && (
        <>
          <div className="flex flex-wrap items-center gap-2">
            <strong>
              {conflitos.length} com dados diferentes. Escolha de qual empresa valem.
            </strong>
            {empresas.map(([id, nome]) => (
              <Botao key={id} variante="secundario" onClick={() => usarEmTodos(id)}>
                Usar {nome} em todos
              </Botao>
            ))}
          </div>
          <div className="flex max-h-96 flex-col gap-3 overflow-y-auto">
            {conflitos.slice(0, NA_TELA).map((conflito) => (
              <fieldset key={conflito.chave} className="rounded-md border border-borda p-3">
                <legend className="px-1 font-medium">
                  {nomes.chave} {conflito.chave}
                </legend>
                <p className="text-texto-suave">Diferente em: {conflito.diferencas.join(', ')}.</p>
                {conflito.versoes.map((versao) => (
                  <label key={versao.empresaId} className="flex min-h-10 cursor-pointer items-center gap-2">
                    <input
                      type="radio"
                      className="size-4 shrink-0 accent-primaria"
                      name={conflito.chave}
                      checked={escolhidas[conflito.chave] === versao.empresaId}
                      onChange={() =>
                        setEscolhidas((atuais) => ({ ...atuais, [conflito.chave]: versao.empresaId }))
                      }
                    />
                    <span>
                      <strong>{versao.empresa}:</strong> {versao.nome}
                      {versao.detalhe && <span className="text-texto-suave"> · {versao.detalhe}</span>}
                    </span>
                  </label>
                ))}
                {tipo === 'PRODUTO' && (
                  <CaixaMarcar
                    rotulo="São produtos diferentes (o das outras empresas ganha outro código)"
                    checked={separados.has(conflito.chave)}
                    onChange={(evento) => separar(conflito.chave, evento.target.checked)}
                  />
                )}
              </fieldset>
            ))}
          </div>
          {conflitos.length > NA_TELA && (
            <p className="text-texto-suave">
              Mostrando {NA_TELA} de {conflitos.length}. Os outros ficam com os dados da empresa do botão
              "Usar em todos" que você clicar, ou da primeira.
            </p>
          )}
        </>
      )}

      {parecidos.length > 0 && (
        <details>
          <summary className="cursor-pointer font-medium">
            {parecidos.length} com o mesmo nome e {nomes.chave.toLowerCase()} diferente: continuam separados
          </summary>
          <ul className="mt-2 max-h-48 overflow-y-auto">
            {parecidos.map((parecido) => (
              <li key={parecido.chaves.join()}>
                {parecido.nome}: {parecido.chaves.join(', ')}
              </li>
            ))}
          </ul>
        </details>
      )}

      <div className="flex flex-wrap justify-end gap-2">
        <Botao variante="secundario" onClick={aoFechar}>
          Cancelar
        </Botao>
        <Botao carregando={ocupado} disabled={impedimentos.length > 0} onClick={() => void unificar()}>
          Juntar o cadastro
        </Botao>
      </div>
    </div>
  )
}

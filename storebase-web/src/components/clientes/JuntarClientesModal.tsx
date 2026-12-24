import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarCliente } from '../../services/clientes'
import { juntarClientes } from '../../services/fichaClientes'
import type { Cliente, ParteCliente, ResumoClienteAnalise } from '../../types'
import { formatarDocumento } from '../../utils/documento'
import { formatarCodigo, formatarMoeda, formatarTelefone } from '../../utils/formatadores'
import { Botao, Carregando, Confirmacao, Modal, Vazio } from '../ui'

const PARTES: { parte: ParteCliente; nome: string; mostrar: (cliente: Cliente) => string }[] = [
  { parte: 'NOME', nome: 'Nome', mostrar: ({ nome }) => nome },
  { parte: 'DOCUMENTO', nome: 'CPF ou CNPJ', mostrar: ({ cpf }) => formatarDocumento(cpf ?? '') },
  { parte: 'EMAIL', nome: 'E-mail', mostrar: ({ email }) => email ?? '' },
  { parte: 'TELEFONE', nome: 'Telefone', mostrar: ({ telefone }) => formatarTelefone(telefone ?? '') },
  { parte: 'CELULAR', nome: 'Celular', mostrar: ({ celular }) => formatarTelefone(celular ?? '') },
  { parte: 'ENDERECO', nome: 'Endereço', mostrar: ({ endereco }) => endereco ?? '' },
  {
    parte: 'FISCAL',
    nome: 'Dados fiscais',
    mostrar: ({ inscricaoEstadual, inscricaoMunicipal, atividade, cnae, regimeTributario }) =>
      [
        inscricaoEstadual && `IE ${inscricaoEstadual}`,
        inscricaoMunicipal && `IM ${inscricaoMunicipal}`,
        atividade?.toLowerCase().replace('_', ' '),
        cnae && `CNAE ${cnae}`,
        regimeTributario?.toLowerCase().replaceAll('_', ' '),
      ]
        .filter(Boolean)
        .join(', '),
  },
]

/** Os dois cadastros lado a lado: a pessoa escolhe qual fica e de qual vem cada dado. */
export function JuntarClientesModal({
  par,
  aoFechar,
  aoJuntar,
}: {
  par: [ResumoClienteAnalise, ResumoClienteAnalise]
  aoFechar: () => void
  aoJuntar: () => void
}) {
  const [um, outro] = par
  const consultar = useCallback(
    () => Promise.all([buscarCliente(um.id), buscarCliente(outro.id)]),
    [um.id, outro.id],
  )
  const { dados, falhou } = useConsulta(consultar)

  if (!dados) {
    return (
      <Modal aberto titulo="Comparar cadastros" aoFechar={aoFechar}>
        {falhou ? <Vazio titulo="Não foi possível carregar os cadastros" /> : <Carregando />}
      </Modal>
    )
  }
  return <Comparacao clientes={dados} aoFechar={aoFechar} aoJuntar={aoJuntar} />
}

function Comparacao({
  clientes,
  aoFechar,
  aoJuntar,
}: {
  clientes: [Cliente, Cliente]
  aoFechar: () => void
  aoJuntar: () => void
}) {
  /** Posição do cadastro que fica. */
  const [fica, setFica] = useState(0)
  /** De qual cadastro vem cada parte; sem escolha, do que fica, ou do que a tiver preenchida. */
  const [escolhas, setEscolhas] = useState<Partial<Record<ParteCliente, number>>>({})
  const [confirmando, setConfirmando] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const sai = 1 - fica
  const mantido = clientes[fica]
  const removido = clientes[sai]

  const origem = (parte: ParteCliente, mostrar: (cliente: Cliente) => string) =>
    escolhas[parte] ?? (mostrar(mantido) ? fica : mostrar(removido) ? sai : fica)

  async function juntar() {
    setSalvando(true)
    try {
      await juntarClientes(
        mantido.id,
        removido.id,
        PARTES.filter(({ parte, mostrar }) => origem(parte, mostrar) === sai).map(({ parte }) => parte),
      )
      toast.success(`Cadastros juntados em ${formatarCodigo(mantido.id)}.`)
      aoJuntar()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
      setConfirmando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo="Comparar e juntar cadastros"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao onClick={() => setConfirmando(true)}>Juntar</Botao>
        </>
      }
    >
      <p className="mb-3 text-sm text-texto-suave">
        Escolha o cadastro que fica e, em cada linha, o dado que vale. As observações dos dois são
        mantidas e o crédito é somado.
      </p>
      <div className="overflow-x-auto rounded-md border border-borda">
        <table className="w-full text-left text-sm">
          <caption className="sr-only">Comparação dos dois cadastros</caption>
          <thead className="bg-rebaixado">
            <tr>
              <th scope="col" className="px-3 py-2 font-semibold">
                Dado
              </th>
              {clientes.map((cliente, posicao) => (
                <th key={cliente.id} scope="col" className="px-3 py-2 font-semibold">
                  <label className="flex cursor-pointer items-center gap-2">
                    <input
                      type="radio"
                      name="fica"
                      className="size-4 accent-primaria"
                      checked={fica === posicao}
                      onChange={() => {
                        setFica(posicao)
                        setEscolhas({})
                      }}
                    />
                    Ficar com o {formatarCodigo(cliente.id)}
                  </label>
                  {cliente.saldoCredito > 0 && (
                    <span className="block text-xs font-normal">
                      crédito {formatarMoeda(cliente.saldoCredito)}
                    </span>
                  )}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {PARTES.map(({ parte, nome, mostrar }) => (
              <tr key={parte} className="border-t border-borda">
                <th scope="row" className="px-3 py-2 font-medium">
                  {nome}
                </th>
                {clientes.map((cliente, posicao) => (
                  <td key={cliente.id} className="px-3 py-2">
                    <label className="flex cursor-pointer items-center gap-2">
                      <input
                        type="radio"
                        name={parte}
                        className="size-4 shrink-0 accent-primaria"
                        aria-label={`${nome} do cadastro ${formatarCodigo(cliente.id)}`}
                        checked={origem(parte, mostrar) === posicao}
                        onChange={() => setEscolhas({ ...escolhas, [parte]: posicao })}
                      />
                      <span className="break-all">{mostrar(cliente) || '(vazio)'}</span>
                    </label>
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Confirmacao
        aberto={confirmando}
        titulo="Juntar os cadastros"
        mensagem={`Compras, contas, crédito, orçamentos e ordens de serviço do ${formatarCodigo(removido.id)} (${removido.nome}) passam para o ${formatarCodigo(mantido.id)} (${mantido.nome}). O ${formatarCodigo(removido.id)} vai para a Lixeira; restaurado, ele volta sem o histórico. A junção não tem como ser desfeita.`}
        textoConfirmar="Juntar"
        perigo
        carregando={salvando}
        aoCancelar={() => setConfirmando(false)}
        aoConfirmar={juntar}
      />
    </Modal>
  )
}

import { Pencil, Plus, Trash2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useBuscaCep } from '../../hooks/useBuscaCep'
import { useConsulta } from '../../hooks/useConsulta'
import { excluirEndereco, listarEnderecos, salvarEndereco } from '../../services/clientes'
import type { EnderecoExtra } from '../../types/cliente'
import { Botao, BotaoIcone, Campo, Confirmacao, Modal } from '../ui'

const VAZIO = { nome: '', cep: '', logradouro: '', numero: '', complemento: '', bairro: '', cidade: '', uf: '', codigoIbge: '' }

/** Os endereços além do principal, que o pedido de venda pode escolher. */
export function EnderecosCliente({ clienteId, somenteConsulta }: { clienteId: number; somenteConsulta?: boolean }) {
  const buscar = useCallback(() => listarEnderecos(clienteId), [clienteId])
  const { dados, recarregar } = useConsulta(buscar)
  const [editando, setEditando] = useState<{ id: number | null; dados: typeof VAZIO }>()
  const [excluindo, setExcluindo] = useState<EnderecoExtra>()
  const [salvando, setSalvando] = useState(false)
  const cep = useBuscaCep({
    textoEncontrado: 'Endereço encontrado. Confira o número.',
    aoEncontrar: (e) =>
      setEditando((atual) =>
        atual && {
          ...atual,
          dados: {
            ...atual.dados,
            logradouro: e.logradouro || atual.dados.logradouro,
            bairro: e.bairro || atual.dados.bairro,
            cidade: e.cidade || atual.dados.cidade,
            uf: e.uf || atual.dados.uf,
            codigoIbge: e.codigoIbge ?? '',
          },
        },
      ),
  })

  const campo = (nome: keyof typeof VAZIO, rotulo: string, obrigatorio = false) =>
    editando && (
      <Campo
        rotulo={rotulo}
        required={obrigatorio}
        value={editando.dados[nome]}
        onChange={(evento) => {
          setEditando({ ...editando, dados: { ...editando.dados, [nome]: evento.target.value } })
          if (nome === 'cep') void cep.procurar(evento.target.value)
        }}
        dica={nome === 'cep' ? cep.aviso : undefined}
      />
    )

  async function salvar() {
    if (!editando) return
    setSalvando(true)
    try {
      await salvarEndereco(clienteId, editando.id, editando.dados)
      setEditando(undefined)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="mt-4 flex flex-col gap-2 border-t border-borda pt-4">
      <div className="flex items-center justify-between gap-2">
        <h3 className="font-medium">Outros endereços</h3>
        {!somenteConsulta && (
          <Botao variante="secundario" onClick={() => setEditando({ id: null, dados: VAZIO })}>
            <Plus aria-hidden className="size-4" /> Endereço
          </Botao>
        )}
      </div>
      <p className="text-sm text-texto-suave">O principal é o do cadastro, acima.</p>
      {dados?.map((e) => (
        <div key={e.id} className="flex items-center justify-between gap-2 rounded-md border border-borda px-3 py-2 text-sm">
          <p>
            <span className="font-medium">{e.nome}</span>: {[e.logradouro, e.numero, e.bairro, e.cidade, e.uf].filter(Boolean).join(', ')}
          </p>
          {!somenteConsulta && (
            <span className="flex gap-1">
              <BotaoIcone
                icone={Pencil}
                dica="Editar"
                alvo={e.nome}
                onClick={() =>
                  setEditando({
                    id: e.id,
                    dados: {
                      nome: e.nome,
                      cep: e.cep ?? '',
                      logradouro: e.logradouro,
                      numero: e.numero ?? '',
                      complemento: e.complemento ?? '',
                      bairro: e.bairro ?? '',
                      cidade: e.cidade ?? '',
                      uf: e.uf ?? '',
                      codigoIbge: e.codigoIbge ?? '',
                    },
                  })
                }
              />
              <BotaoIcone icone={Trash2} dica="Excluir"
                alvo={e.nome} onClick={() => setExcluindo(e)} />
            </span>
          )}
        </div>
      ))}
      {editando && (
        <Modal
          aberto
          titulo={editando.id === null ? 'Novo endereço' : 'Editar endereço'}
          aoFechar={() => setEditando(undefined)}
          rodape={
            <>
              <Botao variante="secundario" onClick={() => setEditando(undefined)}>
                Cancelar
              </Botao>
              <Botao carregando={salvando} disabled={!editando.dados.nome.trim() || !editando.dados.logradouro.trim()} onClick={salvar}>
                Salvar endereço
              </Botao>
            </>
          }
        >
          <div className="grid gap-3 sm:grid-cols-2">
            {campo('nome', 'Nome (ex.: Obra, Casa da praia)', true)}
            {campo('cep', 'CEP')}
            {campo('logradouro', 'Rua', true)}
            {campo('numero', 'Número')}
            {campo('complemento', 'Complemento')}
            {campo('bairro', 'Bairro')}
            {campo('cidade', 'Cidade')}
            {campo('uf', 'UF')}
            {campo('codigoIbge', 'Código IBGE')}
          </div>
          <p className="mt-3 text-sm text-texto-suave">UF e código IBGE vêm juntos: o CEP preenche os dois.</p>
        </Modal>
      )}
      <Confirmacao
        aberto={excluindo !== undefined}
        titulo="Excluir endereço"
        mensagem={`Excluir o endereço ${excluindo?.nome}? Pedidos já feitos não mudam de valor.`}
        aoCancelar={() => setExcluindo(undefined)}
        aoConfirmar={async () => {
          if (!excluindo) return
          await excluirEndereco(clienteId, excluindo.id)
          setExcluindo(undefined)
          recarregar()
        }}
      />
    </div>
  )
}

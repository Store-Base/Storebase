import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useIdioma } from '../../hooks/useIdioma'
import { useConsulta } from '../../hooks/useConsulta'
import { listarTipos, salvarItem } from '../../services/itens'
import type { ItemCliente } from '../../types'
import { CampoCliente, type ClienteEscolhido } from '../clientes/CampoCliente'
import { AreaTexto, Botao, Campo, Modal, Selecao } from '../ui'

interface FormularioItemProps {
  item: ItemCliente | null
  tipoPadrao?: string
  aviso?: string
  /** Na ordem, o dono já está escolhido. */
  cliente?: ClienteEscolhido
  aoFechar: () => void
  aoSalvar: (id: number) => void
}

export function FormularioItem({ item, tipoPadrao, aviso, cliente: fixo, aoFechar, aoSalvar }: FormularioItemProps) {
  const { t } = useIdioma()
  const idForm = useId()
  const { dados: tipos } = useConsulta(listarTipos)
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    fixo ?? (item ? { id: item.clienteId, nome: item.cliente } : null),
  )
  const [tipoEscolhido, setTipoEscolhido] = useState(item ? String(item.tipoId) : '')
  const [descricao, setDescricao] = useState(item?.descricao ?? '')
  const [identificacao, setIdentificacao] = useState(item?.identificacao ?? '')
  const [observacoes, setObservacoes] = useState(item?.observacoes ?? '')
  const [valores, setValores] = useState<Record<number, string>>(
    Object.fromEntries(item?.campos.map((c) => [c.campoId, c.valor]) ?? []),
  )
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const tipo = tipos?.find((t) => String(t.id) === tipoEscolhido) ?? (tipoEscolhido ? undefined : (tipos?.find(t => t.nome === tipoPadrao) ?? tipos?.[0]))

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    // O formulário pode estar dentro de outro: o envio não sobe.
    evento.stopPropagation()
    setTentou(true)
    if (!cliente || !tipo || !descricao.trim()) return
    setSalvando(true)
    try {
      const id = await salvarItem(
        {
          clienteId: cliente.id,
          tipoId: tipo.id,
          descricao,
          identificacao,
          observacoes,
          campos: tipo.campos.map((c) => ({ campoId: c.id, nome: c.nome, valor: valores[c.id] ?? '' })),
        },
        item?.id,
      )
      toast.success(item ? 'Item atualizado.' : 'Item cadastrado.')
      aoSalvar(id)
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={item ? 'Editar item' : 'Novo item do cliente'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar item
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        {!fixo && (
          <CampoCliente
            required
            cliente={cliente}
            erro={tentou && !cliente ? 'Escolha um cliente.' : undefined}
            aoMudar={setCliente}
          />
        )}
        <Selecao
          rotulo="Tipo"
          opcoes={(tipos ?? []).map((t) => ({ valor: String(t.id), texto: t.nome }))}
          value={String(tipo?.id ?? '')}
          onChange={(e) => setTipoEscolhido(e.target.value)}
        />
        <Campo
          rotulo="Descrição"
          required
          maxLength={120}
          placeholder="Fiat Uno 2010, notebook do escritório..."
          erro={tentou && !descricao.trim() ? 'Descreva o item.' : undefined}
          value={descricao}
          onChange={(e) => setDescricao(e.target.value)}
        />
        <Campo
          rotulo={tipo?.identificacao ?? 'Identificação'}
          maxLength={60}
          value={identificacao}
          onChange={(e) => setIdentificacao(e.target.value)}
        />
        {!!tipo?.campos.length && (
          <div className="grid gap-4 sm:grid-cols-2">
            {tipo.campos.map((campo) => (
              <Campo
                key={campo.id}
                rotulo={campo.nome}
                maxLength={120}
                value={valores[campo.id] ?? ''}
                onChange={(e) => setValores((atuais) => ({ ...atuais, [campo.id]: e.target.value }))}
              />
            ))}
          </div>
        )}
        {aviso && <p className="text-sm text-texto-suave">{t(aviso)}</p>}
        <AreaTexto rotulo="Observações" maxLength={1000} value={observacoes} onChange={(e) => setObservacoes(e.target.value)} />
      </form>
    </Modal>
  )
}

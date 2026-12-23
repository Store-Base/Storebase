import { useId } from 'react'
import { useTrocaSenha } from '../../hooks/useTrocaSenha'
import { Botao, Modal } from '../ui'
import { CamposTrocaSenha } from './CamposTrocaSenha'

export function TrocarSenhaModal({ aoFechar }: { aoFechar: () => void }) {
  const idForm = useId()
  const troca = useTrocaSenha(aoFechar)

  return (
    <Modal
      aberto
      titulo="Trocar senha"
      largura="pequena"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={troca.salvando}>
            Trocar senha
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={troca.enviar} noValidate className="flex flex-col gap-4">
        <CamposTrocaSenha troca={troca} />
        <p className="text-sm text-texto-suave">
          Se você entrou em outro computador, lá será preciso entrar de novo.
        </p>
      </form>
    </Modal>
  )
}

import { Botao } from './Botao'
import { Modal } from './Modal'

interface ConfirmacaoProps {
  aberto: boolean
  titulo: string
  mensagem: string
  textoConfirmar?: string
  /** Botão vermelho, para ação que apaga ou cancela algo. */
  perigo?: boolean
  carregando?: boolean
  aoConfirmar: () => void
  aoCancelar: () => void
}

export function Confirmacao({
  aberto,
  titulo,
  mensagem,
  textoConfirmar = 'Confirmar',
  perigo = false,
  carregando = false,
  aoConfirmar,
  aoCancelar,
}: ConfirmacaoProps) {
  return (
    <Modal
      aberto={aberto}
      titulo={titulo}
      aoFechar={aoCancelar}
      largura="pequena"
      rodape={
        <>
          <Botao variante="secundario" onClick={aoCancelar}>
            Cancelar
          </Botao>
          <Botao
            variante={perigo ? 'perigo' : 'primario'}
            carregando={carregando}
            onClick={aoConfirmar}
          >
            {textoConfirmar}
          </Botao>
        </>
      }
    >
      <p>{mensagem}</p>
    </Modal>
  )
}

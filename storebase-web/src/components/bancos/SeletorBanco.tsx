import { RefreshCw } from 'lucide-react'
import { useId, useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { atualizarBancos, listarBancos } from '../../services/bancos'
import { BotaoIcone, Campo } from '../ui'

/** O banco pelo nome ou pelo código, com a lista da BrasilAPI. Sem internet, dá para digitar. */
export function SeletorBanco({
  nome,
  aoMudar,
}: {
  nome: string
  aoMudar: (banco: { codigo: string | null; nome: string }) => void
}) {
  const id = useId()
  const { dados, recarregar } = useConsulta(listarBancos)
  const [atualizando, setAtualizando] = useState(false)

  async function atualizar() {
    setAtualizando(true)
    try {
      await atualizarBancos()
      recarregar()
    } finally {
      setAtualizando(false)
    }
  }

  return (
    <>
      <Campo
        rotulo="Banco"
        list={id}
        maxLength={120}
        value={nome}
        placeholder="Digite o nome ou o código"
        dica={dados?.length === 0 ? 'Lista ainda não baixada: digite o nome ou atualize.' : undefined}
        onChange={(evento) => {
          const texto = evento.target.value
          const banco = dados?.find((b) => `${b.codigo} - ${b.nome}` === texto)
          aoMudar(
            banco
              ? { codigo: String(banco.codigo).padStart(3, '0'), nome: banco.nome }
              : { codigo: null, nome: texto },
          )
        }}
        acao={
          <BotaoIcone
            icone={RefreshCw}
            dica="Atualizar"
            alvo="lista de bancos"
            disabled={atualizando}
            onClick={() => void atualizar()}
          />
        }
      />
      <datalist id={id}>
        {dados?.map((b) => (
          <option key={b.codigo} value={`${b.codigo} - ${b.nome}`} />
        ))}
      </datalist>
    </>
  )
}

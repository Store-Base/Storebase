import { RefreshCw, ShieldCheck } from 'lucide-react'
import { ListaDeAchados } from '../components/impostos/ListaDeAchados'
import { Botao, Carregando, Cartao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { auditarFiscal } from '../services/impostos'

export default function AuditoriaFiscal() {
  const { dados, carregando, recarregar } = useConsulta(auditarFiscal)
  return (
    <Cartao
      titulo="Auditoria fiscal do cadastro"
      acoes={
        <Botao variante="secundario" onClick={recarregar}>
          <RefreshCw aria-hidden className="size-4" /> Conferir de novo
        </Botao>
      }
    >
      <p className="mb-4 max-w-prose text-sm text-texto-suave">
        Procura o que pode sair errado em uma nota. Não muda o cadastro nem as notas já emitidas.
      </p>
      {carregando ? (
        <Carregando />
      ) : !dados ? (
        <Vazio titulo="Não foi possível fazer a auditoria" />
      ) : dados.length === 0 ? (
        <Vazio icone={ShieldCheck} titulo="Nada a apontar" />
      ) : (
        <ListaDeAchados achados={dados} />
      )}
    </Cartao>
  )
}

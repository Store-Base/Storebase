import { useConsulta } from '../../hooks/useConsulta'
import type { Explicacao, Passo } from '../../types/impostos'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Carregando, Modal, Vazio } from '../ui'

/** Cada imposto com a conta que chega ao valor. */
export function Passos({ passos }: { passos: Passo[] }) {
  return (
    <dl className="flex flex-col gap-2">
      {passos.map((passo) => (
        <div key={passo.imposto} className="rounded-md bg-rebaixado p-3">
          <dt className="flex justify-between gap-3 font-medium">
            <span>{passo.imposto}</span>
            <span className="tabular-nums">
              {passo.imposto === 'MVA ajustada'
                ? `${passo.valor.toLocaleString('pt-BR')}%`
                : formatarMoeda(passo.valor)}
            </span>
          </dt>
          <dd className="mt-1 text-texto-suave">{passo.conta}</dd>
        </div>
      ))}
    </dl>
  )
}

/** @param consultar função estável, de um useCallback */
export function ExplicarImpostosModal({
  consultar,
  aoFechar,
}: {
  consultar: () => Promise<Explicacao>
  aoFechar: () => void
}) {
  const { dados, carregando } = useConsulta(consultar)
  return (
    <Modal
      aberto
      largura="grande"
      titulo={dados?.titulo ?? 'Explicar o imposto'}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      {carregando ? (
        <Carregando />
      ) : !dados ? (
        <Vazio titulo="Não foi possível explicar os impostos" />
      ) : (
        <div className="flex flex-col gap-4 text-sm">
          {dados.itens.map((item, i) => (
            <section key={i} className="flex flex-col gap-2">
              <h3 className="font-semibold">
                {item.nome}, {formatarMoeda(item.valor)}
              </h3>
              <Passos passos={item.passos} />
              {item.observacoes.map((texto) => (
                <p key={texto} className="text-texto-suave">
                  {texto}
                </p>
              ))}
            </section>
          ))}
          {dados.observacoes.map((texto) => (
            <p key={texto} className="text-texto-suave">
              {texto}
            </p>
          ))}
        </div>
      )}
    </Modal>
  )
}

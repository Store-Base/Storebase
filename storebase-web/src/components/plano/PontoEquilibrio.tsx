import { Settings2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import {
  buscarConfiguracaoEquilibrio,
  buscarEquilibrio,
  salvarConfiguracaoEquilibrio,
} from '../../services/cobranca'
import type { Comportamento, ConfiguracaoEquilibrio, Equilibrio } from '../../types/cobranca'
import { formatarMoeda } from '../../utils/formatadores'
import { formatarMes } from '../../utils/plano'
import { Botao, Campo, Cartao, Indicadores, Modal, Selecao } from '../ui'

const COMPORTAMENTOS: Record<Comportamento | 'DEDUCAO', string> = {
  RECEITA: 'Receita',
  VARIAVEL: 'Custo variável',
  FIXA: 'Custo fixo',
  FORA: 'Fora da conta',
  DEDUCAO: 'Dedução da receita',
}

export function NumerosDoEquilibrio({ dados }: { dados: Equilibrio }) {
  if (dados.pontoMensal === null) {
    return <p className="text-sm text-texto-suave">{dados.aviso}</p>
  }
  return (
    <>
      <Indicadores
        itens={[
          {
            nome: 'Precisa vender no mês',
            valor: formatarMoeda(dados.pontoMensal),
            detalhe: `Margem de ${dados.margem?.toLocaleString('pt-BR')}% sobre a venda`,
          },
          {
            nome: 'Por dia de venda',
            valor: formatarMoeda(dados.pontoDiario ?? 0),
            detalhe: `${dados.diasDeVenda} dias de venda no mês`,
          },
          {
            nome: 'Vendido no mês',
            valor: formatarMoeda(dados.receita),
            detalhe: dados.falta
              ? `Faltam ${formatarMoeda(dados.falta)}${
                  dados.faltaPorDia ? `, ${formatarMoeda(dados.faltaPorDia)} por dia` : ''
                }`
              : 'Os custos do mês já estão cobertos',
            tom: dados.falta ? 'aviso' : 'sucesso',
          },
        ]}
      />
      {dados.aviso && <p className="mt-2 text-sm text-aviso-texto">{dados.aviso}</p>}
    </>
  )
}

/** Quanto precisa vender para cobrir os custos do mês. */
export function PontoEquilibrio({ mes }: { mes: string }) {
  const { pode } = useAcesso()
  const consultar = useCallback(() => buscarEquilibrio(mes), [mes])
  const { dados, falhou, recarregar } = useConsulta(consultar)
  const [configurando, setConfigurando] = useState(false)

  return (
    <Cartao
      titulo={`Ponto de equilíbrio de ${formatarMes(mes)}`}
      acoes={
        pode('/plano-contas') && (
          <Botao variante="secundario" onClick={() => setConfigurando(true)}>
            <Settings2 aria-hidden className="size-4" /> Como calcular
          </Botao>
        )
      }
    >
      {dados ? (
        <>
          <NumerosDoEquilibrio dados={dados} />
          <p className="mt-3 text-sm text-texto-suave">
            Custos fixos ({formatarMoeda(dados.fixos)}) divididos pela margem que sobra de cada venda
            depois dos custos variáveis ({formatarMoeda(dados.variaveis)}).
            {dados.mesDaMargem !== dados.mes &&
              ` A margem é a de ${formatarMes(dados.mesDaMargem)}.`}{' '}
            É uma estimativa gerencial.
          </p>
        </>
      ) : (
        <p className="text-sm text-texto-suave">
          {falhou ? 'Não foi possível calcular.' : 'Calculando...'}
        </p>
      )}
      {configurando && (
        <Configurar
          aoFechar={() => setConfigurando(false)}
          aoSalvar={() => {
            setConfigurando(false)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

function Configurar({ aoFechar, aoSalvar }: { aoFechar: () => void; aoSalvar: () => void }) {
  const idForm = useId()
  const { dados } = useConsulta(buscarConfiguracaoEquilibrio)
  const [alterada, setAlterada] = useState<ConfiguracaoEquilibrio>()
  const [salvando, setSalvando] = useState(false)
  const configuracao = alterada ?? dados

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!configuracao) return
    setSalvando(true)
    try {
      await salvarConfiguracaoEquilibrio(configuracao)
      toast.success('Gravado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo="Como calcular o ponto de equilíbrio"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando} disabled={!configuracao}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        {configuracao && (
          <>
            <Campo
              rotulo="Dias de venda no mês"
              type="number"
              min={1}
              max={31}
              inputMode="numeric"
              value={configuracao.diasDeVenda || ''}
              onChange={(evento) =>
                setAlterada({ ...configuracao, diasDeVenda: Number(evento.target.value) })
              }
            />
            <p className="text-sm text-texto-suave">
              Cada tipo do plano de contas é custo fixo ou variável. Em “Automático” o sistema decide;
              mude o que for diferente na sua empresa.
            </p>
            <ul className="flex max-h-80 flex-col gap-3 overflow-y-auto pr-1">
              {configuracao.tipos.map((tipo) => (
                <li key={tipo.id}>
                  <Selecao
                    rotulo={`${tipo.codigo} ${tipo.nome}`}
                    textoVazio={`Automático: ${COMPORTAMENTOS[tipo.automatico]}`}
                    opcoes={(['RECEITA', 'VARIAVEL', 'FIXA', 'FORA'] as const).map((valor) => ({
                      valor,
                      texto: COMPORTAMENTOS[valor],
                    }))}
                    value={tipo.escolhido ?? ''}
                    onChange={(evento) =>
                      setAlterada({
                        ...configuracao,
                        tipos: configuracao.tipos.map((t) =>
                          t.id === tipo.id
                            ? { ...t, escolhido: (evento.target.value || null) as Comportamento | null }
                            : t,
                        ),
                      })
                    }
                  />
                </li>
              ))}
            </ul>
          </>
        )}
      </form>
    </Modal>
  )
}

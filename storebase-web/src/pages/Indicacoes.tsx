import { Trash2, Users } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { CampoCliente, type ClienteEscolhido } from '../components/clientes/CampoCliente'
import { Botao, BotaoIcone, Carregando, Cartao, type Coluna, Confirmacao, Tabela, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirIndicacao, listarIndicacoes, registrarIndicacao } from '../services/recursos'
import type { Indicacao } from '../types/recursos'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'

export function Indicacoes() {
  const { dados, recarregar } = useConsulta(listarIndicacoes)
  const [indicador, setIndicador] = useState<ClienteEscolhido | null>(null)
  const [indicado, setIndicado] = useState<ClienteEscolhido | null>(null)
  const [salvando, setSalvando] = useState(false)
  const [excluindo, setExcluindo] = useState<Indicacao>()
  if (!dados) return <Carregando />

  async function registrar() {
    setSalvando(true)
    try {
      await registrarIndicacao(indicador!.id, indicado!.id)
      toast.success('Indicação registrada.')
      setIndicado(null)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const colunas: Coluna<Indicacao>[] = [
    { titulo: 'Quem indicou', celula: (i) => i.indicadorNome },
    { titulo: 'Cliente novo', celula: (i) => i.indicadoNome },
    { titulo: 'Registrada em', celula: (i) => formatarData(i.criadaEm) },
    {
      titulo: 'Situação',
      celula: (i) =>
        i.creditadaEm
          ? `Crédito de ${formatarMoeda(i.valor ?? 0)} em ${formatarData(i.creditadaEm)}, pelo pedido ${formatarCodigo(i.vendaId ?? 0)}`
          : i.naoEstornado > 0
            ? `Estornada; ${formatarMoeda(i.naoEstornado)} já gastos serão descontados do próximo`
            : 'Aguardando a primeira compra paga',
    },
    {
      titulo: 'Ações',
      celula: (i) =>
        i.creditadaEm ? null : (
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={i.indicadoNome} onClick={() => setExcluindo(i)} />
        ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Nova indicação">
        <div className="grid items-start gap-4 md:grid-cols-2">
          <div>
            <p className="mb-1 text-sm font-semibold">Quem indicou</p>
            <CampoCliente cliente={indicador} aoMudar={setIndicador} />
          </div>
          <div>
            <p className="mb-1 text-sm font-semibold">Cliente novo, que ainda não comprou</p>
            <CampoCliente cliente={indicado} aoMudar={setIndicado} />
          </div>
        </div>
        <Botao
          className="mt-4"
          carregando={salvando}
          disabled={!indicador || !indicado}
          onClick={() => void registrar()}
        >
          Registrar indicação
        </Botao>
      </Cartao>
      <Cartao>
        <Tabela
          legenda="Indicações"
          colunas={colunas}
          linhas={dados}
          chave={(i) => i.id}
          vazio={<Vazio titulo="Nenhuma indicação ainda" icone={Users} />}
        />
      </Cartao>
      <Confirmacao
        aberto={excluindo !== undefined}
        titulo="Excluir indicação"
        mensagem={`Excluir a indicação de ${excluindo?.indicadoNome}?`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(undefined)}
        aoConfirmar={() => {
          excluirIndicacao(excluindo!.id).then(
            () => {
              toast.success('Indicação excluída.')
              setExcluindo(undefined)
              recarregar()
            },
            () => setExcluindo(undefined),
          )
        }}
      />
    </div>
  )
}

import { Lock } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  AreaTexto,
  Botao,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useConsulta } from '../hooks/useConsulta'
import { detalharMes, fecharMes, listarMeses, reabrirMes } from '../services/v45'
import type { DetalheFechamento, LinhaFechamento, MesFechamento } from '../types/v45'
import { formatarDataHora, formatarMoeda } from '../utils/formatadores'

const nomeDoMes = (mes: string) => mes.split('-').reverse().join('/')

const resumo = (linha: LinhaFechamento | null) =>
  linha ? `${formatarMoeda(linha.valor)}, ${linha.situacao.toLowerCase()}` : 'Não havia'

export function Fechamento() {
  const { dados, carregando, recarregar } = useConsulta(listarMeses)
  const [fechando, setFechando] = useState<MesFechamento>()
  const [reabrindo, setReabrindo] = useState<MesFechamento>()
  const [detalhe, setDetalhe] = useState<DetalheFechamento>()
  const [senha, setSenha] = useState('')
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'

  async function executar(acao: () => Promise<void>, aviso: string, depois: () => void) {
    setSalvando(true)
    try {
      await acao()
      toast.success(aviso)
      depois()
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const colunas: Coluna<MesFechamento>[] = [
    { titulo: 'Mês', celula: ({ mes }) => <span className="font-medium tabular-nums">{nomeDoMes(mes)}</span> },
    {
      titulo: 'Situação',
      celula: ({ situacao }) => (
        <Etiqueta tom={situacao === 'FECHADO' ? 'sucesso' : 'aviso'}>
          {{ ABERTO: 'Aberto', FECHADO: 'Fechado', REABERTO: 'Reaberto' }[situacao]}
        </Etiqueta>
      ),
    },
    { titulo: 'Vendas', numerica: true, celula: ({ vendas }) => vendas },
    { titulo: 'Total', numerica: true, celula: ({ totalVendas }) => formatarMoeda(totalVendas) },
    {
      titulo: 'Histórico',
      celula: (m) =>
        m.reabertoEm
          ? `Reaberto por ${m.reabertoPor} em ${formatarDataHora(m.reabertoEm)}: ${m.motivo}`
          : m.fechadoEm
            ? `Fechado por ${m.fechadoPor} em ${formatarDataHora(m.fechadoEm)}`
            : '',
    },
    {
      titulo: 'Ações',
      celula: (m) => (
        <div className="flex flex-wrap gap-2">
          {m.situacao === 'FECHADO' ? (
            administrador && <Botao variante="secundario" onClick={() => setReabrindo(m)}>
              Reabrir
            </Botao>
          ) : (
            <Botao onClick={() => setFechando(m)}>Fechar</Botao>
          )}
          {m.situacao !== 'ABERTO' && (
            <Botao variante="discreto" onClick={() => void detalharMes(m.mes).then(setDetalhe, () => {})}>
              O que mudou
            </Botao>
          )}
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <p className="mb-4 text-sm text-texto-suave">
        Em um mês fechado, vendas, devoluções, contas e movimentos de caixa do período ficam só para consulta. A baixa de
        uma conta antiga continua valendo, com a data de hoje.
      </p>
      <TabelaPaginada
        legenda="Meses"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ mes }) => mes}
        carregando={carregando}
        vazio={<Vazio icone={Lock} titulo="Nenhum mês terminado para fechar" />}
      />

      <Confirmacao
        aberto={fechando !== undefined}
        titulo={`Fechar ${fechando ? nomeDoMes(fechando.mes) : ''}`}
        mensagem="Depois de fechado, só dá para alterar o mês reabrindo com senha e motivo."
        textoConfirmar="Fechar o mês"
        carregando={salvando}
        aoConfirmar={() =>
          void executar(() => fecharMes(fechando!.mes), 'Mês fechado.', () => setFechando(undefined))
        }
        aoCancelar={() => setFechando(undefined)}
      />

      <Modal
        aberto={reabrindo !== undefined}
        titulo={`Reabrir ${reabrindo ? nomeDoMes(reabrindo.mes) : ''}`}
        aoFechar={() => setReabrindo(undefined)}
        rodape={
          <>
            <Botao variante="secundario" onClick={() => setReabrindo(undefined)}>
              Cancelar
            </Botao>
            <Botao
              carregando={salvando}
              disabled={!senha || !motivo.trim()}
              onClick={() =>
                void executar(() => reabrirMes(reabrindo!.mes, senha, motivo), 'Mês reaberto.', () => {
                  setReabrindo(undefined)
                  setSenha('')
                  setMotivo('')
                })
              }
            >
              Reabrir
            </Botao>
          </>
        }
      >
        <div className="flex flex-col gap-3">
          <AreaTexto rotulo="Motivo" maxLength={255} value={motivo} onChange={(e) => setMotivo(e.target.value)} />
          <Campo rotulo="Sua senha" type="password" value={senha} onChange={(e) => setSenha(e.target.value)} />
        </div>
      </Modal>

      <Modal
        aberto={detalhe !== undefined}
        largura="grande"
        titulo={`O que mudou em ${detalhe ? nomeDoMes(detalhe.mes.mes) : ''} desde o fechamento`}
        aoFechar={() => setDetalhe(undefined)}
      >
        <Tabela
          legenda="Mudanças"
          linhas={(detalhe?.mudancas ?? []).map((mudanca, i) => ({ ...mudanca, i }))}
          chave={({ i }) => i}
          vazio={<Vazio titulo="Nada mudou" />}
          colunas={[
            { titulo: 'Lançamento', celula: ({ descricao }) => descricao },
            { titulo: 'No fechamento', celula: ({ antes }) => resumo(antes) },
            { titulo: 'Agora', celula: ({ depois }) => (depois ? resumo(depois) : 'Saiu do mês') },
          ]}
        />
      </Modal>
    </Cartao>
  )
}

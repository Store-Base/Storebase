import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { buscarTesteRestauracao, salvarTesteRestauracao, testarRestauracao } from '../../services/externos'
import type { ExecucaoTeste, SituacaoTeste } from '../../types/externos'
import { formatarDataHora } from '../../utils/formatadores'
import { Botao, CaixaMarcar, type Coluna, Etiqueta, ResultadoConsulta, Tabela, Vazio } from '../ui'

const COLUNAS: Coluna<ExecucaoTeste>[] = [
  { titulo: 'Quando', celula: ({ inicio }) => formatarDataHora(inicio) },
  { titulo: 'Como', celula: ({ automatico, funcionario }) => (automatico ? 'Automático' : funcionario) },
  {
    titulo: 'Resultado',
    celula: ({ sucesso }) => <Etiqueta tom={sucesso ? 'sucesso' : 'erro'}>{sucesso ? 'Passou' : 'Falhou'}</Etiqueta>,
  },
  {
    titulo: 'O que foi conferido',
    celula: ({ arquivo, backupDe, detalhe }) => (
      <span className="break-all">
        {arquivo && (
          <span className="block">
            {arquivo}
            {backupDe && ` (de ${formatarDataHora(backupDe)})`}
          </span>
        )}
        {detalhe}
      </span>
    ),
  },
]

function Teste({ inicial, aoTestar }: { inicial: SituacaoTeste; aoTestar: () => void }) {
  const [situacao, setSituacao] = useState(inicial)
  const [testando, setTestando] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function testar() {
    setTestando(true)
    try {
      const nova = await testarRestauracao()
      setSituacao(nova)
      // Sem backup recente, o teste faz um: a lista de cima muda.
      aoTestar()
      if (nova.execucoes[0]?.sucesso) toast.success('A cópia restaurou e os dados conferem.')
      else toast.error('O teste de restauração falhou. Veja o motivo na lista.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setTestando(false)
    }
  }

  async function mudar(mensal: boolean) {
    setSalvando(true)
    try {
      setSituacao(await salvarTesteRestauracao(mensal))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="flex flex-col items-start gap-3">
      <h3 className="text-base font-semibold">Teste de restauração</h3>
      <p className="text-sm text-texto-suave">
        Restaura o backup num banco separado, compara os dados e apaga esse banco. O banco em uso não é mexido.
      </p>
      <CaixaMarcar
        rotulo="Testar sozinho uma vez por mês"
        checked={situacao.mensal}
        disabled={salvando}
        onChange={(evento) => void mudar(evento.target.checked)}
      />
      <Botao variante="secundario" carregando={testando} onClick={() => void testar()}>
        Testar agora
      </Botao>
      <div className="w-full">
        <Tabela
          legenda="Testes de restauração"
          colunas={COLUNAS}
          linhas={situacao.execucoes}
          chave={({ id }) => id}
          vazio={<Vazio titulo="Nenhum teste feito ainda" />}
        />
      </div>
    </div>
  )
}

export function TesteRestauracao({ aoTestar }: { aoTestar: () => void }) {
  const consultar = useCallback(() => buscarTesteRestauracao(), [])
  return <ResultadoConsulta consultar={consultar}>{(inicial) => <Teste inicial={inicial} aoTestar={aoTestar} />}</ResultadoConsulta>
}

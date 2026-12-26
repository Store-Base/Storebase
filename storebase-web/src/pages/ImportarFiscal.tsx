import { Download, FileUp, Undo2 } from 'lucide-react'
import { type ChangeEvent, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Selecao,
  TabelaPaginada,
  type TomEtiqueta,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  desfazerImportacaoFiscal,
  importarFiscal,
  listarImportacoesFiscais,
  simularImportacaoFiscal,
} from '../services/impostos'
import type {
  ImportacaoFiscal,
  LinhaFiscal,
  ResultadoLinhaFiscal,
  TipoPlanilhaFiscal,
} from '../types/impostos'
import { formatarDataHora } from '../utils/formatadores'
import { baixarModeloFiscal, lerPlanilhaFiscal, PLANILHAS_FISCAIS } from '../utils/importacaoFiscal'

const SITUACOES: Record<ResultadoLinhaFiscal['situacao'], [string, TomEtiqueta]> = {
  NOVO: ['Novo', 'sucesso'],
  ATUALIZAR: ['Atualizar', 'aviso'],
  ERRO: ['Erro', 'erro'],
}

export default function ImportarFiscal() {
  const [tipo, setTipo] = useState<TipoPlanilhaFiscal>('MATRIZ')
  const [linhas, setLinhas] = useState<LinhaFiscal[]>([])
  const [resultado, setResultado] = useState<ResultadoLinhaFiscal[]>()
  const [gravado, setGravado] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const [desfazendo, setDesfazendo] = useState<ImportacaoFiscal>()
  const importacoes = useConsulta(listarImportacoesFiscais)

  async function escolher(evento: ChangeEvent<HTMLInputElement>) {
    const escolhido = evento.target.files?.[0]
    evento.target.value = ''
    if (!escolhido) return
    setOcupado(true)
    setResultado(undefined)
    setGravado(false)
    try {
      const lidas = await lerPlanilhaFiscal(escolhido, tipo)
      setLinhas(lidas)
      setResultado(await simularImportacaoFiscal(tipo, lidas))
    } catch (erro) {
      // Os erros da API já saíram no http.ts.
      if (erro instanceof Error && erro.message.startsWith('A primeira linha'))
        toast.error(erro.message)
    } finally {
      setOcupado(false)
    }
  }

  async function importar() {
    setOcupado(true)
    try {
      setResultado(await importarFiscal(tipo, linhas))
      setGravado(true)
      toast.success('Importação concluída.')
      importacoes.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function desfazer() {
    try {
      const { mantidas } = await desfazerImportacaoFiscal(desfazendo!.id)
      toast.success(
        mantidas === 0
          ? 'Importação desfeita.'
          : `Desfeita. ${mantidas} linha(s) alteradas depois ficaram como estavam.`,
      )
      importacoes.recarregar()
      setResultado(undefined)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setDesfazendo(undefined)
    }
  }

  const contar = (situacao: ResultadoLinhaFiscal['situacao']) =>
    resultado?.filter((linha) => linha.situacao === situacao).length ?? 0
  const aGravar = contar('NOVO') + contar('ATUALIZAR')

  const colunas: Coluna<ResultadoLinhaFiscal>[] = [
    { titulo: 'Linha', numerica: true, celula: ({ linha }) => linha },
    { titulo: 'O quê', celula: ({ descricao }) => descricao },
    {
      titulo: 'Situação',
      celula: ({ situacao }) => (
        <Etiqueta tom={SITUACOES[situacao][1]}>{SITUACOES[situacao][0]}</Etiqueta>
      ),
    },
    { titulo: 'Observação', celula: ({ mensagem }) => mensagem },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Importar tabelas fiscais por planilha">
        <p className="mb-4 max-w-prose text-sm text-texto-suave">
          A primeira linha tem os títulos. Os exemplos do modelo são só exemplos: confira cada
          alíquota e cada lei na fonte oficial.
        </p>
        <div className="flex flex-wrap items-end gap-3">
          <Selecao
            rotulo="Tabela"
            opcoes={Object.entries(PLANILHAS_FISCAIS).map(([valor, { nome }]) => ({ valor, texto: nome }))}
            value={tipo}
            onChange={(evento) => {
              setTipo(evento.target.value as TipoPlanilhaFiscal)
              setResultado(undefined)
            }}
          />
          <Botao variante="secundario" onClick={() => void baixarModeloFiscal(tipo)}>
            <Download aria-hidden className="size-4" /> Baixar planilha modelo
          </Botao>
          <label className="inline-flex min-h-10 cursor-pointer items-center gap-2 rounded-md bg-primaria px-4 py-2 text-sm font-medium text-white hover:bg-primaria-forte has-focus-visible:outline-2">
            <FileUp aria-hidden className="size-4" /> Escolher planilha
            <input type="file" accept=".xlsx,.csv" className="sr-only" onChange={escolher} />
          </label>
        </div>
      </Cartao>

      {(ocupado || resultado) && (
        <Cartao titulo={gravado ? 'Resultado' : 'Prévia, nada foi gravado ainda'}>
          {resultado && (
            <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
              <p role="status" className="text-sm">
                Novos: <strong>{contar('NOVO')}</strong> · a atualizar:{' '}
                <strong>{contar('ATUALIZAR')}</strong> · com erro: <strong>{contar('ERRO')}</strong>
              </p>
              {!gravado && (
                <Botao disabled={aGravar === 0} carregando={ocupado} onClick={() => void importar()}>
                  Importar {aGravar} {aGravar === 1 ? 'linha' : 'linhas'}
                </Botao>
              )}
            </div>
          )}
          <TabelaPaginada
            legenda="Linhas da planilha"
            colunas={colunas}
            linhas={resultado ?? []}
            chave={({ linha }) => linha}
            carregando={!resultado}
          />
        </Cartao>
      )}

      <Cartao titulo="Importações feitas">
        <TabelaPaginada
          legenda="Importações fiscais"
          colunas={[
            { titulo: 'Data', celula: ({ data }: ImportacaoFiscal) => formatarDataHora(data) },
            { titulo: 'Tabela', celula: ({ tipo }: ImportacaoFiscal) => PLANILHAS_FISCAIS[tipo].nome },
            { titulo: 'Linhas', numerica: true, celula: ({ linhas }: ImportacaoFiscal) => linhas },
            { titulo: 'Quem', celula: ({ usuario }: ImportacaoFiscal) => usuario },
            {
              titulo: 'Ações',
              celula: (item: ImportacaoFiscal) =>
                item.desfeita ? (
                  <Etiqueta>Desfeita</Etiqueta>
                ) : (
                  <BotaoIcone
                    icone={Undo2}
                    dica="Desfazer"
                    alvo={`importação ${item.id}`}
                    onClick={() => setDesfazendo(item)}
                  />
                ),
            },
          ]}
          linhas={importacoes.dados ?? []}
          chave={({ id }: ImportacaoFiscal) => id}
          carregando={importacoes.carregando}
          vazio={<Vazio titulo="Nenhuma importação ainda" />}
        />
      </Cartao>

      <Confirmacao
        aberto={Boolean(desfazendo)}
        titulo="Desfazer importação"
        mensagem="As linhas criadas são apagadas e as atualizadas voltam ao que eram. O que foi alterado depois fica."
        textoConfirmar="Desfazer"
        aoConfirmar={() => void desfazer()}
        aoCancelar={() => setDesfazendo(undefined)}
      />
    </div>
  )
}

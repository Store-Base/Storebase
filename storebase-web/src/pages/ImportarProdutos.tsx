import { Download, FileUp } from 'lucide-react'
import { type ChangeEvent, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  CaixaMarcar,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Paginacao,
  Tabela,
  type TomEtiqueta,
} from '../components/ui'
import { importarProdutos, type ResultadoLinha, simularImportacao } from '../services/importacao'
import { baixarModelo, type LinhaPlanilha, lerPlanilha } from '../utils/importacao'
import { paginar } from '../utils/pagina'

const SITUACOES: Record<ResultadoLinha['situacao'], [string, TomEtiqueta]> = {
  NOVO: ['Novo', 'sucesso'],
  ATUALIZAR: ['Atualizar', 'aviso'],
  IGNORADO: ['Ignorado', 'neutro'],
  ERRO: ['Erro', 'erro'],
}

export default function ImportarProdutos() {
  const [arquivo, setArquivo] = useState('')
  const [linhas, setLinhas] = useState<LinhaPlanilha[]>([])
  const [atualizar, setAtualizar] = useState(false)
  const [resultado, setResultado] = useState<ResultadoLinha[]>()
  const [gravado, setGravado] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [ocupado, setOcupado] = useState(false)
  const [paginaPedida, setPaginaPedida] = useState(0)

  async function conferir(novas: LinhaPlanilha[], atualizarExistentes: boolean) {
    setOcupado(true)
    setResultado(undefined)
    setGravado(false)
    setPaginaPedida(0)
    try {
      setResultado(await simularImportacao(novas, atualizarExistentes))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function escolher(evento: ChangeEvent<HTMLInputElement>) {
    const escolhido = evento.target.files?.[0]
    // Limpa para o mesmo arquivo poder ser escolhido de novo depois de corrigido.
    evento.target.value = ''
    if (!escolhido) return
    try {
      const lidas = await lerPlanilha(escolhido)
      setArquivo(escolhido.name)
      setLinhas(lidas)
      await conferir(lidas, atualizar)
    } catch (erro) {
      toast.error(
        erro instanceof Error && erro.message.startsWith('A primeira linha')
          ? erro.message
          : 'Não foi possível ler o arquivo. Use .xlsx ou .csv.',
      )
    }
  }

  async function importar() {
    setOcupado(true)
    try {
      const feito = await importarProdutos(linhas, atualizar)
      setResultado(feito)
      setGravado(true)
      setPaginaPedida(0)
      toast.success('Importação concluída.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
      setConfirmando(false)
    }
  }

  const contar = (situacao: ResultadoLinha['situacao']) =>
    resultado?.filter((linha) => linha.situacao === situacao).length ?? 0
  const aGravar = contar('NOVO') + contar('ATUALIZAR')
  const { linhas: visiveis, pagina, totalPaginas } = paginar(resultado ?? [], paginaPedida)

  const colunas: Coluna<ResultadoLinha>[] = [
    { titulo: 'Linha', numerica: true, celula: ({ linha }) => linha },
    { titulo: 'Referência', celula: ({ referencia }) => referencia },
    { titulo: 'Nome', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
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
      <Cartao titulo="Importar produtos por planilha">
        <p className="mb-4 max-w-prose text-sm text-texto-suave">
          A primeira linha tem os títulos. Referência, nome e preço de venda são obrigatórios para
          produto novo. Linhas com o mesmo nome e com tamanho ou cor viram variações. O estoque só
          entra em produto novo, na loja escolhida no alto da tela.
        </p>
        <div className="flex flex-wrap items-center gap-3">
          <Botao variante="secundario" onClick={() => void baixarModelo()}>
            <Download aria-hidden className="size-4" /> Baixar planilha modelo
          </Botao>
          <label className="inline-flex min-h-10 cursor-pointer items-center gap-2 rounded-md bg-primaria px-4 py-2 text-sm font-medium text-white hover:bg-primaria-forte has-focus-visible:outline-2">
            <FileUp aria-hidden className="size-4" /> Escolher planilha
            <input type="file" accept=".xlsx,.csv" className="sr-only" onChange={escolher} />
          </label>
          {arquivo && <span className="text-sm text-texto-suave">{arquivo}</span>}
        </div>
        <CaixaMarcar
          rotulo="Atualizar os produtos já cadastrados (pela referência)"
          dica="Célula vazia mantém o que está gravado. O estoque não muda."
          checked={atualizar}
          onChange={(evento) => {
            setAtualizar(evento.target.checked)
            if (linhas.length > 0) void conferir(linhas, evento.target.checked)
          }}
        />
      </Cartao>

      {(ocupado || resultado) && (
        <Cartao titulo={gravado ? 'Resultado' : 'Prévia, nada foi gravado ainda'}>
          {resultado && (
            <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
              <p role="status" className="text-sm">
                {gravado ? 'Cadastrados' : 'Novos'}: <strong>{contar('NOVO')}</strong> ·{' '}
                {gravado ? 'atualizados' : 'a atualizar'}: <strong>{contar('ATUALIZAR')}</strong> ·
                ignorados: <strong>{contar('IGNORADO')}</strong> · com erro:{' '}
                <strong>{contar('ERRO')}</strong>
              </p>
              {!gravado && (
                <Botao disabled={aGravar === 0} onClick={() => setConfirmando(true)}>
                  Importar {aGravar} {aGravar === 1 ? 'produto' : 'produtos'}
                </Botao>
              )}
            </div>
          )}
          <Tabela
            legenda="Linhas da planilha"
            colunas={colunas}
            linhas={visiveis}
            chave={({ linha }) => linha}
            carregando={!resultado}
          />
          {resultado && (
            <Paginacao
              pagina={pagina}
              totalPaginas={totalPaginas}
              totalItens={resultado.length}
              aoMudar={setPaginaPedida}
            />
          )}
        </Cartao>
      )}

      <Confirmacao
        aberto={confirmando}
        titulo="Importar produtos"
        mensagem={`Cadastrar ${contar('NOVO')} e atualizar ${contar('ATUALIZAR')}. As linhas com erro ficam de fora.`}
        textoConfirmar="Importar"
        carregando={ocupado}
        aoCancelar={() => setConfirmando(false)}
        aoConfirmar={() => void importar()}
      />
    </div>
  )
}

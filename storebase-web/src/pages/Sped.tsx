import { Download, Eye, FileText } from 'lucide-react'
import { useState } from 'react'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { gerarSped } from '../services/sped'
import type { ArquivoSped, LinhaSped } from '../types/sped'
import { salvarArquivo } from '../utils/arquivo'
import { dataIso, nomeMes } from '../utils/datas'

export default function Sped() {
  const [mes, setMes] = useState(() => dataIso(new Date()).slice(0, 7))
  const [arquivo, setArquivo] = useState<ArquivoSped>()
  const [gerando, setGerando] = useState(false)

  async function gerar() {
    if (!mes) return
    setGerando(true)
    try {
      setArquivo(await gerarSped(mes))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setGerando(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <Campo
            rotulo="Mês"
            type="month"
            value={mes}
            onChange={(evento) => {
              setMes(evento.target.value)
              setArquivo(undefined)
            }}
          />
          <Botao carregando={gerando} disabled={!mes} onClick={() => void gerar()}>
            <FileText aria-hidden className="size-4" /> Gerar
          </Botao>
          {arquivo && (
            <Botao
              variante="secundario"
              onClick={() => salvarArquivo(new Blob([arquivo.conteudo], { type: 'text/plain' }), arquivo.nome)}
            >
              <Download aria-hidden className="size-4" /> Baixar .txt
            </Botao>
          )}
        </div>
        <p className="mt-2 text-sm text-texto-suave">
          EFD ICMS/IPI simulada a partir das notas do sistema. Sem valor fiscal e sem validação no programa da
          Receita (PVA): não envie este arquivo.
        </p>
      </Cartao>
      {arquivo && <Resultado key={arquivo.nome} arquivo={arquivo} />}
    </div>
  )
}

function Resultado({ arquivo }: { arquivo: ArquivoSped }) {
  const [registro, setRegistro] = useState('')
  const [aberta, setAberta] = useState<LinhaSped>()
  const registros = [...new Map(arquivo.linhas.map((l) => [l.registro, l.titulo]))]
  const colunas: Coluna<LinhaSped>[] = [
    { titulo: 'Linha', numerica: true, celula: (l) => l.numero },
    { titulo: 'Registro', celula: (l) => <span className="font-medium tabular-nums">{l.registro}</span> },
    { titulo: 'O que é', celula: (l) => l.titulo },
    {
      titulo: 'Conteúdo',
      celula: (l) => (
        <span className="block max-w-md truncate text-texto-suave">
          {l.campos
            .filter((c) => c.valor)
            .map((c) => c.valor)
            .join(' · ')}
        </span>
      ),
    },
    {
      titulo: 'Ações',
      celula: (l) => (
        <div className="relative">
          <BotaoIcone icone={Eye} dica="Traduzir" alvo={`linha ${l.numero}`} onClick={() => setAberta(l)} />
        </div>
      ),
    },
  ]
  return (
    <>
      <Cartao>
        <h2 className="mb-2 text-lg font-semibold">Conferência de {nomeMes(arquivo.competencia.slice(0, 7))}</h2>
        {arquivo.conferencias.length === 0 ? (
          <p className="text-sm">Nada a apontar nas verificações do Storebase.</p>
        ) : (
          <ul className="flex flex-col gap-2 text-sm">
            {arquivo.conferencias.map((conferencia) => (
              <li key={conferencia.mensagem} className="flex flex-wrap items-start gap-2">
                <Etiqueta tom={conferencia.grave ? 'erro' : 'aviso'}>{conferencia.grave ? 'Erro' : 'Aviso'}</Etiqueta>
                <span>{conferencia.mensagem}</span>
              </li>
            ))}
          </ul>
        )}
      </Cartao>
      <Cartao>
        <div className="mb-3 max-w-md">
          <Selecao
            rotulo="Registro"
            textoVazio="Todos"
            opcoes={registros.map(([codigo, titulo]) => ({ valor: codigo, texto: `${codigo} - ${titulo}` }))}
            value={registro}
            onChange={(evento) => setRegistro(evento.target.value)}
          />
        </div>
        <TabelaPaginada
          key={registro}
          legenda="Linhas do arquivo"
          colunas={colunas}
          linhas={registro ? arquivo.linhas.filter((l) => l.registro === registro) : arquivo.linhas}
          chave={(l) => l.numero}
          vazio={<Vazio icone={FileText} titulo="Arquivo vazio" />}
        />
      </Cartao>
      <Modal
        aberto={!!aberta}
        titulo={`Linha ${aberta?.numero}: ${aberta?.registro}`}
        aoFechar={() => setAberta(undefined)}
      >
        {aberta && (
          <dl className="flex flex-col gap-1 text-sm">
            <p className="mb-2 font-medium">{aberta.titulo}</p>
            {aberta.campos.map((campo, i) => (
              <div key={i} className="flex justify-between gap-4 border-b border-borda py-1">
                <dt className="text-texto-suave">{campo.nome}</dt>
                <dd className="break-all text-right">{campo.valor || '(vazio)'}</dd>
              </div>
            ))}
          </dl>
        )}
      </Modal>
    </>
  )
}

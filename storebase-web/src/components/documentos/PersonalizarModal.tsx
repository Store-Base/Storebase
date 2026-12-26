import { RotateCcw, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarModeloDocumento, salvarModeloDocumento } from '../../services/modeloDocumento'
import type { ModeloDocumento, SituacaoModelo, TextosDocumento } from '../../types'
import { reduzirImagem } from '../../utils/imagem'
import { NOME_PAPEL, PAPEIS } from '../../utils/papel'
import { exemploDe } from '../../utils/pdf/exemplos'
import type { Conteudo } from '../../utils/pdf/modelo'
import { BlocosArrastaveis } from './BlocosArrastaveis'
import {
  AreaTexto,
  Botao,
  CaixaMarcar,
  Campo,
  Carregando,
  Modal,
  Selecao,
  Vazio,
} from '../ui'

type Tipo = 'comprovante' | 'orcamento' | 'ordem'

const DOCUMENTOS: { valor: Tipo; texto: string; titulo: string }[] = [
  { valor: 'comprovante', texto: 'Comprovante do pedido de venda', titulo: 'Comprovante do pedido de venda' },
  { valor: 'orcamento', texto: 'Orçamento', titulo: 'Orçamento' },
  { valor: 'ordem', texto: 'Ordem de serviço', titulo: 'Ordem de serviço' },
]
const SEM_TEXTOS: TextosDocumento = { titulo: '', mensagem: '', rodape: '' }

const CAMPOS: [string, string][] = [
  ['DATA', 'Data'],
  ['CLIENTE', 'Cliente'],
  ['DOCUMENTO', 'CPF ou CNPJ'],
  ['ATENDIMENTO', 'Atendimento'],
  ['PAGAMENTO', 'Pagamento'],
  ['VALIDADE', 'Validade do orçamento'],
  ['PRECO', 'Preço unitário'],
  ['DESCONTO', 'Desconto por unidade'],
  ['NCM', 'NCM'],
  ['CCLASSTRIB', 'cClassTrib'],
  ['CFOP_CST', 'CFOP e CST'],
]

interface PersonalizarModalProps {
  tipo: Tipo
  /** O documento aberto, para a prévia. Sem ele, ou na outra aba, sai um exemplo. */
  exemplo?: Conteudo
  aoFechar: () => void
}

export function PersonalizarModal(props: PersonalizarModalProps) {
  const { dados, carregando } = useConsulta(buscarModeloDocumento)
  if (dados) return <Editor {...props} situacao={dados} />
  return (
    <Modal aberto titulo="Personalizar documentos" aoFechar={props.aoFechar}>
      {carregando ? <Carregando /> : <Vazio titulo="Não foi possível carregar o modelo" />}
    </Modal>
  )
}

function Editor({
  tipo,
  exemplo,
  aoFechar,
  situacao,
}: PersonalizarModalProps & { situacao: SituacaoModelo }) {
  const [modelo, setModelo] = useState(situacao.modelo)
  const [aba, setAba] = useState<Tipo>(tipo)
  const [previa, setPrevia] = useState<string>()
  const [salvando, setSalvando] = useState(false)

  const mudar = (parte: Partial<ModeloDocumento>) => setModelo((atual) => ({ ...atual, ...parte }))
  const mudarTexto = (parte: Partial<TextosDocumento>) =>
    setModelo((atual) => ({ ...atual, [aba]: { ...(atual[aba] ?? SEM_TEXTOS), ...parte } }))
  // A ordem e os campos são de cada documento; quem nunca mexeu segue os gerais.
  const textos = modelo[aba] ?? SEM_TEXTOS
  const blocos = textos.blocos ?? modelo.blocos
  const ocultos = textos.ocultos ?? modelo.ocultos

  // A prévia é o próprio PDF, refeito um instante depois da última mudança.
  useEffect(() => {
    let endereco: string | undefined
    let descartada = false
    const espera = setTimeout(async () => {
      try {
        const { gerarDocumento } = await import('../../utils/pdf/modelo')
        const doDocumento = modelo[aba] ?? SEM_TEXTOS
        const conteudo =
          aba === tipo && exemplo ? { ...exemplo, textos: doDocumento } : exemploDe(aba, doDocumento)
        const doc = gerarDocumento(conteudo, { modelo, nomeEmpresa: situacao.nomeEmpresa })
        if (descartada) return
        endereco = URL.createObjectURL(doc.output('blob'))
        setPrevia(endereco)
      } catch {
        toast.error('Não foi possível gerar a prévia.', { id: 'previa' })
      }
    }, 350)
    return () => {
      descartada = true
      clearTimeout(espera)
      if (endereco) URL.revokeObjectURL(endereco)
    }
  }, [modelo, aba, tipo, exemplo, situacao.nomeEmpresa])

  async function escolherLogo(arquivo: File | undefined) {
    if (!arquivo) return
    try {
      mudar({ logo: await reduzirImagem(arquivo) })
    } catch {
      toast.error('Não foi possível ler esta imagem. Use PNG ou JPEG.')
    }
  }

  function mostrar(chave: string, visivel: boolean) {
    mudarTexto({ ocultos: visivel ? ocultos.filter((outra) => outra !== chave) : [...ocultos, chave] })
  }

  async function salvar() {
    setSalvando(true)
    try {
      await salvarModeloDocumento(modelo)
      toast.success('Modelo salvo. Vale para os próximos documentos desta empresa.')
      aoFechar()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
    }
  }

  const camposDoTexto = (
    <div className="flex flex-col gap-3">
      <Campo
        rotulo="Título"
        placeholder={DOCUMENTOS.find(({ valor }) => valor === aba)?.titulo}
        maxLength={60}
        dica="O número sai sempre depois."
        value={textos.titulo}
        onChange={(evento) => mudarTexto({ titulo: evento.target.value })}
      />
      <AreaTexto
        rotulo="Mensagem ao cliente"
        maxLength={500}
        value={textos.mensagem}
        onChange={(evento) => mudarTexto({ mensagem: evento.target.value })}
      />
      <Campo
        rotulo="Rodapé"
        maxLength={200}
        value={textos.rodape}
        onChange={(evento) => mudarTexto({ rodape: evento.target.value })}
      />
    </div>
  )

  return (
    <Modal
      aberto
      largura="cheia"
      titulo="Personalizar documentos"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={() => setModelo(situacao.padrao)}>
            <RotateCcw aria-hidden className="size-4" /> Restaurar padrão
          </Botao>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao carregando={salvando} onClick={() => void salvar()}>
            Salvar modelo
          </Botao>
        </>
      }
    >
      <div className="grid gap-6 lg:grid-cols-2">
        <div className="flex max-h-[65vh] flex-col gap-6 overflow-y-auto pr-2">
          <section className="flex flex-col gap-3">
            <h3 className="font-semibold">Cabeçalho</h3>
            <Campo
              rotulo="Nome no alto"
              placeholder={situacao.nomeEmpresa}
              maxLength={80}
              value={modelo.nome}
              onChange={(evento) => mudar({ nome: evento.target.value })}
            />
            <AreaTexto
              rotulo="Dados da empresa"
              placeholder={'CNPJ, endereço e telefone\numa informação por linha'}
              maxLength={300}
              value={modelo.dados}
              onChange={(evento) => mudar({ dados: evento.target.value })}
            />
            <Campo
              rotulo="Logo"
              type="file"
              accept="image/png,image/jpeg"
              onChange={(evento) => void escolherLogo(evento.target.files?.[0])}
            />
            {modelo.logo && (
              <div className="flex flex-wrap items-end gap-3">
                <img src={modelo.logo} alt="Logo atual" className="h-14 max-w-40 rounded bg-white object-contain p-1" />
                <Selecao
                  rotulo="Posição"
                  opcoes={[
                    { valor: 'ESQUERDA', texto: 'À esquerda' },
                    { valor: 'CENTRO', texto: 'Centralizado' },
                  ]}
                  value={modelo.posicaoLogo}
                  onChange={(evento) =>
                    mudar({ posicaoLogo: evento.target.value as ModeloDocumento['posicaoLogo'] })
                  }
                />
                <Campo
                  rotulo={`Altura: ${modelo.alturaLogo} mm`}
                  type="range"
                  min={8}
                  max={40}
                  value={modelo.alturaLogo}
                  onChange={(evento) => mudar({ alturaLogo: Number(evento.target.value) })}
                />
                <Botao variante="secundario" onClick={() => mudar({ logo: null })}>
                  <Trash2 aria-hidden className="size-4" /> Tirar logo
                </Botao>
              </div>
            )}
          </section>

          <section className="flex flex-col gap-3">
            <h3 className="font-semibold">Aparência</h3>
            <div className="grid gap-3 sm:grid-cols-2">
              <Selecao
                rotulo="Papel padrão"
                opcoes={PAPEIS.map((valor) => ({ valor, texto: NOME_PAPEL[valor] }))}
                dica="Na hora de imprimir dá para trocar."
                value={modelo.papel}
                onChange={(evento) =>
                  mudar({ papel: evento.target.value as ModeloDocumento['papel'] })
                }
              />
              <Selecao
                rotulo="Fonte"
                opcoes={[
                  { valor: 'helvetica', texto: 'Helvetica' },
                  { valor: 'times', texto: 'Times' },
                  { valor: 'courier', texto: 'Courier (de máquina)' },
                ]}
                value={modelo.fonte}
                onChange={(evento) =>
                  mudar({ fonte: evento.target.value as ModeloDocumento['fonte'] })
                }
              />
              <Selecao
                rotulo="Tamanho da letra"
                opcoes={[
                  { valor: 'PEQUENA', texto: 'Pequena' },
                  { valor: 'NORMAL', texto: 'Normal' },
                  { valor: 'GRANDE', texto: 'Grande' },
                ]}
                value={modelo.letra}
                onChange={(evento) =>
                  mudar({ letra: evento.target.value as ModeloDocumento['letra'] })
                }
              />
              <Selecao
                rotulo="Tabela de itens (folha)"
                opcoes={[
                  { valor: 'LISTRADA', texto: 'Listrada' },
                  { valor: 'GRADE', texto: 'Com grade' },
                  { valor: 'SIMPLES', texto: 'Simples' },
                ]}
                value={modelo.estiloTabela}
                onChange={(evento) =>
                  mudar({ estiloTabela: evento.target.value as ModeloDocumento['estiloTabela'] })
                }
              />
              <Campo
                rotulo="Cor principal"
                type="color"
                className="h-10"
                value={modelo.corPrincipal}
                onChange={(evento) => mudar({ corPrincipal: evento.target.value })}
              />
              <Campo
                rotulo="Cor dos textos de apoio"
                type="color"
                className="h-10"
                value={modelo.corTexto}
                onChange={(evento) => mudar({ corTexto: evento.target.value })}
              />
            </div>
            <p className="text-sm text-texto-suave">Na bobina as cores saem em preto.</p>
          </section>

          <section className="flex flex-col gap-2 border-t border-borda pt-4">
            <Selecao
              rotulo="Montando o documento"
              opcoes={DOCUMENTOS}
              value={aba}
              onChange={(evento) => setAba(evento.target.value as Tipo)}
              dica="As partes, os campos e os textos abaixo são só dele."
            />
            <h3 className="font-semibold">Partes e ordem (arraste)</h3>
            <BlocosArrastaveis
              blocos={blocos}
              ocultos={ocultos}
              aoOrdenar={(novos) => mudarTexto({ blocos: novos })}
              aoMostrar={mostrar}
            />
          </section>

          <section className="flex flex-col gap-1">
            <h3 className="font-semibold">Campos que aparecem</h3>
            <div className="grid gap-x-3 sm:grid-cols-2">
              {CAMPOS.map(([chave, rotulo]) => (
                <CaixaMarcar
                  key={chave}
                  rotulo={rotulo}
                  checked={!ocultos.includes(chave)}
                  onChange={(evento) => mostrar(chave, evento.target.checked)}
                />
              ))}
            </div>
          </section>

          <section className="flex flex-col gap-2">
            <h3 className="font-semibold">Textos</h3>
            {camposDoTexto}
          </section>
        </div>

        <div className="flex min-h-[50vh] flex-col gap-2">
          <p className="text-sm font-medium">
            Prévia: {DOCUMENTOS.find(({ valor }) => valor === aba)?.titulo}
          </p>
          {previa ? (
            <>
              <iframe title="Prévia do documento" src={`${previa}#toolbar=0&view=FitH`} className="min-h-[50vh] w-full flex-1 rounded-md border border-borda bg-white" />
              <a href={previa} target="_blank" rel="noreferrer" className="text-sm text-destaque hover:underline">
                Abrir a prévia em outra aba
              </a>
            </>
          ) : (
            <Carregando />
          )}
        </div>
      </div>
    </Modal>
  )
}

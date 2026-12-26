import { useState } from 'react'
import { toast } from 'sonner'
import { configurarCurva, recalcularCurva } from '../../services/precos'
import type { ClasseCurva, ClasseProduto, Curva } from '../../types/preco'
import { formatarData } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Etiqueta, Modal, type TomEtiqueta } from '../ui'

const TONS: Record<ClasseCurva, TomEtiqueta> = { A: 'sucesso', B: 'aviso', C: 'neutro', D: 'erro', NOVO: 'info' }

export function TagCurva({ classe, cruzada }: { classe: ClasseProduto; cruzada: boolean }) {
  const semVenda = classe.classe === 'D' || classe.classe === 'NOVO'
  const texto = classe.classe === 'NOVO' ? 'Novo' : classe.classe
  return (
    <span className="flex flex-col items-start gap-0.5">
      <Etiqueta tom={TONS[classe.classe]}>
        {cruzada && !semVenda ? `${texto} | ${classe.classeLucro ?? 'sem custo'}` : texto}
      </Etiqueta>
      {classe.anterior && classe.mudouEm && (
        <span className="text-xs whitespace-nowrap text-texto-suave">
          era {classe.anterior === 'NOVO' ? 'Novo' : classe.anterior} até {formatarData(classe.mudouEm)}
        </span>
      )}
    </span>
  )
}

export function AjustarCurva({ curva, aoFechar, aoMudar }: { curva: Curva; aoFechar: () => void; aoMudar: () => void }) {
  const [dias, setDias] = useState(String(curva.configuracao.dias))
  const [cruzada, setCruzada] = useState(curva.configuracao.cruzada)
  const [salvando, setSalvando] = useState(false)
  const numero = Number(dias)
  const valido = Number.isInteger(numero) && numero >= 7 && numero <= 730

  async function fazer(acao: () => Promise<void>, aviso: string) {
    setSalvando(true)
    try {
      await acao()
      toast.success(aviso)
      aoMudar()
      aoFechar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Curva ABC nos produtos"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" disabled={salvando} onClick={() => void fazer(recalcularCurva, 'Curva recalculada.')}>
            Recalcular agora
          </Botao>
          <Botao
            carregando={salvando}
            disabled={!valido}
            onClick={() => void fazer(() => configurarCurva({ dias: numero, cruzada }), 'Curva atualizada.')}
          >
            Salvar
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          A soma até 80% do faturamento do período, B até 95% e C o resto. D é o que não vendeu nada. Produto cadastrado
          dentro do período e ainda sem pedido de venda aparece como Novo. A curva é recalculada uma vez por dia.
        </p>
        <Campo
          rotulo="Período (dias)"
          type="number"
          min={7}
          max={730}
          value={dias}
          erro={valido ? undefined : 'De 7 a 730 dias.'}
          onChange={(e) => setDias(e.target.value)}
        />
        <CaixaMarcar
          rotulo="Mostrar também a classe do lucro"
          dica='A etiqueta fica com duas letras, faturamento e lucro, como "A | C". "Sem custo" quando falta o custo.'
          checked={cruzada}
          onChange={(e) => setCruzada(e.target.checked)}
        />
      </div>
    </Modal>
  )
}

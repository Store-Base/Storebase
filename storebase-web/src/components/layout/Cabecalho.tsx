import { Menu } from 'lucide-react'
import type { Ref } from 'react'
import { SinoDeAvisos } from '../avisos/SinoDeAvisos'
import { AlternarIdioma } from './AlternarIdioma'
import { AlternarTema } from './AlternarTema'
import { Ajuda } from './Ajuda'
import { AvisoChat } from './AvisoChat'
import { BuscaGeral } from './BuscaGeral'
import { BotaoCalculadora } from './Calculadora'
import { BotaoDividir } from './PainelDividido'
import { Leitura } from './Leitura'
import { AvisoLiberacoes } from './AvisoLiberacoes'
import { Lembretes } from './Lembretes'
import { ConsultaPreco } from './ConsultaPreco'
import { TrocaDeLocal } from './TrocaDeLocal'

interface CabecalhoProps {
  titulo: string
  idMenu: string
  menuAberto: boolean
  menuRecolhido: boolean
  aoAlternarMenu: () => void
  refBotaoMenu: Ref<HTMLButtonElement>
}

export function Cabecalho({
  titulo,
  idMenu,
  menuAberto,
  menuRecolhido,
  aoAlternarMenu,
  refBotaoMenu,
}: CabecalhoProps) {
  return (
    <header className="print:hidden sticky top-0 z-10 flex min-h-15 flex-wrap items-center gap-x-3 gap-y-2 py-2 border-b border-borda bg-superficie px-4 lg:px-6">
      <button
        ref={refBotaoMenu}
        type="button"
        onClick={aoAlternarMenu}
        aria-label="Menu"
        aria-expanded={menuAberto}
        aria-controls={idMenu}
        className={`rounded-md p-2 hover:bg-realce ${menuRecolhido ? '' : 'lg:hidden'}`}
      >
        <Menu aria-hidden className="size-5" />
      </button>
      <h1 className="flex-1 truncate text-lg font-semibold">{titulo}</h1>
      <TrocaDeLocal />
      <ConsultaPreco />
      <AvisoChat />
      <AvisoLiberacoes />
      <Lembretes />
      <SinoDeAvisos />
      <BuscaGeral />
      <BotaoCalculadora />
      <BotaoDividir />
      <Ajuda titulo={titulo} />
      <Leitura />
      <AlternarIdioma />
      <AlternarTema />
    </header>
  )
}

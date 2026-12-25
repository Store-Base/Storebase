import writeXlsxFile, { type Row } from 'write-excel-file/browser'
import type { Exportado } from '../services/exportarDados'
import { AZUL } from './pdf/comum'

/** O máximo de letras de uma célula do Excel. */
const LIMITE_CELULA = 32767

/** Uma aba por tabela, com os nomes das colunas como estão no banco. */
export async function baixarEmpresa(arquivo: string, { abas }: Exportado): Promise<void> {
  await writeXlsxFile(
    abas.map(({ nome, colunas, linhas }) => ({
      sheet: nome,
      stickyRowsCount: 1,
      data: [
        colunas.map((value) => ({ value, fontWeight: 'bold' as const, textColor: '#ffffff', backgroundColor: AZUL })),
        ...linhas.map(
          (linha): Row =>
            linha.map((valor) => (typeof valor === 'string' ? { value: valor.slice(0, LIMITE_CELULA) } : valor)),
        ),
      ],
      columns: colunas.map(() => ({ width: 18 })),
    })),
  ).toFile(`${arquivo}.xlsx`)
}

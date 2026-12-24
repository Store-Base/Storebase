/** Onde o produto fica. Também é o formato dos nomes dos três campos. */
export interface Localizacao {
  corredor: string | null
  prateleira: string | null
  gaveta: string | null
}

export interface NomesLocalizacao {
  corredor: string
  prateleira: string
  gaveta: string
}

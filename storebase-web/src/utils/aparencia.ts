/** Troca o azul do sistema pela cor da empresa. Nulo para a cor padrão ou um valor estranho. */
export function cssDaCor(cor: string | null): string | null {
  if (!cor || !/^#[0-9a-f]{6}$/i.test(cor)) return null
  const clara = `color-mix(in srgb, ${cor}, white 15%)`
  const variaveis = `--barra: ${cor}; --barra-realce: ${clara}; --primaria: ${cor}; --primaria-forte: ${clara};`
  // O :root daqui vem depois do .dark do index.css: o bloco escuro precisa repetir tudo.
  return [
    `:root { ${variaveis} --destaque: ${cor}; }`,
    `@media screen { .dark { ${variaveis} --destaque: color-mix(in srgb, ${cor}, white 60%); } }`,
  ].join('\n')
}

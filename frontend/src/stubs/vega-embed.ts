export default async function vegaEmbed(el: HTMLElement, spec: any) {
  el.innerHTML = '<div style="padding:12px;color:#888;font-family:monospace;border:1px dashed #ccc;border-radius:4px;">Vega-lite diagram placeholder</div>'
  return { view: null }
}

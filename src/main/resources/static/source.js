// Fills <pre data-source data-snippet> from the files copied into the jar at build time.
for (const block of document.querySelectorAll('[data-source]')) {
  fetch('source/' + block.dataset.source)
    .then(response => response.ok ? response.text() : Promise.reject())
    .then(text => {
      const name = block.dataset.snippet;
      if (name) text = text.split(`// snippet:${name}\n`)[1].split('// end-snippet')[0];
      const lines = text.replace(/\s+$/, '').split('\n');
      const indent = Math.min(...lines.filter(l => l.trim()).map(l => l.search(/\S/)));
      block.textContent = lines.map(l => l.slice(indent)).join('\n');
    })
    .catch(() => { block.textContent = 'Source not available'; });
}

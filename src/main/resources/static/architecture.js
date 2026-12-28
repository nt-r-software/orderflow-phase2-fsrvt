const $ = id => document.getElementById(id);
const el = (tag, text, className) => Object.assign(document.createElement(tag), { textContent: text ?? '', className: className ?? '' });
const REPO = 'https://github.com/nt-r-software/orderflow-phase2-fsrvt/blob/main/';

/** A marked snippet, one method (with its annotations and comment), or the whole file. */
function extract(text, { snippet, member }) {
  let lines = text.replace(/\r/g, '').split('\n');
  if (snippet) {
    const from = lines.findIndex(l => l.trim() === `// snippet:${snippet}`) + 1;
    const to = lines.findIndex((l, i) => i >= from && l.trim() === '// end-snippet');
    lines = lines.slice(from, to);
  } else if (member) {
    let from = lines.findIndex(l => new RegExp(`^ +(static )?(void|ArchRule) ${member}\\(`).test(l));
    const indent = lines[from].search(/\S/);
    const to = lines.findIndex((l, i) => i > from && l === ' '.repeat(indent) + '}');
    while (/^\s*(@|\/\*\*|\*|\/\/)/.test(lines[from - 1])) from--;
    lines = lines.slice(from, to + 1);
  }
  const indent = Math.min(...lines.filter(l => l.trim()).map(l => l.search(/\S/)));
  return lines.map(l => l.slice(indent)).join('\n').trim();
}

function quote(label, ref) {
  const title = el('h3', `${label}: `);
  const link = Object.assign(el('a', ref.file.split('/').pop() + (ref.member ? ` · ${ref.member}` : '')), { href: REPO + ref.file });
  title.append(link);
  const pre = el('pre', 'Loading…');
  fetch('source/' + ref.file)
    .then(response => response.ok ? response.text() : Promise.reject())
    .then(text => { pre.textContent = extract(text, ref); })
    .catch(() => { pre.textContent = 'Source not available'; });
  return [title, pre];
}

async function run(scenario, output) {
  output.replaceChildren();
  const keys = {};
  for (const step of scenario.steps) {
    keys[step.key] ??= Array.from(crypto.getRandomValues(new Uint8Array(16)), b => b.toString(16).padStart(2, '0')).join('');
    const sent = step.body.lines.map(l => `${l.quantity} × ${l.sku}`).join(', ');
    try {
      const response = await fetch('/api/orders', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': keys[step.key] },
        body: JSON.stringify(step.body)
      });
      const data = await response.json();
      const result = response.ok ? `order ${data.id.slice(0, 8)}${response.headers.get('Idempotent-Replay') ? ' (replayed)' : ''}` : data.detail;
      const expected = response.status === step.expect ? '' : ` (expected ${step.expect}: demo stock may be used up)`;
      output.append(el('li', `${sent} → ${response.status} ${result}${expected}`));
    } catch {
      output.append(el('li', `${sent} → no answer from the application`));
    }
  }
}

function picker(items, buttons, panel, render) {
  const all = items.map(item => {
    const button = el('button', item.name, 'secondary');
    button.onclick = () => {
      all.forEach(b => b.setAttribute('aria-pressed', b === button));
      const card = el('div', '', 'card');
      card.append(el('p', item.text), ...render(item));
      panel.replaceChildren(card);
    };
    return button;
  });
  buttons.replaceChildren(...all);
  all[0].click();
}

fetch('architecture.json').then(r => r.json()).then(({ layers, principles, scenarios }) => {
  for (const node of document.querySelectorAll('.layer')) {
    const layer = layers.find(l => l.id === node.dataset.layer);
    const select = () => {
      document.querySelectorAll('.layer').forEach(n => n.setAttribute('aria-pressed', n === node));
      const list = el('ul');
      list.append(...layer.classes.map(name => el('li', name)));
      $('layer').replaceChildren(el('h3', layer.name), el('div', layer.text), list);
    };
    node.onclick = select;
    node.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); select(); } };
    if (layer.id === 'domain') select();
  }
  picker(principles, $('principles'), $('principle'), p => [...quote('Class', p.code), ...quote('Test', p.test)]);
  picker(scenarios, $('scenarios'), $('scenario'), s => {
    const parts = [];
    if (s.steps) {
      const button = el('button', 'Run it');
      const output = el('ul');
      button.onclick = async () => { button.disabled = true; await run(s, output); button.disabled = false; };
      parts.push(button, output);
    }
    return [...parts, ...quote('Code', s.code), ...quote('Test', s.test)];
  });
});

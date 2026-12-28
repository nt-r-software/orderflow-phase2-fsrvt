const $ = id => document.getElementById(id);
const money = cents => '€' + (cents / 100).toFixed(2);
const el = (tag, text, className) => Object.assign(document.createElement(tag), { textContent: text ?? '', className: className ?? '' });
let last;      // last request sent: the replay button repeats it exactly
let pending;   // request without a definite answer: buying the same again reuses its key

function say(text, error) {
  $('message').textContent = text;
  $('message').className = error ? 'error' : '';
}

async function send(order) {
  last = order;
  $('replay').disabled = false;
  try {
    const response = await fetch('/api/orders', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Idempotency-Key': order.key },
      body: order.body
    });
    const data = await response.json();
    if (response.status < 500) pending = undefined;
    if (!response.ok) say(`${response.status}: ${data.detail ?? 'request rejected'}`, true);
    else if (response.status === 200) say(`200: replayed order ${data.id.slice(0, 8)}, stock untouched`);
    else say(`201: order ${data.id.slice(0, 8)} placed for ${money(data.totalCents)}`);
  } catch {
    say('No answer. Buying the same item again reuses the key, so it cannot duplicate.', true);
  }
  await refresh();
}

function buy(sku, quantity) {
  const body = JSON.stringify({ customerName: $('customer').value, lines: [{ sku, quantity }] });
  if (pending?.body !== body) {
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    pending = { body, key: Array.from(bytes, b => b.toString(16).padStart(2, '0')).join('') };
  }
  return send(pending);
}

function productCard({ product, available }) {
  const card = el('div', '', 'card');
  const quantity = Object.assign(el('input'), { type: 'number', min: 1, max: 10, value: 1, ariaLabel: 'Quantity' });
  quantity.dataset.sku = product.sku;
  const button = Object.assign(el('button', available ? 'Order' : 'Sold out'), { disabled: !available });
  button.onclick = async () => { button.disabled = true; await buy(product.sku, Number(quantity.value)); };
  const row = el('div', '', 'row');
  row.append(quantity, button);
  card.append(el('h3', product.name), el('div', `${product.color} · ${product.size}`, 'muted'),
    el('div', `${money(product.priceCents)} · ${available} in stock`), row);
  return card;
}

async function refresh(redrawProducts = true) {
  const [products, orders, pipeline] = await Promise.all(
    ['/api/products', '/api/orders', '/api/pipeline'].map(url => fetch(url).then(r => r.json())));
  if (redrawProducts) $('products').replaceChildren(...products.map(productCard));
  for (const [id, value] of Object.entries(pipeline)) $(id).textContent = value;
  $('orders').replaceChildren(...orders.map(order => {
    const row = el('tr');
    row.append(el('td', order.id.slice(0, 8)), el('td', order.customerName),
      el('td', order.lines.map(l => `${l.quantity} × ${l.sku}`).join(', ')), el('td', money(order.totalCents)));
    return row;
  }));
}

$('replay').onclick = () => send(last);
refresh();
setInterval(() => refresh(false).catch(() => {}), 2000);

let currentUser = null;
let selectedCategory = null;
let currentFilter = 'all';
let currentProductId = null;
let selectedRating = 0;
let searchTimeout = null;
let currentPage = 0;
let loadGeneration = 0;
let priceRangeData = {};

function decodeJWT(token) {
  const payload = JSON.parse(atob(token.split('.')[1]));
  return { username: payload.sub, role: payload.role };
}

async function apiFetch(url, options = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (currentUser) headers['Authorization'] = 'Bearer ' + currentUser.token;
  const res = await fetch('/api' + url, { headers, ...options });
  if (res.status === 401) {
    currentUser = null;
    localStorage.removeItem('isd_user');
    showView('auth-view');
    updateNavbar();
    return null;
  }
  if (res.status === 204) return null;
  return res.json().catch(() => null);
}

window.addEventListener('DOMContentLoaded', () => {
  const saved = localStorage.getItem('isd_user');
  if (saved) { currentUser = JSON.parse(saved); showCatalog(); }
  else showView('auth-view');
});

function showView(id) {
  document.querySelectorAll('.view').forEach(v => v.style.display = 'none');
  const el = document.getElementById(id);
  el.style.display = id === 'auth-view' ? 'flex' : 'block';
}

function switchTab(tab) {
  document.getElementById('login-form').style.display    = tab === 'login'    ? 'block' : 'none';
  document.getElementById('register-form').style.display = tab === 'register' ? 'block' : 'none';
  document.getElementById('tab-login').classList.toggle('active',    tab === 'login');
  document.getElementById('tab-register').classList.toggle('active', tab === 'register');
}

async function doLogin(e) {
  e.preventDefault();
  const u = document.getElementById('login-username').value.trim();
  const p = document.getElementById('login-password').value;
  const errEl = document.getElementById('login-error');
  errEl.style.display = 'none';

  const res = await fetch('/api/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username: u, password: p })
  });
  const data = await res.json().catch(() => ({}));

  if (!res.ok || !data.token) {
    errEl.textContent = data.error || 'Credenziali non valide';
    errEl.style.display = 'block';
    return;
  }
  const { username, role } = decodeJWT(data.token);
  currentUser = { token: data.token, username, role };
  localStorage.setItem('isd_user', JSON.stringify(currentUser));
  showCatalog();
}

async function doRegister(e) {
  e.preventDefault();
  const u = document.getElementById('reg-username').value.trim();
  const p = document.getElementById('reg-password').value;
  const r = document.getElementById('reg-role').value;
  const errEl = document.getElementById('reg-error');
  const okEl  = document.getElementById('reg-success');
  errEl.style.display = 'none';
  okEl.style.display  = 'none';

  const res = await fetch('/api/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username: u, password: p, role: r })
  });
  const data = await res.json().catch(() => ({}));

  if (res.ok) {
    okEl.textContent = data.message || 'Account creato!';
    okEl.style.display = 'block';
    setTimeout(() => switchTab('login'), 1500);
  } else {
    errEl.textContent = data.error || 'Errore di registrazione';
    errEl.style.display = 'block';
  }
}

function logout() {
  currentUser = null;
  localStorage.removeItem('isd_user');
  showView('auth-view');
  updateNavbar();
  document.getElementById('nav-stats').style.display = 'none';
}

function updateNavbar() {
  const navUser   = document.getElementById('nav-user');
  const navLogout = document.getElementById('nav-logout');
  const navSearch = document.getElementById('nav-search');
  if (currentUser) {
    navUser.textContent     = currentUser.username + ' (' + currentUser.role + ')';
    navUser.style.display   = 'inline';
    navLogout.style.display = 'inline';
    navSearch.style.display = 'flex';
    document.getElementById('nav-stats').style.display =
      currentUser.role === 'ADMIN' ? 'inline' : 'none';
  } else {
    navUser.style.display   = 'none';
    navLogout.style.display = 'none';
    navSearch.style.display = 'none';
    document.getElementById('nav-stats').style.display = 'none';
  }
}

function showCatalog() {
  const returning = currentProductId !== null;
  currentProductId = null;
  showView('catalog-view');
  updateNavbar();
  if (!returning) {
    resetFilters();
    loadCategories();
    loadProducts();
  }
}

async function loadCategories() {
  const cats = await apiFetch('/categorie');
  if (!cats) return;
  const ul = document.getElementById('category-list');
  ul.innerHTML = '<li><a class="active" onclick="selectCategory(null, this)">Tutte</a></li>';
  cats.forEach(cat => {
    const li = document.createElement('li');
    li.innerHTML = `<a onclick="selectCategory('${cat.replace(/'/g,"\\'")}', this)" title="${cat}">${cat}</a>`;
    ul.appendChild(li);
  });
}

function selectCategory(cat, el) {
  document.querySelectorAll('.sidebar li a').forEach(a => a.classList.remove('active'));
  el.classList.add('active');
  if (cat === selectedCategory) return;
  selectedCategory = cat;
  loadProducts();
}

function setFilter(filter) {
  currentFilter = filter;
  document.querySelectorAll('.btn-filter').forEach(b => b.classList.remove('active'));
  document.getElementById('filter-' + filter)?.classList.add('active');
  loadProducts();
}

async function loadProducts() {
  currentPage = 0;
  const generation = ++loadGeneration;
  const grid  = document.getElementById('product-grid');
  const title = document.getElementById('catalog-title');
  grid.innerHTML = '<div class="loading">Caricamento...</div>';
  const cat = selectedCategory;

  let url;
  if (currentFilter === 'range') {
    title.textContent = 'Fasce di prezzo' + (cat ? ' — ' + cat : '');
    await loadPriceRanges(cat, generation);
    return;
  } else if (currentFilter === 'top') {
    if (!cat) { grid.innerHTML = '<div class="empty-state">Seleziona una categoria</div>'; return; }
    url = '/products/top-rating?category=' + encodeURIComponent(cat) + '&page=0';
    title.textContent = 'Top rated — ' + cat;
  } else if (currentFilter === 'price') {
    if (!cat) { grid.innerHTML = '<div class="empty-state">Seleziona una categoria</div>'; return; }
    url = '/products/best-price?category=' + encodeURIComponent(cat) + '&page=0';
    title.textContent = 'Miglior prezzo — ' + cat;
  } else {
    url = '/products?page=0' + (cat ? '&category=' + encodeURIComponent(cat) : '');
    title.textContent = cat ? 'Categoria: ' + cat : 'Tutti i prodotti';
  }

  const products = await apiFetch(url);
  if (loadGeneration !== generation) return;
  renderProductGrid(products, grid);

  const pageSize = currentFilter === 'all' ? 100 : 10;
  if (products && products.length === pageSize) {
    appendLoadMoreButton(grid, currentFilter === 'all' ? 'Carica altri 100' : 'Carica altri 10');
  }
}

async function loadMoreProducts() {
  const generation = loadGeneration;
  currentPage++;
  const grid = document.getElementById('product-grid');
  document.getElementById('load-more-btn')?.remove();
  const loading = document.createElement('div');
  loading.className = 'loading';
  loading.textContent = 'Caricamento...';
  grid.appendChild(loading);

  let url;
  if (currentFilter === 'top') {
    url = '/products/top-rating?category=' + encodeURIComponent(selectedCategory) + '&page=' + currentPage;
  } else if (currentFilter === 'price') {
    url = '/products/best-price?category=' + encodeURIComponent(selectedCategory) + '&page=' + currentPage;
  } else {
    url = '/products?page=' + currentPage + (selectedCategory ? '&category=' + encodeURIComponent(selectedCategory) : '');
  }

  const products = await apiFetch(url);
  if (loadGeneration !== generation) { loading.remove(); return; }
  loading.remove();
  if (!products || products.length === 0) return;
  products.forEach(p => grid.appendChild(buildCard(p)));
  const pageSize = currentFilter === 'all' ? 100 : 10;
  if (products.length === pageSize) appendLoadMoreButton(grid, currentFilter === 'all' ? 'Carica altri 100' : 'Carica altri 10');
}

function appendLoadMoreButton(grid, label) {
  const btn = document.createElement('button');
  btn.id = 'load-more-btn';
  btn.className = 'btn btn-load-more';
  btn.textContent = label;
  btn.onclick = loadMoreProducts;
  grid.appendChild(btn);
}

// Card prodotto (factory unica)
function buildCard(p) {
  const card = document.createElement('div');
  card.className = 'product-card';
  card.dataset.id = p.id;
  card.dataset.product = JSON.stringify(p);
  card.onclick = () => showProductDetail(JSON.parse(card.dataset.product));
  card.innerHTML = `
    <div class="name">${esc(p.name)}</div>
    <div class="brand">${esc(p.brand || '')}</div>
    <div class="rating"><span class="stars">${stars(p.rating)}</span> ${p.rating} <span class="reviews-count">(${p.reviewCount})</span></div>
    <div class="price">£${p.price}</div>`;
  return card;
}

function renderProductGrid(products, container) {
  if (!products || products.length === 0) {
    container.innerHTML = '<div class="empty-state">Nessun prodotto trovato</div>';
    return;
  }
  container.innerHTML = '';
  products.forEach(p => container.appendChild(buildCard(p)));
}

// --------------------------------------------------------------
// DETTAGLIO PRODOTTO — usa il Request Batch per
// recuperare recensioni e prodotti simili in UNA sola chiamata
// --------------------------------------------------------------
function showProductDetail(product) {
  currentProductId = product.id;
  showView('product-view');
  updateNavbar();
  document.getElementById('product-info').innerHTML = `
    <div class="detail-name">${esc(product.name)}</div>
    <div class="detail-meta">
      <div class="meta-item"><span class="meta-label">Brand</span><span class="meta-value">${esc(product.brand || '—')}</span></div>
      <div class="meta-item"><span class="meta-label">Categoria</span><span class="meta-value">${esc(product.category)}</span></div>
      <div class="meta-item"><span class="meta-label">Prezzo</span><span class="meta-value meta-price">£${product.price}</span></div>
      <div class="meta-item"><span class="meta-label">Rating</span><span class="meta-value"><span class="meta-stars">${stars(product.rating)}</span> ${product.rating}</span></div>
      <div class="meta-item"><span class="meta-label">Recensioni</span><span class="meta-value">${product.reviewCount}</span></div>
    </div>
    ${product.description ? `<div class="detail-description">${esc(product.description)}</div>` : ''}`;

  if (currentUser && currentUser.role === 'ADMIN') {
    const btn = document.createElement('button');
    btn.className = 'btn btn-admin-product';
    btn.textContent = '✏️ Modifica prodotto';
    btn.onclick = () => showProductEditForm(product);
    document.getElementById('product-info').appendChild(btn);
  }

  document.getElementById('reviews-list').innerHTML = '<div class="loading">Caricamento...</div>';
  document.getElementById('similar-grid').innerHTML = '';

  apiFetch('/batch', {
    method: 'POST',
    body: JSON.stringify({
      requests: [
        { type: 'REVIEWS', productId: product.id },
        { type: 'SIMILAR', productId: product.id }
      ]
    })
  }).then(result => {
    if (!result) return;
    const reviews = result['REVIEWS'] || [];
    renderReviews(reviews);
    if (reviews.length > 0) updateRatingHeader(reviews);
    renderProductGrid((result['SIMILAR'] || []).slice(0, 5), document.getElementById('similar-grid'));
  }).catch(() => {});

  const canReview = currentUser && (currentUser.role === 'REVIEWER' || currentUser.role === 'ADMIN');
  document.getElementById('add-review-section').style.display = canReview ? 'block' : 'none';
  resetReviewForm();
}

function renderReviews(reviews) {
  const list = document.getElementById('reviews-list');
  const isAdmin = currentUser && currentUser.role === 'ADMIN';
  if (!reviews || reviews.length === 0) {
    list.innerHTML = '<div class="no-reviews">Nessuna recensione ancora.</div>';
    return;
  }
  list.innerHTML = '';
  reviews.forEach(r => {
    const card = document.createElement('div');
    card.className = 'review-card';
    card.id = 'review-' + r.id;
    card.innerHTML = `
      <div class="review-header">
        <span class="review-author">${esc(r.username)}</span>
        <span class="review-stars">${stars(r.rating)} ${r.rating}</span>
        ${isAdmin ? `<div class="admin-actions">
          <button class="btn-admin-edit" title="Modifica" onclick="startEditReview(${r.id},'${esc(r.body).replace(/'/g,"\\'")}',${r.rating})">✏️</button>
          <button class="btn-admin-delete" title="Elimina" onclick="deleteReview(${r.id})">🗑️</button>
        </div>` : ''}
      </div>
      <div class="review-content">${esc(r.body)}</div>
      <div class="review-date">${r.createdAt ? r.createdAt.substring(0, 10) : ''}</div>`;
    list.appendChild(card);
  });
}

function updateRatingHeader(reviews) {
  if (!reviews.length) return;
  const avg = Math.round((reviews.reduce((s, r) => s + r.rating, 0) / reviews.length) * 10) / 10;
  const count = reviews.length;

  // Aggiorna header nel dettaglio prodotto
  const ratingEl = document.querySelector('.meta-stars');
  if (ratingEl) ratingEl.parentElement.innerHTML = `<span class="meta-stars">${stars(avg)}</span> ${avg}`;
  document.querySelectorAll('.meta-item').forEach(item => {
    if (item.querySelector('.meta-label')?.textContent === 'Recensioni') {
      item.querySelector('.meta-value').textContent = count;
    }
  });

  // Aggiorna la card nella griglia del catalogo (già nel DOM, solo nascosta)
  const card = document.querySelector(`.product-card[data-id="${currentProductId}"]`);
  if (card) {
    card.querySelector('.rating').innerHTML =
      `<span class="stars">${stars(avg)}</span> ${avg} <span class="reviews-count">(${count})</span>`;
    const stored = JSON.parse(card.dataset.product);
    stored.rating = avg;
    stored.reviewCount = count;
    card.dataset.product = JSON.stringify(stored);
  }
}

async function loadReviews(productId) {
  const reviews = await apiFetch('/products/' + productId + '/reviews');
  renderReviews(reviews || []);
  updateRatingHeader(reviews || []);
}

function setStar(val) {
  selectedRating = val;
  document.getElementById('review-rating').value = val;
  document.querySelectorAll('.star-picker .star').forEach((s, i) => s.classList.toggle('selected', i < val));
}

function resetReviewForm() {
  selectedRating = 0;
  document.getElementById('review-content').value = '';
  document.getElementById('review-rating').value  = '0';
  document.querySelectorAll('.star-picker .star').forEach(s => s.classList.remove('selected'));
  document.getElementById('review-error').style.display   = 'none';
  document.getElementById('review-success').style.display = 'none';
}

// --------------------------------------------------------------
// AGGIUNTA RECENSIONE — POST con campo 'body' (non 'testo')
// L'Idempotent Receiver rifiuta con 409 se duplicato
// --------------------------------------------------------------
async function doAddReview(e) {
  e.preventDefault();
  const content = document.getElementById('review-content').value.trim();
  const rating  = parseFloat(document.getElementById('review-rating').value);
  const errEl   = document.getElementById('review-error');
  const okEl    = document.getElementById('review-success');
  errEl.style.display = 'none';
  okEl.style.display  = 'none';
  if (rating === 0) {
    errEl.textContent = 'Seleziona una valutazione (1-5 stelle)';
    errEl.style.display = 'block';
    return;
  }
  const res = await fetch('/api/products/' + currentProductId + '/reviews', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Authorization': 'Bearer ' + currentUser.token
    },
    body: JSON.stringify({ username: currentUser.username, body: content, rating })
  });
  const data = await res.json().catch(() => ({}));
  if (res.status === 409) {
    errEl.textContent = data.error || 'Hai già recensito questo prodotto';
    errEl.style.display = 'block';
    return;
  }
  if (!res.ok) {
    errEl.textContent = 'Errore durante la pubblicazione';
    errEl.style.display = 'block';
    return;
  }
  okEl.textContent = 'Recensione pubblicata!';
  okEl.style.display = 'block';
  resetReviewForm();
  loadReviews(currentProductId);
}

function onSearch(value) {
  clearTimeout(searchTimeout);
  if (!value.trim()) { loadProducts(); return; }
  searchTimeout = setTimeout(async () => {
    const grid = document.getElementById('product-grid');
    document.getElementById('catalog-title').textContent = 'Risultati per "' + value + '"';
    grid.innerHTML = '<div class="loading">Ricerca...</div>';
    let results = await apiFetch('/products/search?q=' + encodeURIComponent(value));
    if (selectedCategory) results = (results || []).filter(p => p.category === selectedCategory);
    renderProductGrid(results, grid);
  }, 400);
}

function resetFilters() {
  currentFilter = 'all';
  document.querySelectorAll('.btn-filter').forEach(b => b.classList.remove('active'));
  document.getElementById('filter-all')?.classList.add('active');
  const searchInput = document.getElementById('search-input');
  if (searchInput) searchInput.value = '';
}

function stars(rating) {
  const r = Math.round(rating || 0);
  return '★'.repeat(r) + '☆'.repeat(5 - r);
}

function esc(str) {
  if (!str) return '';
  return str.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
}

// ===== ADMIN: modifica recensioni =====

function startEditReview(reviewId, currentBody, currentRating) {
  const card = document.getElementById('review-' + reviewId);
  card.querySelector('.admin-edit-box')?.remove();
  const box = document.createElement('div');
  box.className = 'admin-edit-box';
  box.innerHTML = `
    <h4>Modifica recensione</h4>
    <div class="review-edit-form">
      <textarea class="edit-review-text" rows="3">${currentBody}</textarea>
      <select class="edit-review-rating">
        ${[1,2,3,4,5].map(v => `<option value="${v}" ${Math.round(currentRating)===v?'selected':''}>${v} stelle</option>`).join('')}
      </select>
      <div style="margin-top:0.5rem;display:flex;gap:0.5rem;">
        <button class="btn btn-primary" onclick="saveEditReview(${reviewId})">Salva</button>
        <button class="btn btn-ghost" style="color:var(--text)" onclick="loadReviews(currentProductId)">Annulla</button>
      </div>
    </div>`;
  card.appendChild(box);
}

async function saveEditReview(reviewId) {
  const card = document.getElementById('review-' + reviewId);
  const body   = card.querySelector('.edit-review-text').value.trim();
  const rating = parseFloat(card.querySelector('.edit-review-rating').value);
  await apiFetch('/products/' + currentProductId + '/reviews/' + reviewId, {
    method: 'PATCH',
    body: JSON.stringify({ body, rating })
  });
  loadReviews(currentProductId);
}

async function deleteReview(reviewId) {
  if (!confirm('Eliminare questa recensione?')) return;
  await apiFetch('/products/' + currentProductId + '/reviews/' + reviewId, { method: 'DELETE' });
  loadReviews(currentProductId);
}


function showProductEditForm(product) {
  const info = document.getElementById('product-info');
  info.querySelector('.admin-edit-box')?.remove();
  const box = document.createElement('div');
  box.className = 'admin-edit-box';
  box.innerHTML = `
    <h4>Modifica prodotto</h4>
    <div class="field"><label>Prezzo (£)</label><input type="number" id="edit-price" step="0.01" value="${product.price}"></div>
    <div class="field"><label>Descrizione</label><textarea id="edit-desc" rows="4">${esc(product.description || '')}</textarea></div>
    <div style="display:flex;gap:0.5rem;">
      <button class="btn btn-primary" onclick="saveProductEdit(${product.id})">Salva</button>
      <button class="btn btn-ghost" style="color:var(--text)" onclick="this.closest('.admin-edit-box').remove()">Annulla</button>
    </div>`;
  info.appendChild(box);
}

async function saveProductEdit(productId) {
  const price       = parseFloat(document.getElementById('edit-price').value);
  const description = document.getElementById('edit-desc').value.trim();
  const saved = await apiFetch('/products/' + productId, {
    method: 'PATCH',
    body: JSON.stringify({ price, description })
  });
  if (!saved) return;

  const info = document.getElementById('product-info');
  info.querySelector('.admin-edit-box')?.remove();

  // Aggiorna prezzo nel dettaglio prodotto
  const priceEl = info.querySelector('.meta-price');
  if (priceEl) priceEl.textContent = '£' + price.toFixed(2);

  // Aggiorna descrizione: crea il div se non esiste, lo rimuove se svuotato
  let descEl = info.querySelector('.detail-description');
  if (description) {
    if (descEl) {
      descEl.textContent = description;
    } else {
      descEl = document.createElement('div');
      descEl.className = 'detail-description';
      descEl.textContent = description;
      const btn = info.querySelector('.btn-admin-product');
      info.insertBefore(descEl, btn);
    }
  } else if (descEl) {
    descEl.remove();
  }

  const card = document.querySelector(`.product-card[data-id="${productId}"]`);
  if (card) {
    card.querySelector('.price').textContent = '£' + price.toFixed(2);
    const stored = JSON.parse(card.dataset.product);
    stored.price = price;
    stored.description = description;
    card.dataset.product = JSON.stringify(stored);
  }
}

// ===== AI SEARCH =====

function toggleAiSearch() {
  const bar = document.getElementById('ai-search-bar');
  const open = bar.style.display !== 'none';
  bar.style.display = open ? 'none' : 'block';
  if (!open) document.getElementById('ai-query').focus();
}

function closeAiSearch() {
  document.getElementById('ai-search-bar').style.display = 'none';
  document.getElementById('ai-result').innerHTML = '';
  document.getElementById('ai-query').value = '';
}

// ===== FASCE DI PREZZO =====

async function loadPriceRanges(category, generation) {
  const grid = document.getElementById('product-grid');
  const url = '/products/by-price-range' + (category ? '?category=' + encodeURIComponent(category) : '');
  const data = await apiFetch(url);
  if (!data || loadGeneration !== generation) return;
  renderPriceRanges(data, grid);
}

function renderPriceRanges(data, container) {
  priceRangeData = data;
  container.innerHTML = '';
  for (const [label, products] of Object.entries(data)) {
    const group = document.createElement('div');
    group.className = 'price-range-group';
    group.dataset.rangeLabel = label;
    group.innerHTML = `
      <div class="price-range-title" onclick="togglePriceGroup(this)">
        <span>${esc(label)} <span style="color:var(--text-secondary);font-size:0.85rem">(${products.length} prodotti)</span></span>
        <span class="price-range-toggle">▼</span>
      </div>
      <div class="price-range-body">
        <div class="product-grid"></div>
        ${products.length > 4 ? `<button class="btn-show-more" onclick="showAllInRange(this)">Mostra tutti i ${products.length} prodotti</button>` : ''}
      </div>`;
    container.appendChild(group);
    const subgrid = group.querySelector('.product-grid');
    if (products.length === 0) {
      subgrid.innerHTML = '<div class="price-range-empty">Nessun prodotto in questa fascia</div>';
    } else {
      products.slice(0, 4).forEach(p => subgrid.appendChild(buildCard(p)));
    }
  }
}

function togglePriceGroup(titleEl) {
  const body = titleEl.nextElementSibling;
  const toggle = titleEl.querySelector('.price-range-toggle');
  const isOpen = body.style.display !== 'none';
  body.style.display = isOpen ? 'none' : 'block';
  toggle.textContent = isOpen ? '▶' : '▼';
}

function showAllInRange(btn) {
  const label = btn.closest('.price-range-group').dataset.rangeLabel;
  const products = priceRangeData[label] || [];
  const subgrid = btn.previousElementSibling;
  subgrid.innerHTML = '';
  products.forEach(p => subgrid.appendChild(buildCard(p)));
  btn.remove();
}

async function doAiSearch() {
  const query = document.getElementById('ai-query').value.trim();
  if (!query) return;
  const resultDiv = document.getElementById('ai-result');
  resultDiv.innerHTML = '<div class="loading">🤖 Ricerca in corso...</div>';

  const res = await fetch('/api/products/ai-search', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Authorization': 'Bearer ' + currentUser.token
    },
    body: JSON.stringify({ query })
  });

  if (!res.ok) {
    const data = await res.json().catch(() => ({}));
    resultDiv.innerHTML = '<div class="error-msg">' + esc(data.error || 'Errore AI') + '</div>';
    return;
  }

  const p = await res.json();
  resultDiv.innerHTML = '';
  const card = document.createElement('div');
  card.className = 'ai-result-card';
  card.onclick = () => { closeAiSearch(); showProductDetail(p); };
  card.innerHTML = `
    <div class="ai-result-label">🤖 Miglior risultato trovato dall'AI</div>
    <div class="ai-result-name">${esc(p.name)}</div>
    <div class="ai-result-meta">${esc(p.brand || '')} — ${esc(p.category)}</div>
    <div style="margin-top:0.5rem;display:flex;align-items:center;gap:1rem">
      <span class="ai-result-price">£${p.price}</span>
      <span style="color:#f9a825">${stars(p.rating)}</span>
      <span style="color:var(--text-secondary);font-size:0.85rem">${p.rating} (${p.reviewCount} rec.)</span>
    </div>
    ${p.description ? `<div class="ai-result-desc">${esc(p.description.substring(0, 150))}...</div>` : ''}
    <div class="ai-result-hint">Clicca per vedere il dettaglio →</div>`;
  resultDiv.appendChild(card);
}

// ===== STATISTICHE (solo ADMIN) =====

let chartInstances = {};

async function showStats() {
  showView('stats-view');
  updateNavbar();
  const data = await apiFetch('/stats');
  if (!data) return;

  renderChart('chart-category', 'bar', data.productsByCategory, 'Prodotti',
    ['#1565c0','#1976d2','#1e88e5','#42a5f5','#90caf9','#0d47a1','#2196f3','#64b5f6','#bbdefb','#e3f2fd']);

  renderChart('chart-rating', 'doughnut', data.ratingDistribution, 'Prodotti',
    ['#ef5350','#ffa726','#ffee58','#66bb6a','#26a69a']);

  renderChart('chart-price', 'bar', data.priceDistribution, 'Prodotti',
    ['#66bb6a','#42a5f5','#ffa726','#ef5350']);
}

function renderChart(id, type, items, label, colors) {
  if (chartInstances[id]) chartInstances[id].destroy();
  const ctx = document.getElementById(id).getContext('2d');
  chartInstances[id] = new Chart(ctx, {
    type,
    data: {
      labels: items.map(i => i.label),
      datasets: [{ label, data: items.map(i => i.count),
        backgroundColor: colors, borderRadius: type === 'bar' ? 4 : 0 }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { display: type === 'doughnut' } }
    }
  });
}
/*
 * IntentACL arayüzü (YB-01): oturum, niyet girişi, değişiklik kümeleri (onay kuyruğu), ağ ve kullanıcı
 * ekranları. Arka ucun REST API'sini (YB-02) kullanır; ayrı bir derleme adımı ya da dış kütüphane yoktur.
 *
 * Oturum (YB-03): sunucu oturum çerezi verir; her yazma isteği XSRF-TOKEN çerezindeki CSRF belirtecini
 * X-XSRF-TOKEN başlığında gönderir. Düğmeler kullanıcının rolüne göre gösterilir; asıl yetki denetimi
 * sunucudadır.
 *
 * Güvenlik: sunucudan gelen hiçbir metin (niyet, model çıktısı, açıklamalar) HTML olarak
 * yorumlanmaz. Bütün öğeler h() ile kurulur; metinler metin düğümü olarak eklenir.
 */
'use strict';

const TZ = 'Europe/Istanbul'; // SRS DB-03: saklama UTC, gösterim yerel saat
const DATE = new Intl.DateTimeFormat('tr-TR', { timeZone: TZ, dateStyle: 'short', timeStyle: 'medium' });
const MAX_INTENT = 1000;
const ROLES = { TALEP_EDEN: 'Talep Eden', AG_UZMANI: 'Ağ Uzmanı', YONETICI: 'Yönetici' };

/** Oturum: { user: {username, roles, ...}, separationOfDuties } ya da null. */
let session = null;
const me = () => session && session.user;
const has = (role) => !!(me() && me().roles.includes(role));

const STATUS = {
  PENDING_APPROVAL: ['Onay bekliyor', 'accent'],
  BLOCKED: ['Engellendi', 'bad'],
  NEEDS_CLARIFICATION: ['Netleştirme gerekli', 'warn'],
  TRANSLATION_FAILED: ['Çeviri başarısız', 'bad'],
  REJECTED: ['Reddedildi', ''],
  REVISED: ['Düzeltme istendi', 'warn'],
  APPLYING: ['Uygulanıyor', 'warn'],
  APPLIED: ['Uygulandı', 'ok'],
  APPLY_FAILED: ['Uygulama başarısız', 'bad'],
  OUTDATED: ['Geçersiz: ağ değişti', 'warn'],
};
const SEVERITY = { BLOCKING: ['Engelleyici', 'bad', 3], WARNING: ['Uyarı', 'warn', 2], INFO: ['Bilgi', '', 1] };
const CONFLICT = {
  DIRECT_CONTRADICTION: 'Doğrudan çelişki',
  SHADOWING: 'Gölgeleme',
  PROTECTED_FLOW_VIOLATION: 'Korunan akış ihlali',
  REDUNDANCY: 'Gereksizlik',
  CORRELATION: 'Korelasyon',
  GENERALIZATION: 'Genelleme',
};
const ATTEMPT = {
  OK: 'Geçerli', AMBIGUOUS: 'Belirsiz', PARSE_ERROR: 'JSON değil',
  VALIDATION_ERROR: 'Doğrulamadan geçmedi', PROVIDER_ERROR: 'Modele ulaşılamadı',
};
const FILTERS = [
  ['PENDING_APPROVAL', 'Onay bekleyen'], ['BLOCKED', 'Engellenen'], ['', 'Tümü'], ['APPLIED', 'Uygulanan'],
  ['REJECTED', 'Reddedilen'], ['REVISED', 'Düzeltilen'], ['NEEDS_CLARIFICATION', 'Netleştirme'], ['APPLY_FAILED', 'Başarısız'],
];
const EXAMPLES = [
  'Guests must not be able to ping the web server.',
  'Block all traffic from the guest network to the database server.',
  'Allow the staff network to reach the mail server over SMTP.',
  'Lab bilgisayarları dosya sunucusuna erişemesin.',
  'Remove the rule that blocks ping from guest_net to web_server.',
  'Nobody should be able to SSH into the web server.',
];

// ------------------------------------------------------------------ yardımcılar

/** Öğe kurar. Çocuklar dizgiyse metin düğümü olur (HTML yorumlanmaz). */
function h(tag, attrs, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v == null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'value') el.value = v;
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const c of children.flat(Infinity)) {
    if (c == null || c === false) continue;
    el.append(c instanceof Node ? c : String(c));
  }
  return el;
}

const view = () => document.getElementById('view');
const when = (iso) => (iso ? DATE.format(new Date(iso)) : '—');
const tag = (text, cls) => h('span', { class: 'tag ' + (cls || '') }, text);
const statusTag = (s) => tag(...(STATUS[s] || [s, '']));
const severityTag = (s) => tag(...(SEVERITY[s] || [s, '']).slice(0, 2));
const actionTag = (a) => tag(a === 'ret' ? 'ret' : 'izin', a === 'ret' ? 'deny' : 'allow');
const spinner = (text) => h('span', { class: 'muted' }, h('span', { class: 'spinner', 'aria-hidden': 'true' }), text);
const named = (n) => (n.name && n.name !== n.value
  ? h('span', {}, n.name, h('span', { class: 'value mono' }, n.value))
  : h('span', { class: 'mono' }, n.value));

function highestSeverity(conflicts) {
  return conflicts.reduce((best, c) =>
    (!best || SEVERITY[c.severity][2] > SEVERITY[best][2] ? c.severity : best), null);
}

function toast(text, bad) {
  const t = document.getElementById('toast');
  t.textContent = text;
  t.className = bad ? 'bad' : '';
  t.hidden = false;
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => { t.hidden = true; }, bad ? 8000 : 4000);
}

function csrfToken() {
  const c = document.cookie.split('; ').find((x) => x.startsWith('XSRF-TOKEN='));
  return c ? decodeURIComponent(c.slice('XSRF-TOKEN='.length)) : '';
}

/**
 * API çağrısı. Gövde verilirse POST (ya da method). Hata yanıtı RFC 9457 biçimindedir; açıklaması hata
 * iletisi olur. 401 gelirse oturum kapanmıştır: giriş ekranı açılır. 204 yanıtı null döndürür.
 */
async function api(path, body, method) {
  const init = { headers: {} };
  if (body !== undefined || method) {
    init.method = method || 'POST';
    init.headers['X-XSRF-TOKEN'] = csrfToken();
    if (body !== undefined) {
      init.headers['Content-Type'] = 'application/json; charset=utf-8';
      init.body = JSON.stringify(body);
    }
  }
  let res;
  try {
    res = await fetch('/api' + path, init);
  } catch (e) {
    throw new Error('Arka uca ulaşılamadı: ' + e.message);
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => undefined);
  if (!res.ok) {
    const err = new Error((data && (data.detail || data.title)) || ('HTTP ' + res.status + ' ' + res.statusText));
    err.status = res.status;
    if (res.status === 401 && path !== '/auth/login' && session) signedOut('Oturumunuz kapandı; yeniden oturum açın.');
    throw err;
  }
  if (data === undefined) throw new Error('Sunucudan beklenmeyen yanıt (JSON değil): ' + path);
  return data;
}

// ------------------------------------------------------------------ oturum (YB-03, UI-01)

/** Üst çubuğu oturuma göre çizer. */
function renderHeader() {
  const user = me();
  document.getElementById('tabs').hidden = !user;
  document.getElementById('who').hidden = !user;
  document.getElementById('users-tab').hidden = !has('YONETICI');
  document.getElementById('audit-tab').hidden = !has('YONETICI');
  document.getElementById('experiment-tab').hidden = !has('YONETICI');
  if (user) {
    document.getElementById('who-name').textContent = user.username;
    document.getElementById('who-roles').textContent = user.roleLabels.join(', ');
  }
}

function signedOut(message) {
  session = null;
  renderToken++;
  renderHeader();
  view().replaceChildren(loginForm(message));
}

function loginForm(message) {
  const name = h('input', { type: 'text', id: 'login-name', autocomplete: 'username', required: true });
  const pass = h('input', { type: 'password', id: 'login-pass', autocomplete: 'current-password', required: true });
  const error = h('div', {});
  const submit = h('button', { class: 'primary', type: 'submit' }, 'Oturum aç');
  async function login(ev) {
    ev.preventDefault();
    submit.disabled = true;
    try {
      await api('/auth/session'); // CSRF çerezi
      session = await api('/auth/login', { username: name.value, password: pass.value });
      renderHeader();
      route();
    } catch (e) {
      error.replaceChildren(h('p', { class: 'notice bad' }, e.message));
      pass.value = '';
      pass.focus();
    } finally {
      submit.disabled = false;
    }
  }
  setTimeout(() => name.focus(), 0);
  return h('form', { class: 'panel login', onsubmit: login },
    h('h1', {}, 'Oturum aç'),
    message ? h('p', { class: 'notice warn' }, message) : null,
    h('label', { class: 'field', for: 'login-name' }, h('span', {}, 'Kullanıcı adı'), name),
    h('label', { class: 'field', for: 'login-pass' }, h('span', {}, 'Parola'), pass),
    submit, error,
    h('p', { class: 'small muted' }, 'İlk açılışta "yonetici" kullanıcısı oluşturulur; parolası sunucu günlüğündedir ',
      '(ya da intentacl.auth.initial-admin-password ayarıyla verilir).'));
}

async function logout() {
  try {
    await api('/auth/logout', undefined, 'POST');
  } catch (e) {
    if (e.status !== 401) {
      toast('Oturum kapatılamadı: ' + e.message, true);
      return;
    }
  }
  // Sunucuya sorulur: oturum gerçekten kapandı mı (yeni CSRF çerezi de böylece gelir)
  const now = await api('/auth/session').catch(() => null);
  if (now && now.user) {
    toast('Oturum kapatılamadı; sayfayı yenileyin.', true);
    return;
  }
  signedOut('Oturum kapatıldı.');
}

/** Kendi rolleriniz değişince üst çubuk ve düğmeler yeni rollere göre çizilsin. */
async function refreshSession() {
  const now = await api('/auth/session');
  if (!now.user) {
    signedOut('Oturumunuz kapandı; yeniden oturum açın.');
    return false;
  }
  session = now;
  renderHeader();
  return true;
}

let badgeToken = 0;

async function refreshPendingCount() {
  if (!me()) return;
  const badge = document.getElementById('pending-count');
  const token = ++badgeToken;
  try {
    const n = (await api('/change-sets?status=PENDING_APPROVAL')).length;
    if (token !== badgeToken) return; // daha yeni bir istek var
    badge.textContent = n;
    badge.hidden = n === 0;
  } catch {
    if (token === badgeToken) badge.hidden = true;
  }
}

/** Bir küme değiştiğinde: sayaç güncellenir; kuyruk ya da o kümenin sayfası açıksa yeniden çizilir. */
function changeSetChanged(id) {
  const hash = location.hash;
  if (hash.startsWith('#/kuyruk') || hash === '#/kume/' + id) route();
  else refreshPendingCount();
}

// ------------------------------------------------------------------ yönlendirme

const routes = [
  [/^#\/niyet$/, 'niyet', showIntent],
  [/^#\/kullanicilar$/, 'kullanicilar', showUsers],
  [/^#\/denetim$/, 'denetim', showAudit],
  [/^#\/parola$/, '', showPassword],
  [/^#\/kuyruk(?:\?durum=([A-Z_]*))?$/, 'kuyruk', (m) => showQueue(m[1] ?? 'PENDING_APPROVAL')],
  [/^#\/kume\/(\d+)$/, 'kuyruk', (m) => showChangeSet(Number(m[1]))],
  [/^#\/ag$/, 'ag', showNetwork],
  [/^#\/envanter$/, 'ag', showInventoryEditor],
  [/^#\/ayarlar$/, 'ayarlar', showSettings],
  [/^#\/deneyler$/, 'deneyler', showExperiments],
  [/^#\/deney\/(\d+)$/, 'deneyler', (m) => showExperiment(Number(m[1]))],
];

let renderToken = 0;

async function route() {
  if (!me()) {
    signedOut();
    return;
  }
  const hash = location.hash || (has('TALEP_EDEN') ? '#/niyet' : '#/kuyruk');
  const match = routes.map(([re, tab, fn]) => [hash.match(re), tab, fn]).find(([m]) => m);
  if (!match) {
    location.hash = has('TALEP_EDEN') ? '#/niyet' : '#/kuyruk';
    return;
  }
  const [m, tab, fn] = match;
  document.querySelectorAll('.tabs a').forEach((a) => a.classList.toggle('active', a.dataset.tab === tab));
  const token = ++renderToken;
  view().replaceChildren(spinner('Yükleniyor…'));
  try {
    const content = await fn(m);
    if (token === renderToken) view().replaceChildren(content);
  } catch (e) {
    if (token === renderToken && e.status !== 401) view().replaceChildren(h('div', { class: 'notice bad' }, e.message));
  }
  refreshPendingCount();
}

// ------------------------------------------------------------------ niyet ekranı (UI-02, UI-05)

function showIntent(_m, prefill) {
  if (!has('TALEP_EDEN')) {
    return h('div', { class: 'panel' }, h('h1', {}, 'Niyet girişi'),
      h('p', { class: 'notice' }, 'Niyet girmek için Talep Eden rolü gerekir. Rolleriniz: ' + me().roleLabels.join(', ') + '.'),
      h('p', {}, h('a', { href: '#/kuyruk' }, 'Değişiklik kümelerine git →')));
  }
  const text = h('textarea', { id: 'intent', maxlength: MAX_INTENT, placeholder: 'Örn. Misafir ağı veritabanı sunucusuna erişemesin.' });
  text.value = prefill || '';
  const counter = h('span', { class: 'muted small' });
  const updateCounter = () => { counter.textContent = text.value.length + ' / ' + MAX_INTENT; };
  text.addEventListener('input', updateCounter);
  updateCounter();
  const result = h('div', {});
  const submit = h('button', { class: 'primary', type: 'submit' }, 'Çevir');

  async function translate(ev) {
    ev.preventDefault();
    if (!text.value.trim()) {
      toast('Niyet metni boş olamaz.', true);
      text.focus();
      return;
    }
    submit.disabled = true;
    result.replaceChildren(h('div', { class: 'panel' },
      spinner('Model niyeti çeviriyor ve çakışma denetimi yapılıyor. Yerel modelde 10–60 saniye sürebilir; bu sırada başka ekranlara geçebilirsiniz.')));
    try {
      const cs = await api('/intents', { text: text.value });
      result.replaceChildren(translationResult(cs, text, updateCounter));
      result.scrollIntoView({ block: 'start' });
      changeSetChanged(cs.id);
    } catch (e) {
      result.replaceChildren(h('div', { class: 'notice bad' }, e.message));
    } finally {
      submit.disabled = false;
    }
  }

  const names = api('/network/inventory').then((inv) => h('p', { class: 'small muted' },
    'Envanterdeki adlar: ', inv.map((o) => o.name).join(', '))).catch(() => null);

  const left = h('form', { class: 'panel', onsubmit: translate },
    h('h1', {}, 'Niyet girişi'),
    h('p', { class: 'muted small' }, 'Ağ erişim isteğini doğal dille yazın. Model kuralları önerir; çakışma denetimi ',
      'yapılır ve değişiklik uzman onayına gider. Ağa hiçbir şey onaysız yazılmaz.'),
    h('label', { class: 'field' }, h('span', {}, 'Niyet'), text),
    h('div', { class: 'row' }, submit, h('span', { class: 'spacer' }), counter));
  const examples = h('ul', { class: 'examples' }, EXAMPLES.map((e) =>
    h('li', {}, h('button', { type: 'button', onclick: () => { text.value = e; updateCounter(); text.focus(); } }, e))));
  const right = h('div', { class: 'panel' }, h('h3', {}, 'Örnek niyetler'), examples,
    h('p', { class: 'small muted' }, 'Silme isteği için var olan kuralı tarif edin (ör. “Remove the rule that …”).'));
  names.then((p) => { if (p) right.append(p); });
  return h('div', {}, h('div', { class: 'grid2' }, left, right), result);
}

/** Çeviri sonucunu niyet ekranında gösterir; netleştirme sorusuna yanıt verilebilir (UI-05). */
function translationResult(cs, textArea, updateCounter) {
  const box = h('div', { class: 'panel' },
    h('div', { class: 'row' }, h('h2', { style: 'margin:0' }, 'Değişiklik kümesi #' + cs.id), statusTag(cs.status),
      h('span', { class: 'spacer' }), h('a', { href: '#/kume/' + cs.id }, 'Ayrıntıya git →')),
    h('p', {}, h('span', { class: 'muted small' }, 'Çevrilen niyet: '), '“', cs.intent, '”'),
    h('p', { class: 'notice ' + noticeClass(cs) }, cs.detail));
  if (cs.status === 'NEEDS_CLARIFICATION' && cs.translation.question) {
    const answer = h('input', { type: 'text', id: 'answer-' + cs.id });
    const retry = (ev) => {
      ev.preventDefault();
      if (!answer.value.trim()) return;
      // Arka uç netleştirme yanıtını ayrı bir alan olarak almıyor; yanıt niyete eklenip yeniden çevrilir.
      const combined = cs.intent + '\nNetleştirme: ' + answer.value.trim();
      if (combined.length > MAX_INTENT) {
        toast('Niyet ve yanıt birlikte ' + combined.length + ' karakter; en fazla ' + MAX_INTENT + ' olabilir. Yanıtı kısaltın.', true);
        answer.focus();
        return;
      }
      const form = textArea.closest('form');
      if (!form || !form.isConnected) return;
      textArea.value = combined;
      updateCounter();
      form.requestSubmit();
    };
    box.append(h('form', { onsubmit: retry },
      h('label', { class: 'field', for: 'answer-' + cs.id }, h('span', {}, 'Modelin sorusu: ' + cs.translation.question + ' — yanıtınız:'), answer),
      h('button', { class: 'primary', type: 'submit' }, 'Yanıtla ve yeniden çevir')));
  }
  if (cs.changes.length) box.append(h('h3', {}, 'Önerilen kurallar'), rulesTable(cs.changes));
  if (cs.conflicts.length) box.append(h('h3', {}, 'Çakışmalar'), conflictList(cs.conflicts));
  return box;
}

function noticeClass(cs) {
  return { APPLIED: 'ok', PENDING_APPROVAL: '', REJECTED: '', REVISED: 'warn', NEEDS_CLARIFICATION: 'warn', OUTDATED: 'warn', APPLYING: 'warn' }[cs.status] ?? 'bad';
}

// ------------------------------------------------------------------ kuyruk ekranı (UI-06)

async function showQueue(status) {
  const list = await api('/change-sets' + (status ? '?status=' + status : ''));
  const filters = h('div', { class: 'filters' }, FILTERS.map(([s, label]) =>
    h('button', { type: 'button', class: s === status ? 'active' : '', onclick: () => { location.hash = '#/kuyruk?durum=' + s; } }, label)));
  const rows = list.map((cs) => {
    const sev = highestSeverity(cs.conflicts);
    return h('tr', { class: 'clickable', tabindex: 0, onclick: () => { location.hash = '#/kume/' + cs.id; },
      onkeydown: (e) => { if (e.key === 'Enter') location.hash = '#/kume/' + cs.id; } },
      h('td', { class: 'num' }, cs.id),
      h('td', {}, cs.intent.length > 110 ? cs.intent.slice(0, 110) + '…' : cs.intent),
      h('td', {}, cs.submittedBy),
      h('td', { class: 'small' }, when(cs.createdAt)),
      h('td', {}, statusTag(cs.status)),
      h('td', {}, sev ? severityTag(sev) : h('span', { class: 'muted small' }, 'yok')));
  });
  return h('div', { class: 'panel' },
    h('h1', {}, 'Değişiklik kümeleri'),
    h('p', { class: 'muted small' }, 'Her niyet bir değişiklik kümesi üretir. Onay bekleyenler ağ uzmanının kararını bekler.'),
    filters,
    rows.length
      ? h('table', {}, h('thead', {}, h('tr', {}, ['#', 'Niyet', 'Giren', 'Tarih (İstanbul)', 'Durum', 'En yüksek çakışma'].map((t) => h('th', {}, t)))),
        h('tbody', {}, rows))
      : h('p', { class: 'empty' }, 'Bu durumda değişiklik kümesi yok.'));
}

// ------------------------------------------------------------------ küme ayrıntısı (UI-03, UI-04, UI-06)

/** Sürmekte olan kararlar (küme kimliği → 'approve' | 'reject'); sayfadan çıkıp dönünce de bilinir. */
const inflight = new Map();

async function showChangeSet(id) {
  const [cs, history, calls, verification] = await Promise.all([api('/change-sets/' + id),
    api('/change-sets/' + id + '/history').catch(() => null),
    has('AG_UZMANI') || has('YONETICI') ? api('/change-sets/' + id + '/controller-calls').catch(() => null) : null,
    api('/change-sets/' + id + '/verification').catch(() => null)]);
  return changeSetPage(cs, history, calls, verification);
}

const VERDICT = { UYUMLU: ['Uyumlu', 'ok'], UYUMSUZ: ['Uyumsuz', 'bad'], ATLANDI: ['Atlandı', 'warn'], HATA: ['Hata', 'bad'] };
const EXPECTED = { ERISIM_VAR: 'erişim var', ERISIM_YOK: 'erişim yok', BELIRSIZ: 'belirsiz' };

/** Uygulanmış kümenin ağ doğrulaması (YB-13, SRS FR-37…39): Mininet'te test trafiği, beklentiyle karşılaştırma. */
function verificationPanel(cs, v) {
  const panel = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Ağ doğrulaması'));
  const status = h('div', {});
  const expert = has('AG_UZMANI');
  async function act(kind) {
    status.replaceChildren(spinner(kind === 'verify' ? 'Doğrulama ajanı Mininet\'te test trafiği gönderiyor…'
      : 'Kümenin tersini yapan yeni küme hazırlanıyor…'));
    try {
      const r = await api('/change-sets/' + cs.id + '/' + kind, {});
      if (kind === 'revert') {
        toast('Geri alma kümesi #' + r.id + ' oluşturuldu (' + (STATUS[r.status] || [r.status])[0] + '); onaylanınca ağ eski hâline döner.');
        location.hash = '#/kume/' + r.id;
        return;
      }
      const c = (k) => r.counts[k] || 0;
      toast('Küme #' + cs.id + ': ' + (c('UYUMSUZ') ? 'uyumsuz sonuç var' : c('HATA') ? 'bazı denemeler yapılamadı'
        : c('UYUMLU') ? 'ağ beklenenle uyuşuyor' : 'hiçbir deneme yapılamadı'), c('UYUMSUZ') > 0 || c('HATA') > 0);
      changeSetChanged(cs.id);
    } catch (e) {
      status.replaceChildren(h('p', { class: 'notice bad' }, e.message));
    }
  }
  const verifyButton = h('button', { type: 'button', onclick: () => act('verify') }, 'Yeniden doğrula');
  const revertButton = h('button', { type: 'button', class: 'bad', onclick: () => act('revert') }, 'Kümeyi geri al');
  if (v && !v.enabled) {
    panel.append(h('p', { class: 'muted small' }, 'Doğrulama ajanı ayarlanmamış (intentacl.verification.agent-url); yeni doğrulama yapılamaz.'));
  }
  if (!v || !v.results.length) {
    if (v && v.enabled) panel.append(h('p', { class: 'muted small' }, 'Bu küme henüz doğrulanmadı.'));
  } else {
    const n = (k) => v.counts[k] || 0;
    const [cls, text] = n('UYUMSUZ')
      ? ['bad', 'Doğrulama başarısız: en az bir denemede ağın davranışı beklenenle uyuşmuyor. Kümeyi geri almayı düşünün (SRS FR-39).']
      : n('HATA')
        ? ['warn', 'Doğrulama tamamlanamadı: bazı denemeler yapılamadı (ajan hatası ya da süre doldu). Uyumsuzluk görülmedi; yeniden doğrulayın.']
        : n('UYUMLU')
          ? (n('ATLANDI') ? ['ok', 'Yapılan denemelerde ağın davranışı beklenenle uyuşuyor; bazı değişiklikler denenemedi.'] : ['ok', 'Ağın davranışı beklenenle uyuşuyor.'])
          : ['warn', 'Hiçbir deneme yapılamadı: topolojide uygun host yok ya da beklenti hesaplanamadı. Ağ doğrulanmış sayılmaz.'];
    panel.append(h('p', { class: 'notice ' + cls }, text),
    h('p', { class: 'muted small' }, 'Doğrulama ' + v.run + ' · ' + when(v.at) + ' · ' + Object.entries(v.counts).map(([k, n]) => (VERDICT[k] || [k])[0] + ' ' + n).join(', ')),
    h('table', {}, h('thead', {}, h('tr', {}, ['Değişiklik', 'Deneme', 'Beklenen', 'Gözlenen', 'Sonuç', 'Açıklama'].map((x) => h('th', {}, x)))),
      h('tbody', {}, v.results.map((r) => h('tr', { class: r.verdict === 'UYUMSUZ' || r.verdict === 'HATA' ? 'bad' : '' },
        h('td', { class: 'mono small' }, (r.operation === 'sil' ? 'sil: ' : '') + r.rule),
        h('td', { class: 'mono small' }, r.sourceHost ? r.sourceHost + ' → ' + r.destinationIp + ' ' + r.protocol + (r.port ? '/' + r.port : '') : '—'),
        h('td', {}, EXPECTED[r.expected] || r.expected),
        h('td', {}, r.observed == null ? '—' : r.observed ? 'erişim var' : 'erişim yok'),
        h('td', {}, tag(...(VERDICT[r.verdict] || [r.verdict, '']))),
        h('td', { class: 'small' }, r.detail))))));
  }
  if (expert && v && v.enabled) panel.append(h('div', { class: 'row' }, verifyButton, revertButton));
  else if (expert) panel.append(h('div', { class: 'row' }, revertButton));
  if (expert) panel.append(h('p', { class: 'muted small' }, 'Geri alma kümenin tersini yapan yeni bir küme üretir; o küme de çakışma denetiminden ve onaydan geçer.'));
  panel.append(status);
  return panel;
}

/** Onay sırasında denetleyiciye yapılan çağrılar (SRS FR-41); en eskisi üstte. */
function controllerCallsPanel(page) {
  const calls = page.calls;
  const rows = [...calls].reverse().map((c) => h('tr', { class: c.success ? '' : 'bad' },
    h('td', { class: 'small' }, when(c.at)), h('td', { class: 'mono' }, c.method + ' ' + c.path),
    h('td', { class: 'mono small' }, c.request || '—'),
    h('td', {}, c.httpStatus ? String(c.httpStatus) : 'yanıt yok'), h('td', {}, c.success ? tag('Başarılı', 'ok') : tag('Başarısız', 'bad')),
    h('td', { class: 'small' }, c.durationMillis + ' ms'), h('td', { class: 'small' }, c.detail || '')));
  return h('details', {}, h('summary', {}, 'Denetleyici çağrıları (' + calls.length + ')'),
    h('p', { class: 'muted small' }, 'Bu kümenin onayında Ryu\'ya yapılan yazma çağrıları ve başarısız çağrılar (geri alma dahil). Kural listesi okumaları yalnızca sunucu günlüğündedir.'),
    h('table', {}, h('thead', {}, h('tr', {}, ['Zaman', 'İstek', 'Gövde', 'HTTP', 'Sonuç', 'Süre', 'Açıklama'].map((x) => h('th', {}, x)))),
      h('tbody', {}, rows)),
    page.next ? h('p', { class: 'muted small' }, 'Yalnızca en yeni ' + calls.length + ' çağrı gösteriliyor; hepsi uygulama_kaydi tablosunda.') : null);
}

function changeSetPage(cs, history, calls, verification) {
  const head = h('div', { class: 'panel' },
    h('div', { class: 'row' }, h('h1', {}, 'Değişiklik kümesi #' + cs.id), statusTag(cs.status)),
    h('p', { style: 'font-size:16px' }, '“', cs.intent, '”'),
    h('p', { class: 'muted small' }, cs.submittedBy + ' · ' + when(cs.createdAt) + ' · son değişiklik ' + when(cs.updatedAt) + ' (İstanbul saati)'),
    h('p', { class: 'notice ' + noticeClass(cs) }, cs.detail));
  if (cs.revertOf) head.append(h('p', { class: 'small' }, 'Bu küme, ',
    h('a', { href: '#/kume/' + cs.revertOf }, '#' + cs.revertOf), ' kümesini geri almak için üretildi (SRS FR-39).'));
  if (cs.revisionOf) head.append(h('p', { class: 'small' }, 'Bu küme, uzmanın düzeltme isteğiyle ',
    h('a', { href: '#/kume/' + cs.revisionOf }, '#' + cs.revisionOf), ' kümesinden yeniden çevrildi.'));
  if (cs.revisedAs) head.append(h('p', { class: 'small' }, 'Düzeltilmiş hâli: ',
    h('a', { href: '#/kume/' + cs.revisedAs }, '#' + cs.revisedAs + ' →')));

  const parts = [head];
  if (cs.changes.length) parts.push(impactPanel(cs));
  if (inflight.has(cs.id)) {
    parts.push(h('div', { class: 'panel' }, spinner(inflight.get(cs.id) === 'approve'
      ? 'Bu küme için onay işleniyor: ağ yeniden okunuyor ve kurallar denetleyiciye yazılıyor…' : 'Bu küme için ret işleniyor…')));
  } else if ((cs.canApprove || cs.canReject || cs.canRevise) && has('AG_UZMANI')) {
    parts.push(decisionPanel(cs));
  } else if (cs.canApprove || cs.canReject) {
    parts.push(h('div', { class: 'panel' }, h('p', { class: 'muted small' }, 'Bu küme ağ uzmanının kararını bekliyor.')));
  }

  if (cs.status === 'APPLIED') parts.push(verificationPanel(cs, verification));

  const body = h('div', { class: 'panel' });
  body.append(h('h2', { style: 'margin-top:0' }, 'Kurallar'),
    cs.changes.length ? rulesTable(cs.changes) : h('p', { class: 'empty' }, 'Bu kümede kural yok.'));
  body.append(h('h2', {}, 'Çakışma denetimi'),
    cs.conflicts.length ? conflictList(cs.conflicts)
      : h('p', { class: 'muted' }, cs.changes.length ? 'Çakışma bulunmadı.' : 'Denetim yapılmadı (kural yok).'));
  if (cs.decision) {
    body.append(h('h2', {}, 'Karar'), h('p', {},
      cs.decision.approved ? tag('Onaylandı', 'ok') : cs.status === 'REVISED' ? tag('Düzeltme istendi', 'warn') : tag('Reddedildi', 'bad'), ' ',
      cs.decision.actor, ' · ', when(cs.decision.at), cs.decision.note ? ' · “' + cs.decision.note + '”' : ''));
  }
  if (cs.applyLog.length) body.append(h('h2', {}, 'Uygulama kaydı'), h('ol', { class: 'log mono' }, cs.applyLog.map((l) => h('li', {}, l))));
  if (calls && calls.calls.length) body.append(controllerCallsPanel(calls));
  body.append(h('h2', {}, 'Çeviri'), translationDetails(cs.translation));
  body.append(h('h2', {}, 'Durum geçmişi'), history
    ? h('ul', { class: 'timeline' }, history.map((e) =>
      h('li', {}, statusTag(e.status), ' ', h('span', { class: 'small muted' }, when(e.at) + ' · ' + e.actor), h('div', { class: 'small' }, e.detail))))
    : h('p', { class: 'notice warn' }, 'Durum geçmişi okunamadı; sayfayı yenileyin.'));
  parts.push(body);
  return h('div', {}, h('p', {}, h('a', { href: '#/kuyruk' }, '← Değişiklik kümeleri')), parts);
}

/** Küme onaylanırsa (ya da onaylandıysa) ağda ne değişir; niyetle uyuşmayan kurallar için uyarı. */
function impactPanel(cs) {
  const title = cs.status === 'APPLIED' ? 'Onaylanan değişiklikler'
    : (cs.canApprove || cs.status === 'BLOCKED') ? 'Onaylanırsa ne olur?' : 'Etki özeti';
  const panel = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, title),
    h('p', { class: 'summary' }, h('strong', {}, cs.impact.headline)),
    h('ul', { class: 'impact' }, cs.impact.lines.map((l) => h('li', {}, l))));
  for (const w of cs.impact.warnings) panel.append(h('p', { class: 'notice warn' }, w));
  return panel;
}

function decisionPanel(cs) {
  const note = h('input', { type: 'text', maxlength: 500, id: 'note' });
  const reason = h('textarea', { maxlength: 1000, id: 'reason', style: 'min-height:60px' });
  const status = h('div', {});
  const approve = h('button', { class: 'ok', type: 'button' }, 'Onayla ve ağa uygula');
  const reject = h('button', { class: 'bad', type: 'button' }, 'Reddet');
  const revise = h('button', { type: 'button' }, 'Düzeltme iste');
  const ownIntent = session.separationOfDuties && cs.submittedBy === me().username;
  const WORKING = {
    approve: 'Ağ yeniden okunuyor, çakışma denetimi yineleniyor ve kurallar denetleyiciye yazılıyor…',
    reject: 'Reddediliyor…',
    revise: 'Gerekçe modele veriliyor ve niyet yeniden çevriliyor; yerel modelde 10–60 saniye sürebilir…',
  };

  async function decide(kind) {
    if (kind !== 'approve' && !reason.value.trim()) {
      toast((kind === 'reject' ? 'Ret' : 'Düzeltme') + ' için gerekçe yazın.', true);
      reason.focus();
      return;
    }
    if (inflight.has(cs.id)) return;
    inflight.set(cs.id, kind);
    approve.disabled = reject.disabled = revise.disabled = true;
    status.replaceChildren(spinner(WORKING[kind]));
    let next = null;
    try {
      const body = { note: kind === 'approve' ? note.value : reason.value };
      const updated = await api('/change-sets/' + cs.id + '/' + kind, body);
      if (kind === 'revise') {
        next = updated.id;
        toast('Küme #' + cs.id + ' yeniden çevrildi: #' + updated.id + ' (' + (STATUS[updated.status] || [updated.status])[0] + ')');
      } else {
        toast('Küme #' + cs.id + ': ' + (STATUS[updated.status] || [updated.status])[0]);
      }
    } catch (e) {
      // 409: küme başka biri tarafından karara bağlanmış olabilir; sayfa sunucudaki son hâlle çizilir.
      toast('Küme #' + cs.id + ': ' + e.message, true);
    } finally {
      inflight.delete(cs.id);
      if (next && location.hash === '#/kume/' + cs.id) location.hash = '#/kume/' + next;
      else changeSetChanged(cs.id);
    }
  }
  approve.addEventListener('click', () => decide('approve'));
  reject.addEventListener('click', () => decide('reject'));
  revise.addEventListener('click', () => decide('revise'));

  const panel = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Uzman kararı'));
  if (cs.canApprove && ownIntent) {
    panel.append(h('p', { class: 'notice warn' }, 'Görevler ayrılığı: bu niyeti siz girdiniz; onayı başka bir ağ uzmanı vermeli. ',
      'Reddedebilir ya da düzeltme isteyebilirsiniz.'));
  } else if (cs.canApprove) {
    panel.append(h('p', { class: 'small muted' }, 'Onayda ağ yeniden okunur ve çakışma denetimi yinelenir. Engelleyici bir çakışma çıkarsa ya da ',
      'silinecek kural ağda artık aynı değilse küme uygulanmaz. Denetleyiciye yazarken hata olursa yapılanlar geri alınır.'),
    h('div', { class: 'row', style: 'align-items:flex-end' }, h('label', { class: 'field', for: 'note', style: 'flex:1;min-width:220px;margin:0' },
      h('span', {}, 'Onay notu (isteğe bağlı)'), note), approve));
  } else {
    panel.append(h('p', { class: 'notice bad' }, 'Engelleyici çakışma olduğu için bu küme onaylanamaz; reddedilebilir ya da düzeltme istenebilir.'));
  }
  if (cs.canReject || cs.canRevise) {
    panel.append(h('label', { class: 'field', for: 'reason', style: 'margin-top:12px' },
      h('span', {}, 'Gerekçe (ret ve düzeltme için zorunlu). Düzeltmede gerekçe modele verilir ve niyet yeniden çevrilir.'), reason),
    h('div', { class: 'row' }, cs.canReject ? reject : null, cs.canRevise ? revise : null));
  }
  panel.append(status);
  return panel;
}

function rulesTable(changes) {
  return h('table', {},
    h('thead', {}, h('tr', {}, ['Kural', 'İşlem', 'Öncelik', 'Eylem', 'Kaynak', 'Hedef', 'Protokol', 'Port', 'Gerekçe'].map((t) => h('th', {}, t)))),
    h('tbody', {}, changes.map((r) => h('tr', {},
      h('td', { class: 'mono' }, r.id),
      h('td', {}, r.operation === 'sil' ? tag('sil', 'warn') : tag('ekle', 'accent'),
        r.controllerRuleIds.length ? h('span', { class: 'value mono' }, r.controllerRuleIds.join(', ')) : null),
      h('td', { class: 'num' }, r.priority),
      h('td', {}, actionTag(r.action)),
      h('td', {}, named(r.source)),
      h('td', {}, named(r.destination)),
      h('td', { class: 'mono' }, r.protocol),
      h('td', {}, named(r.port)),
      h('td', { class: 'small' }, r.rationale || '')))));
}

function conflictList(conflicts) {
  const sorted = [...conflicts].sort((a, b) => SEVERITY[b.severity][2] - SEVERITY[a.severity][2]);
  return h('div', {}, sorted.map((c) => h('div', { class: 'conflict ' + c.severity },
    h('div', { class: 'row' }, severityTag(c.severity), h('strong', {}, CONFLICT[c.type] || c.type),
      h('span', { class: 'small muted' }, 'aday ' + c.ruleId + ' · diğer ' + c.otherId)),
    h('div', {}, c.description),
    h('div', { class: 'small muted mono' }, 'Kesişim: ' + c.intersection))));
}

function translationDetails(t) {
  const summary = h('p', { class: 'small muted' },
    t.attempts.length + ' deneme · ' + (t.totalDurationMillis / 1000).toFixed(1) + ' sn · ' + t.totalTokens + ' token'
    + (t.totalCost ? ' · tahmini maliyet ' + t.totalCost.toFixed(4) + ' USD' : ''));
  const attempts = t.attempts.map((a) => h('details', {},
    h('summary', {}, 'Deneme ' + a.number + ': ' + (ATTEMPT[a.status] || a.status) + ' · ' + a.provider + '/' + a.model
      + ' · istem ' + a.promptVersion + ' · ' + (a.durationMillis / 1000).toFixed(1) + ' sn'),
    a.errors.length ? h('ul', { class: 'small' }, a.errors.map((e) => h('li', {}, e))) : null,
    h('pre', { class: 'raw' }, a.rawOutput)));
  return h('div', {}, summary, t.question ? h('p', {}, 'Modelin sorusu: ', h('em', {}, t.question)) : null,
    t.failure ? h('p', { class: 'notice bad' }, t.failure) : null, attempts);
}

// ------------------------------------------------------------------ ağ ekranı (UI-07)

let networkFilter = ''; // "Yenile"den sonra süzgeç kaybolmasın

/** Kuralı ağa koyan değişiklik kümesi; yoksa kural IntentACL dışından konmuştur. */
function originCell(o) {
  if (!o) return h('td', { class: 'muted small' }, 'IntentACL dışından (elle ya da başka araçla)');
  const intent = o.intent.length > 90 ? o.intent.slice(0, 90) + '…' : o.intent;
  return h('td', { class: 'small' },
    h('a', { href: '#/kume/' + o.changeSetId }, 'Küme #' + o.changeSetId), ' ',
    h('span', {}, '“' + intent + '”'),
    h('div', { class: 'muted' }, o.submittedBy + ' girdi · ' + (o.approvedBy ? o.approvedBy + ' onayladı · ' : '') + when(o.appliedAt)));
}

/**
 * Ağdaki bir kuralın LLM'siz kaldırılması (ağ uzmanı): gerekçe yazılır, kural için silme kümesi oluşturulur.
 * Küme normal akıştan geçer (çakışma denetimi, onay); aynı içerikli kuralın bütün anahtarlardaki kopyaları silinir.
 */
function removalCell(r) {
  const cell = h('td', {});
  const start = h('button', { type: 'button', class: 'small bad', title: 'Bu kuralı kaldırmak için değişiklik kümesi oluştur' }, 'Kaldır');
  start.addEventListener('click', () => {
    const reason = h('input', { type: 'text', placeholder: 'gerekçe (zorunlu)', maxlength: 300, 'aria-label': 'Kaldırma gerekçesi' });
    const send = h('button', { type: 'button', class: 'small bad' }, 'Talep oluştur');
    const cancel = h('button', { type: 'button', class: 'small' }, 'Vazgeç');
    const msg = h('div', { class: 'small' });
    cancel.addEventListener('click', () => cell.replaceChildren(start));
    send.addEventListener('click', async () => {
      if (!reason.value.trim()) { msg.replaceChildren(h('span', { class: 'bad' }, 'Gerekçe yazın.')); return; }
      send.disabled = true;
      try {
        const cs = await api('/change-sets/removal', { controllerId: r.controllerId, reason: reason.value.trim() });
        toast('Kaldırma kümesi #' + cs.id + ' oluşturuldu (' + (STATUS[cs.status] || [cs.status])[0] + '); onaylanınca kural ağdan silinir.');
        location.hash = '#/kume/' + cs.id;
      } catch (e) {
        send.disabled = false;
        msg.replaceChildren(h('span', { class: 'bad' }, e.message));
      }
    });
    cell.replaceChildren(reason, ' ', send, ' ', cancel, msg);
    reason.focus();
  });
  cell.append(start);
  return cell;
}

async function showNetwork() {
  const [rules, inventory, flows] = await Promise.all([
    api('/network/rules').catch((e) => e), api('/network/inventory'), api('/network/protected-flows')]);

  const page = h('div', {});
  const rulesPanel = h('div', { class: 'panel' }, h('h1', {}, 'Ağdaki kurallar'));
  if (rules instanceof Error) {
    rulesPanel.append(h('p', { class: 'notice bad' }, 'Denetleyiciden okunamadı: ' + rules.message));
  } else {
    const sorted = [...rules].sort((a, b) => b.priority - a.priority || a.switchId.localeCompare(b.switchId));
    const expert = has('AG_UZMANI');
    const filter = h('input', { type: 'text', id: 'rule-filter', placeholder: 'ad, adres, eylem, protokol, niyet, küme…' });
    filter.value = networkFilter;
    const tbody = h('tbody', {});
    const fill = () => {
      networkFilter = filter.value;
      const q = filter.value.trim().toLowerCase();
      const shown = sorted.filter((r) => !q || [r.action, r.protocol, r.source.name, r.source.value, r.destination.name,
        r.destination.value, r.port.name, r.port.value, r.controllerId,
        r.origin ? '#' + r.origin.changeSetId + ' ' + r.origin.intent + ' ' + r.origin.submittedBy + ' ' + (r.origin.approvedBy || '')
          : 'dışından elle'].join(' ').toLowerCase().includes(q));
      tbody.replaceChildren(...shown.map((r) => h('tr', {},
        h('td', { class: 'mono small' }, r.controllerId),
        h('td', { class: 'num' }, r.priority),
        h('td', {}, actionTag(r.action)),
        h('td', {}, named(r.source)),
        h('td', {}, named(r.destination)),
        h('td', { class: 'mono' }, r.protocol),
        h('td', {}, named(r.port)),
        originCell(r.origin),
        expert ? removalCell(r) : null)));
      if (!shown.length) tbody.append(h('tr', {}, h('td', { colspan: expert ? 9 : 8, class: 'empty' }, sorted.length ? 'Eşleşen kural yok.'
        : 'Denetleyici kullanıcı kuralı döndürmedi. (Varsayılan politika, öncelik 1, bu listede hiç gösterilmez.)')));
    };
    filter.addEventListener('input', fill);
    fill();
    const switches = new Set(sorted.map((r) => r.switchId)).size;
    const fromIntents = sorted.filter((r) => r.origin).length;
    const denies = sorted.filter((r) => r.action === 'ret').length;
    const refresh = h('button', { type: 'button', class: 'small' }, 'Yenile');
    refresh.addEventListener('click', route);
    rulesPanel.append(
      h('p', { class: 'summary' }, h('strong', {}, sorted.length + ' kural'), ' · ' + switches + ' anahtar · '
        + denies + ' ret, ' + (sorted.length - denies) + ' izin · ' + fromIntents + ' tanesi IntentACL değişiklik kümelerinden'
        + (sorted.length > fromIntents ? ', ' + (sorted.length - fromIntents) + ' tanesi dışarıdan' : '')),
      h('p', { class: 'muted small' }, 'Denetleyiciden ' + DATE.format(new Date()) + ' anında okundu. ', refresh,
        h('br', {}), 'Büyük öncelik önce uygulanır; varsayılan politika gösterilmez. “Geldiği niyet”, kuralı ağa koyan değişiklik kümesidir.'),
      h('label', { class: 'field', for: 'rule-filter' }, h('span', {}, 'Süz'), filter),
      h('table', {}, h('thead', {}, h('tr', {}, ['Denetleyici kimliği', 'Öncelik', 'Eylem', 'Kaynak', 'Hedef', 'Protokol', 'Port', 'Geldiği niyet'].concat(expert ? ['Kaldır'] : []).map((t) => h('th', {}, t)))), tbody));
  }

  const invPanel = h('div', { class: 'panel' }, h('div', { class: 'row' }, h('h2', { style: 'margin:0' }, 'Envanter'),
    has('YONETICI') ? h('button', { type: 'button', class: 'small', onclick: () => { location.hash = '#/envanter'; } }, 'Envanteri düzenle') : null),
    h('table', {}, h('thead', {}, h('tr', {}, ['Ad', 'Tür', 'Değer', 'Açıklama'].map((t) => h('th', {}, t)))),
      h('tbody', {}, inventory.map((o) => h('tr', {}, h('td', {}, o.name), h('td', {}, o.type), h('td', { class: 'mono' }, o.value), h('td', { class: 'small' }, o.description || ''))))));
  const flowPanel = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Korunan akışlar'),
    h('p', { class: 'muted small' }, 'Bu trafiği kesen bir değişiklik her zaman engellenir.'),
    flows.length ? h('table', {}, h('thead', {}, h('tr', {}, ['Ad', 'Kaynak', 'Hedef', 'Protokol', 'Port'].map((t) => h('th', {}, t)))),
      h('tbody', {}, flows.map((f) => h('tr', {}, h('td', {}, f.name), h('td', { class: 'mono' }, f.source), h('td', { class: 'mono' }, f.destination), h('td', { class: 'mono' }, f.protocol), h('td', { class: 'mono' }, f.port)))))
      : h('p', { class: 'empty' }, 'Korunan akış tanımlı değil.'));
  page.append(rulesPanel, invPanel, flowPanel);
  return page;
}

// ------------------------------------------------------------------ envanter düzenleme (YB-05, UI-08)

const INVENTORY_TYPES = { host: 'Host (tek adres)', alt_ag: 'Alt ağ', hizmet: 'Hizmet (protokol/port)' };
const INVENTORY_HINT = { host: '10.0.1.10', alt_ag: '10.0.3.0/24', hizmet: 'tcp/443' };

async function showInventoryEditor() {
  if (!has('YONETICI')) return h('p', { class: 'notice' }, 'Envanteri yalnızca Yönetici düzenleyebilir. Envanter “Ağ” sekmesinde görünür.');
  const state = await api('/network/inventory/state');
  const tbody = h('tbody', {});
  const status = h('div', {});
  const dirtyNote = h('span', { class: 'small', hidden: true }, tag('Kaydedilmemiş değişiklik var', 'warn'));
  const markDirty = () => { dirtyNote.hidden = false; status.replaceChildren(); };

  function addRow(o) {
    const name = h('input', { type: 'text', value: o.name, maxlength: 40, autocomplete: 'off', class: 'mono', 'aria-label': 'Ad' });
    const type = h('select', { 'aria-label': 'Tür' }, Object.entries(INVENTORY_TYPES).map(([v, l]) => h('option', { value: v }, l)));
    type.value = o.type;
    const value = h('input', { type: 'text', value: o.value, maxlength: 64, autocomplete: 'off', class: 'mono', 'aria-label': 'Değer',
      placeholder: INVENTORY_HINT[o.type] });
    const desc = h('input', { type: 'text', value: o.description || '', maxlength: 200, 'aria-label': 'Açıklama' });
    const remove = h('button', { type: 'button', class: 'small bad', title: 'Satırı sil' }, 'Sil');
    const row = h('tr', {}, h('td', {}, name), h('td', {}, type), h('td', {}, value), h('td', {}, desc), h('td', {}, remove));
    row.read = () => ({ name: name.value, type: type.value, value: value.value, description: desc.value });
    type.addEventListener('change', () => { value.placeholder = INVENTORY_HINT[type.value]; });
    remove.addEventListener('click', () => { row.remove(); markDirty(); });
    row.addEventListener('input', markDirty);
    tbody.append(row);
    return name;
  }
  state.objects.forEach(addRow);

  const add = h('button', { type: 'button' }, 'Satır ekle');
  add.addEventListener('click', () => { addRow({ name: '', type: 'host', value: '', description: '' }).focus(); markDirty(); });
  const save = h('button', { type: 'submit', class: 'primary' }, 'Değişiklikleri kaydet');
  async function submit(ev) {
    ev.preventDefault();
    const form = ev.currentTarget;
    form.inert = true; // istek sürerken yapılan düzenlemeler kaybolmasın
    status.replaceChildren(spinner('Kaydediliyor: korunan akışlar ağdaki kurallarla denetleniyor…'));
    try {
      const objects = [...tbody.children].map((r) => r.read());
      const saved = await api('/network/inventory', { baseVersion: state.version, objects }, 'PUT');
      toast('Envanter kaydedildi: sürüm #' + saved.version + ' (' + saved.summary + ')');
      if (location.hash === '#/envanter') route();
    } catch (e) {
      const reload = h('button', { type: 'button', class: 'small' }, 'Güncel envanteri yükle');
      reload.addEventListener('click', () => route());
      status.replaceChildren(h('p', { class: 'notice bad' }, e.message, e.status === 409 ? h('span', {}, ' ', reload) : null));
    } finally {
      form.inert = false;
    }
  }

  const source = state.version === 0
    ? 'Envanter dosyadan okundu (' + state.summary + '); henüz arayüzden değiştirilmedi.'
    : 'Sürüm #' + state.version + ' · ' + state.actor + ' · ' + when(state.at) + ' · ' + state.summary;
  return h('div', {}, h('p', {}, h('a', { href: '#/ag' }, '← Ağ')),
    h('form', { class: 'panel', onsubmit: submit },
      h('div', { class: 'row' }, h('h1', {}, 'Envanteri düzenle'), dirtyNote),
      h('p', { class: 'muted small' }, source),
      h('p', { class: 'small' }, 'Model kuralları bu adlarla yazar; adlar arka uçta adreslere çevrilir. ',
        'Ad küçük harfle başlar; küçük harf, rakam ve _ içerebilir. Her kayıt yeni bir sürüm olarak saklanır. ',
        'Var olan kümeler ve ağdaki kurallar değişmez: yeni envanter sonraki çevirilerde ve çakışma denetimlerinde kullanılır. ',
        'Korunan akışların kullandığı adlar silinemez.'),
      h('table', { class: 'edit' }, h('thead', {}, h('tr', {}, ['Ad', 'Tür', 'Değer', 'Açıklama', ''].map((t) => h('th', {}, t)))), tbody),
      h('div', { class: 'row', style: 'margin-top:12px' }, add, save),
      status));
}

// ------------------------------------------------------------------ ayarlar (UI-10, SRS FR-08)

const kv = (rows) => h('table', { class: 'kv' }, h('tbody', {}, rows.map(([k, v]) => h('tr', {}, h('th', {}, k), h('td', {}, v)))));

async function showSettings() {
  const s = await api('/settings');
  const llm = s.llm;
  const source = llm.version === 0 ? 'application.properties dosyasından; henüz arayüzden değiştirilmedi'
    : 'Sürüm #' + llm.version + ' · ' + llm.actor + ' · ' + when(llm.at);
  const llmPanel = h('div', { class: 'panel' }, h('h1', {}, 'Ayarlar'), h('h2', {}, 'Dil modeli (LLM)'),
    kv([['Sağlayıcı', llm.provider], ['Adres', h('span', { class: 'mono' }, llm.baseUrl)], ['Model', h('span', { class: 'mono' }, llm.model)],
      ['Sıcaklık', String(llm.temperature)], ['Yeniden deneme', llm.maxRetries + ' (şema hatasında)'],
      ['Zaman aşımı', llm.timeoutSeconds + ' sn'], ['İstem sürümü', llm.promptVersion], ['Kaynak', source]]));

  if (has('YONETICI')) {
    const model = h('input', { type: 'text', id: 'set-model', value: llm.model, maxlength: 100, autocomplete: 'off', class: 'mono', list: 'model-list' });
    const list = h('datalist', { id: 'model-list' });
    const temp = h('input', { type: 'number', id: 'set-temp', value: String(llm.temperature), min: 0, max: 2, step: 'any' });
    const retries = h('input', { type: 'number', id: 'set-retries', value: String(llm.maxRetries), min: 0, max: 5, step: 1 });
    const timeout = h('input', { type: 'number', id: 'set-timeout', value: String(llm.timeoutSeconds), min: 1, max: 600, step: 1 });
    const status = h('div', {});
    const fetchModels = h('button', { type: 'button' }, 'Sağlayıcıdaki modelleri getir');
    fetchModels.addEventListener('click', async () => {
      fetchModels.disabled = true;
      try {
        const m = await api('/settings/llm/models');
        list.replaceChildren(...m.models.map((x) => h('option', { value: x })));
        status.replaceChildren(h('p', { class: 'notice' }, m.models.length
          ? 'Sağlayıcıda ' + m.models.length + ' model var: ' + m.models.join(', ') + '. Model kutusunda listeden seçebilirsiniz.'
          : 'Sağlayıcıda kurulu model yok.'));
      } catch (e) {
        status.replaceChildren(h('p', { class: 'notice bad' }, e.message));
      } finally {
        fetchModels.disabled = false;
      }
    });
    async function save(ev) {
      ev.preventDefault();
      const form = ev.currentTarget;
      form.inert = true;
      try {
        const saved = await api('/settings/llm', { baseVersion: llm.version, model: model.value,
          temperature: Number(temp.value), maxRetries: Number(retries.value), timeoutSeconds: Number(timeout.value) }, 'PUT');
        toast('Model ayarları kaydedildi: sürüm #' + saved.version);
        if (location.hash === '#/ayarlar') route();
      } catch (e) {
        status.replaceChildren(h('p', { class: 'notice bad' }, e.message));
      } finally {
        form.inert = false;
      }
    }
    llmPanel.append(h('form', { onsubmit: save, style: 'margin-top:12px' }, h('h2', {}, 'Model ayarlarını değiştir'),
      h('p', { class: 'muted small' }, 'Yeni ayar hemen sonraki çevirilerde kullanılır; süren bir çeviri eski ayarla biter. ',
        'Her kayıt yeni bir sürüm olarak saklanır ve denetim kaydına geçer. Sağlayıcı ve adres application.properties dosyasından gelir ',
        '(API anahtarı o adrese gönderildiği için arayüzden değiştirilemez); değiştirmek için uygulamayı yeniden başlatın.'),
      h('div', { class: 'row', style: 'align-items:flex-end' },
        h('label', { class: 'field', for: 'set-model', style: 'margin:0;flex:2' }, h('span', {}, 'Model'), model, list),
        h('label', { class: 'field', for: 'set-temp', style: 'margin:0' }, h('span', {}, 'Sıcaklık (0–2)'), temp),
        h('label', { class: 'field', for: 'set-retries', style: 'margin:0' }, h('span', {}, 'Yeniden deneme (0–5)'), retries),
        h('label', { class: 'field', for: 'set-timeout', style: 'margin:0' }, h('span', {}, 'Zaman aşımı (sn)'), timeout)),
      h('div', { class: 'row', style: 'margin-top:12px' }, fetchModels, h('button', { type: 'submit', class: 'primary' }, 'Kaydet')),
      status));
  }

  const other = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Denetleyici ve kurallar'),
    kv([['Ryu adresi', h('span', { class: 'mono' }, s.ryu.baseUrl)], ['Anahtar', s.ryu.switchId === 'all' ? 'bütün anahtarlar' : s.ryu.switchId],
      ['Zaman aşımı', s.ryu.timeoutSeconds + ' sn'],
      ['Görevler ayrılığı', s.separationOfDuties ? tag('Açık', 'ok') : tag('Kapalı', 'warn')]]),
    h('p', { class: 'muted small' }, 'Bu ayarlar application.properties dosyasından gelir ve yalnızca gösterilir. ',
      'Görevler ayrılığı açıkken kimse kendi girdiği niyetten oluşan kümeyi onaylayamaz.'));
  return h('div', {}, llmPanel, other);
}

// ------------------------------------------------------------------ deneyler (UI-11, SRS FR-42…47)

const RUN_STATUS = { CALISIYOR: ['Çalışıyor', 'warn'], TAMAMLANDI: ['Tamamlandı', 'ok'], DURDURULDU: ['Durduruldu', ''], HATA: ['Hata', 'bad'] };
const runTag = (r) => tag(...(RUN_STATUS[r.status] || [r.status, '']));
const pct = (x) => '%' + x.toFixed(1).replace('.', ',');

async function showExperiments() {
  if (!has('YONETICI')) return h('div', { class: 'notice' }, 'Deneyleri yalnızca Yönetici görebilir.');
  const [o, s] = await Promise.all([api('/experiments'), api('/settings')]);
  const panel = h('div', { class: 'panel' }, h('h1', {}, 'Çeviri deneyleri'),
    h('p', { class: 'muted small' }, 'Test kümesindeki niyet cümleleri seçilen modele verilir ve her sonuç beklenen çıktıyla karşılaştırılır. ',
      'Deney arka planda çalışır; ağa kural yazmaz. Bu sırada canlı çeviriler aynı model sunucusunu kullandığı için yavaşlar.'));
  if (o.datasetError) {
    panel.append(h('p', { class: 'notice bad' }, o.datasetError));
  } else {
    const model = h('input', { type: 'text', id: 'exp-model', value: s.llm.model, maxlength: 100, autocomplete: 'off', class: 'mono', list: 'exp-models' });
    const models = h('datalist', { id: 'exp-models' });
    api('/settings/llm/models').then((m) => models.replaceChildren(...m.models.map((x) => h('option', { value: x })))).catch(() => {});
    const limit = h('input', { type: 'number', id: 'exp-limit', value: String(o.dataset.cases), min: 1, max: o.dataset.cases, step: 1 });
    const status = h('div', {});
    async function start(ev) {
      ev.preventDefault();
      const form = ev.currentTarget;
      form.inert = true;
      try {
        const run = await api('/experiments', { model: model.value, limit: Number(limit.value) });
        location.hash = '#/deney/' + run.id;
      } catch (e) {
        status.replaceChildren(h('p', { class: 'notice bad' }, e.message));
      } finally {
        form.inert = false;
      }
    }
    panel.append(h('form', { onsubmit: start }, h('h2', {}, 'Yeni deney'),
      h('p', { class: 'small' }, 'Test kümesi: ' + o.dataset.cases + ' vaka, ' + o.dataset.intents + ' niyet cümlesi. Sağlayıcı: ' + s.llm.provider +
        ', sıcaklık ' + s.llm.temperature + ', yeniden deneme ' + s.llm.maxRetries + ' (Ayarlar sekmesinden). Yerel modelde bütün küme 1–2 saat sürebilir.'),
      h('div', { class: 'row', style: 'align-items:flex-end' },
        h('label', { class: 'field', for: 'exp-model', style: 'margin:0;flex:2' }, h('span', {}, 'Model'), model, models),
        h('label', { class: 'field', for: 'exp-limit', style: 'margin:0' }, h('span', {}, 'Vaka sayısı (1–' + o.dataset.cases + ')'), limit),
        h('button', { type: 'submit', class: 'primary' }, 'Deneyi başlat')),
      h('p', { class: 'muted small' }, 'Vaka sayısı küçültülürse her kalıptan eşit pay alınır; her vakada iki cümle vardır.'),
      status));
  }
  const list = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Son deneyler'));
  if (!o.runs.length) {
    list.append(h('p', { class: 'muted' }, 'Henüz deney yok. Uygulama yeniden başlatılınca liste boşalır; raporlar data/deneyler klasöründe kalır.'));
  } else {
    list.append(h('table', {}, h('thead', {}, h('tr', {}, ['#', 'Model', 'Başlatan', 'Başladı', 'Durum', 'İlerleme', 'Doğruluk'].map((x) => h('th', {}, x)))),
      h('tbody', {}, o.runs.map((r) => h('tr', {},
        h('td', {}, h('a', { href: '#/deney/' + r.id }, '#' + r.id)), h('td', { class: 'mono' }, r.model), h('td', {}, r.actor),
        h('td', {}, when(r.startedAt)), h('td', {}, runTag(r)), h('td', {}, r.done + ' / ' + r.total),
        h('td', {}, r.done ? pct(r.accuracy) : '—'))))));
  }
  return h('div', {}, panel, list);
}

async function showExperiment(id) {
  if (!has('YONETICI')) return h('div', { class: 'notice' }, 'Deneyleri yalnızca Yönetici görebilir.');
  // Yenileme yalnızca bu çizim hâlâ ekrandaysa yapılır: başka bir sayfaya geçildiyse oradaki form bozulmasın
  const token = renderToken;
  const r = await api('/experiments/' + id);
  if (r.status === 'CALISIYOR') {
    setTimeout(() => { if (renderToken === token) route(); }, 4000);
  }
  const progress = r.total ? Math.round(100 * r.done / r.total) : 0;
  const head = h('div', { class: 'panel' }, h('p', { class: 'small' }, h('a', { href: '#/deneyler' }, '← Deneyler')),
    h('h1', {}, 'Deney #' + r.id + ' ', runTag(r)),
    kv([['Model', h('span', { class: 'mono' }, r.provider + ' / ' + r.model)], ['Başlatan', r.actor], ['Başladı', when(r.startedAt)],
      ['Bitti', when(r.finishedAt)], ['Küme', r.cases + ' vaka, ' + r.total + ' cümle'],
      ['İlerleme', h('span', {}, h('progress', { max: r.total, value: r.done }), ' ' + r.done + ' / ' + r.total + ' (%' + progress + ')')],
      ['Doğruluk', r.done ? h('strong', {}, pct(r.accuracy) + ' (' + r.correct + ' / ' + r.done + ')') : '—'],
      ['Sağlayıcı hatası', String(r.providerErrors)], ['Ortanca gecikme', r.medianLatencyMs + ' ms'], ['Toplam token', String(r.totalTokens)],
      ['Rapor', r.reportFolder ? h('span', { class: 'mono' }, 'data/deneyler/' + r.reportFolder) : '—']]));
  if (r.error) head.append(h('p', { class: 'notice bad' }, r.error));
  if (r.reportError) head.append(h('p', { class: 'notice bad' }, r.reportError));
  const actions = h('div', { class: 'row', style: 'margin-top:12px' });
  if (r.done) actions.append(h('a', { class: 'button', href: '/api/experiments/' + r.id + '/csv', download: '' }, 'CSV indir'));
  if (r.status === 'CALISIYOR') {
    const stop = h('button', { type: 'button', class: 'bad' }, r.cancelRequested ? 'Durduruluyor…' : 'Durdur');
    stop.disabled = r.cancelRequested;
    stop.addEventListener('click', async () => {
      stop.disabled = true;
      try {
        await api('/experiments/' + r.id + '/cancel', {});
        toast('Deney o anki cümle bitince duracak.');
        route();
      } catch (e) {
        toast(e.message, true);
        stop.disabled = false;
      }
    });
    actions.append(stop, h('span', { class: 'muted small' }, 'Sayfa 4 saniyede bir yenilenir.'));
  }
  head.append(actions);
  const parts = [head];
  if (r.done) {
    parts.push(h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Kalıba göre doğruluk'),
      h('table', {}, h('thead', {}, h('tr', {}, ['Kalıp', 'Doğru', 'Toplam', 'Oran'].map((x) => h('th', {}, x)))),
        h('tbody', {}, r.patterns.map((p) => h('tr', {}, h('td', {}, p.pattern), h('td', {}, String(p.correct)), h('td', {}, String(p.total)),
          h('td', {}, pct(100 * p.correct / p.total)))))),
      h('h2', {}, 'Sonuç türleri'),
      kv(Object.entries(r.outcomes).map(([k, v]) => [k, v + ' (' + pct(100 * v / r.done) + ')']))));
    const wrong = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Yanlış sonuçlar (' + (r.done - r.correct) + ')'));
    if (!r.wrong.length) wrong.append(h('p', { class: 'muted' }, 'Yok.'));
    else {
      wrong.append(h('table', {}, h('thead', {}, h('tr', {}, ['Cümle', 'Kalıp', 'Sonuç', 'Niyet', 'Açıklama'].map((x) => h('th', {}, x)))),
        h('tbody', {}, r.wrong.map((w) => h('tr', {}, h('td', { class: 'mono' }, w.intentId), h('td', {}, w.pattern), h('td', {}, w.outcome),
          h('td', {}, w.intent), h('td', { class: 'small' }, w.detail))))));
      if (r.done - r.correct > r.wrong.length) wrong.append(h('p', { class: 'muted small' }, 'İlk ' + r.wrong.length + ' tanesi gösteriliyor; hepsi CSV dosyasında.'));
    }
    parts.push(wrong);
  }
  return h('div', {}, ...parts);
}

// ------------------------------------------------------------------ kullanıcılar (YB-03, SRS FR-49)

function roleBoxes(prefix, selected) {
  return Object.entries(ROLES).map(([key, label]) => {
    const box = h('input', { type: 'checkbox', id: prefix + key, value: key });
    box.checked = selected.includes(key);
    return h('label', { class: 'check', for: prefix + key }, box, ' ' + label);
  });
}

const checkedRoles = (container) => [...container.querySelectorAll('input[type=checkbox]:checked')].map((b) => b.value);

async function showUsers() {
  if (!has('YONETICI')) return h('p', { class: 'notice' }, 'Bu ekran yalnızca Yönetici rolü içindir.');
  const users = await api('/users');
  const rows = users.map((u) => {
    const roles = h('span', { class: 'roles' }, roleBoxes('r-' + u.username + '-', u.roles));
    const saveRoles = h('button', { type: 'button', class: 'small' }, 'Rolleri kaydet');
    const toggle = h('button', { type: 'button', class: 'small ' + (u.enabled ? 'bad' : 'ok') }, u.enabled ? 'Devre dışı bırak' : 'Etkinleştir');
    const pass = h('input', { type: 'password', class: 'small', placeholder: 'yeni parola', autocomplete: 'new-password',
      'aria-label': u.username + ' için yeni parola' });
    const setPass = h('button', { type: 'button', class: 'small' }, 'Parolayı belirle');
    const act = (fn, done) => async () => {
      try {
        await fn();
        toast(done);
        if (u.username === me().username && !(await refreshSession())) return;
        route();
      } catch (e) {
        toast(e.message, true);
      }
    };
    saveRoles.addEventListener('click', act(() => api('/users/' + encodeURIComponent(u.username) + '/roles', { roles: checkedRoles(roles) }, 'PUT'),
      u.username + ': roller kaydedildi'));
    toggle.addEventListener('click', act(() => api('/users/' + encodeURIComponent(u.username) + '/enabled', { enabled: !u.enabled }, 'PUT'),
      u.username + (u.enabled ? ' devre dışı bırakıldı' : ' etkinleştirildi')));
    setPass.addEventListener('click', act(() => api('/users/' + encodeURIComponent(u.username) + '/password', { newPassword: pass.value }, 'PUT'),
      u.username + ': parola belirlendi'));
    return h('tr', {},
      h('td', {}, u.username, u.username === me().username ? h('span', { class: 'muted small' }, ' (siz)') : null),
      h('td', {}, roles, ' ', saveRoles),
      h('td', {}, u.enabled ? tag('Etkin', 'ok') : tag('Devre dışı', 'bad'), ' ', toggle),
      h('td', {}, pass, ' ', setPass),
      h('td', { class: 'small' }, when(u.createdAt)));
  });

  const name = h('input', { type: 'text', id: 'new-name', autocomplete: 'off', maxlength: 32 });
  const pass = h('input', { type: 'password', id: 'new-pass', autocomplete: 'new-password' });
  const roles = h('span', { class: 'roles' }, roleBoxes('n-', ['TALEP_EDEN']));
  async function create(ev) {
    ev.preventDefault();
    try {
      const u = await api('/users', { username: name.value, password: pass.value, roles: checkedRoles(roles) });
      toast('Kullanıcı oluşturuldu: ' + u.username);
      route();
    } catch (e) {
      toast(e.message, true);
    }
  }
  const backup = h('button', { type: 'button' }, 'Veritabanını yedekle');
  backup.addEventListener('click', async () => {
    backup.disabled = true;
    try {
      const b = await api('/admin/backup', undefined, 'POST');
      toast('Yedek alındı: ' + b.file + ' (' + Math.round(b.bytes / 1024) + ' KB)');
    } catch (e) {
      toast(e.message, true);
    } finally {
      backup.disabled = false;
    }
  });

  return h('div', {},
    h('div', { class: 'panel' }, h('h1', {}, 'Kullanıcılar'),
      h('p', { class: 'muted small' }, 'Kullanıcılar silinmez, devre dışı bırakılır. Etkin en az bir yönetici kalmalıdır. ',
        'Değişiklikler açık oturumlarda hemen geçerli olur.'),
      h('table', {}, h('thead', {}, h('tr', {}, ['Kullanıcı', 'Roller', 'Durum', 'Parola', 'Oluşturulma'].map((t) => h('th', {}, t)))),
        h('tbody', {}, rows))),
    h('form', { class: 'panel', onsubmit: create }, h('h2', { style: 'margin-top:0' }, 'Yeni kullanıcı'),
      h('div', { class: 'row', style: 'align-items:flex-end' },
        h('label', { class: 'field', for: 'new-name', style: 'margin:0' }, h('span', {}, 'Kullanıcı adı (küçük harf, 3–32)'), name),
        h('label', { class: 'field', for: 'new-pass', style: 'margin:0' }, h('span', {}, 'Parola (en az 8 karakter)'), pass)),
      h('p', {}, roles), h('button', { class: 'primary', type: 'submit' }, 'Oluştur')),
    h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Yedek'),
      h('p', { class: 'muted small' }, 'Uygulama çalışırken tutarlı bir kopya sunucudaki yedek klasörüne yazılır (SRS DB-06).'), backup));
}

// ------------------------------------------------------------------ denetim kaydı (YB-15, UI-09)

const AUDIT_ALERT = new Set(['OTURUM_ACILAMADI', 'YETKISIZ_ISTEK']);
const AUDIT_WARN = new Set(['KULLANICI_DEVRE_DISI', 'ROLLER_DEGISTI', 'PAROLA_BELIRLENDI', 'KUME_REDDEDILDI']);
let auditFilter = { type: '', actor: '' }; // "Yenile"den sonra süzgeç kaybolmasın

/** Hedef bir değişiklik kümesiyse bağlantı olur ("küme #3" ya da "küme #3 → #4"). */
function auditTarget(target) {
  const cell = h('td', { class: 'small' });
  if (!target.startsWith('küme ')) {
    cell.append(target);
    return cell;
  }
  let rest = target;
  for (let m = rest.match(/#(\d+)/); m; m = rest.match(/#(\d+)/)) {
    cell.append(rest.slice(0, m.index), h('a', { href: '#/kume/' + m[1] }, '#' + m[1]));
    rest = rest.slice(m.index + m[0].length);
  }
  cell.append(rest);
  return cell;
}

async function showAudit() {
  if (!has('YONETICI')) return h('p', { class: 'notice' }, 'Bu ekran yalnızca Yönetici rolü içindir.');
  const types = await api('/audit/types');
  const typeSel = h('select', { id: 'audit-type' }, h('option', { value: '' }, 'Hepsi'),
    ...types.map((t) => h('option', { value: t.name }, t.label)));
  typeSel.value = auditFilter.type;
  const actor = h('input', { type: 'text', id: 'audit-actor', placeholder: 'kullanıcı adı (tam)', autocomplete: 'off' });
  actor.value = auditFilter.actor;
  const tbody = h('tbody', {});
  const more = h('button', { type: 'button', class: 'small' }, 'Daha eski kayıtlar');
  const summary = h('p', { class: 'muted small' });
  let next = null;
  let shown = 0;
  let token = 0;

  const row = (e) => h('tr', {},
    h('td', { class: 'small nowrap' }, when(e.at)),
    h('td', {}, e.actor),
    h('td', {}, tag(e.typeLabel, AUDIT_ALERT.has(e.type) ? 'bad' : AUDIT_WARN.has(e.type) ? 'warn' : '')),
    auditTarget(e.target),
    h('td', { class: 'small' }, e.detail),
    h('td', { class: 'mono small' }, e.address));

  // Sayfalama yalnızca "Süz" ile uygulanmış süzgeci kullanır: kutular değişip "Süz"e basılmadan
  // "Daha eski kayıtlar" istenirse eski süzgeçle devam edilir, sonuçlar karışmaz.
  async function load(append) {
    const t = ++token;
    const q = new URLSearchParams();
    if (auditFilter.type) q.set('type', auditFilter.type);
    if (auditFilter.actor.trim()) q.set('actor', auditFilter.actor.trim().toLowerCase());
    if (append && next) q.set('before', next);
    more.disabled = true;
    try {
      const page = await api('/audit?' + q.toString());
      if (t !== token) return;
      if (!append) {
        tbody.replaceChildren();
        shown = 0;
      }
      tbody.append(...page.events.map(row));
      shown += page.events.length;
      next = page.next;
      more.hidden = next === null;
      if (!shown) tbody.append(h('tr', {}, h('td', { colspan: 6, class: 'empty' }, 'Kayıt yok.')));
      summary.textContent = shown + ' kayıt gösteriliyor' + (next === null ? '' : ' (daha eskileri var)')
        + ' · ' + DATE.format(new Date()) + ' anında okundu.';
    } catch (e) {
      if (t === token) toast(e.message, true);
    } finally {
      more.disabled = false;
    }
  }
  function apply(ev) {
    ev.preventDefault();
    auditFilter = { type: typeSel.value, actor: actor.value };
    next = null;
    load(false);
  }
  more.addEventListener('click', () => load(true));
  await load(false);

  return h('div', { class: 'panel' }, h('h1', {}, 'Denetim kaydı'),
    h('p', { class: 'muted small' }, 'Kim, ne zaman, nereden, ne yaptı. Kayıtlar değiştirilemez ve silinemez. ',
      'Başarısız oturum açma denemelerinde “yapan”, denenen kullanıcı adıdır; parola hiçbir zaman kaydedilmez.'),
    h('form', { class: 'row', onsubmit: apply, style: 'align-items:flex-end; margin-bottom:8px' },
      h('label', { class: 'field', for: 'audit-type', style: 'margin:0' }, h('span', {}, 'Olay'), typeSel),
      h('label', { class: 'field', for: 'audit-actor', style: 'margin:0' }, h('span', {}, 'Yapan'), actor),
      h('button', { class: 'primary', type: 'submit' }, 'Süz')),
    summary,
    h('table', {}, h('thead', {}, h('tr', {}, ['Zaman', 'Yapan', 'Olay', 'Hedef', 'Ayrıntı', 'Adres'].map((t) => h('th', {}, t)))), tbody),
    h('p', {}, more));
}

function showPassword() {
  const current = h('input', { type: 'password', id: 'pw-current', autocomplete: 'current-password' });
  const next = h('input', { type: 'password', id: 'pw-new', autocomplete: 'new-password' });
  const again = h('input', { type: 'password', id: 'pw-again', autocomplete: 'new-password' });
  async function change(ev) {
    ev.preventDefault();
    if (next.value !== again.value) {
      toast('Yeni parolalar aynı değil.', true);
      return;
    }
    try {
      await api('/auth/password', { currentPassword: current.value, newPassword: next.value });
      toast('Parolanız değiştirildi.');
      current.value = next.value = again.value = '';
    } catch (e) {
      toast(e.message, true);
    }
  }
  return h('form', { class: 'panel login', onsubmit: change }, h('h1', {}, 'Parolamı değiştir'),
    h('label', { class: 'field', for: 'pw-current' }, h('span', {}, 'Mevcut parola'), current),
    h('label', { class: 'field', for: 'pw-new' }, h('span', {}, 'Yeni parola (en az 8 karakter)'), next),
    h('label', { class: 'field', for: 'pw-again' }, h('span', {}, 'Yeni parola (yeniden)'), again),
    h('button', { class: 'primary', type: 'submit' }, 'Değiştir'));
}

// ------------------------------------------------------------------ başlangıç

(async function start() {
  document.getElementById('logout').addEventListener('click', logout);
  window.addEventListener('hashchange', () => { if (me()) route(); });
  try {
    session = await api('/auth/session');
  } catch (e) {
    view().replaceChildren(h('div', { class: 'notice bad' }, e.message));
    return;
  }
  renderHeader();
  if (me()) route();
  else signedOut();
}());

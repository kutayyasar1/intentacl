/*
 * IntentACL arayüzü (YB-01): niyet girişi, değişiklik kümeleri (onay kuyruğu) ve ağ ekranları.
 * Arka ucun REST API'sini (YB-02) kullanır; ayrı bir derleme adımı ya da dış kütüphane yoktur.
 *
 * Güvenlik: sunucudan gelen hiçbir metin (niyet, model çıktısı, açıklamalar) HTML olarak
 * yorumlanmaz. Bütün öğeler h() ile kurulur; metinler metin düğümü olarak eklenir.
 */
'use strict';

const TZ = 'Europe/Istanbul'; // SRS DB-03: saklama UTC, gösterim yerel saat
const DATE = new Intl.DateTimeFormat('tr-TR', { timeZone: TZ, dateStyle: 'short', timeStyle: 'medium' });
const MAX_INTENT = 1000;
const USER_KEY = 'intentacl.kullanici';

const STATUS = {
  PENDING_APPROVAL: ['Onay bekliyor', 'accent'],
  BLOCKED: ['Engellendi', 'bad'],
  NEEDS_CLARIFICATION: ['Netleştirme gerekli', 'warn'],
  TRANSLATION_FAILED: ['Çeviri başarısız', 'bad'],
  REJECTED: ['Reddedildi', ''],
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
  ['REJECTED', 'Reddedilen'], ['NEEDS_CLARIFICATION', 'Netleştirme'], ['APPLY_FAILED', 'Başarısız'],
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

/** API çağrısı. Hata yanıtı RFC 9457 biçimindedir; açıklaması hata iletisi olur. */
async function api(path, body) {
  const init = body === undefined ? {} : {
    method: 'POST', headers: { 'Content-Type': 'application/json; charset=utf-8' }, body: JSON.stringify(body),
  };
  let res;
  try {
    res = await fetch('/api' + path, init);
  } catch (e) {
    throw new Error('Arka uca ulaşılamadı: ' + e.message);
  }
  const data = await res.json().catch(() => undefined);
  if (!res.ok) {
    const err = new Error((data && (data.detail || data.title)) || ('HTTP ' + res.status + ' ' + res.statusText));
    err.status = res.status;
    throw err;
  }
  if (data === undefined) throw new Error('Sunucudan beklenmeyen yanıt (JSON değil): ' + path);
  return data;
}

function currentUser() {
  const input = document.getElementById('user');
  const name = input.value.trim();
  if (!name) {
    toast('Önce üst çubuktaki "Kullanıcı" alanına adınızı yazın.', true);
    input.focus();
    return null;
  }
  return name;
}

let badgeToken = 0;

async function refreshPendingCount() {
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
  [/^#\/kuyruk(?:\?durum=([A-Z_]*))?$/, 'kuyruk', (m) => showQueue(m[1] ?? 'PENDING_APPROVAL')],
  [/^#\/kume\/(\d+)$/, 'kuyruk', (m) => showChangeSet(Number(m[1]))],
  [/^#\/ag$/, 'ag', showNetwork],
];

let renderToken = 0;

async function route() {
  const hash = location.hash || '#/niyet';
  const match = routes.map(([re, tab, fn]) => [hash.match(re), tab, fn]).find(([m]) => m);
  if (!match) {
    location.hash = '#/niyet';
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
    if (token === renderToken) view().replaceChildren(h('div', { class: 'notice bad' }, e.message));
  }
  refreshPendingCount();
}

// ------------------------------------------------------------------ niyet ekranı (UI-02, UI-05)

function showIntent(_m, prefill) {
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
    const who = currentUser();
    if (!who) return;
    if (!text.value.trim()) {
      toast('Niyet metni boş olamaz.', true);
      text.focus();
      return;
    }
    submit.disabled = true;
    result.replaceChildren(h('div', { class: 'panel' },
      spinner('Model niyeti çeviriyor ve çakışma denetimi yapılıyor. Yerel modelde 10–60 saniye sürebilir; bu sırada başka ekranlara geçebilirsiniz.')));
    try {
      const cs = await api('/intents', { text: text.value, submittedBy: who });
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
  return { APPLIED: 'ok', PENDING_APPROVAL: '', REJECTED: '', NEEDS_CLARIFICATION: 'warn', OUTDATED: 'warn', APPLYING: 'warn' }[cs.status] ?? 'bad';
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
  const [cs, history] = await Promise.all([api('/change-sets/' + id),
    api('/change-sets/' + id + '/history').catch(() => null)]);
  return changeSetPage(cs, history);
}

function changeSetPage(cs, history) {
  const head = h('div', { class: 'panel' },
    h('div', { class: 'row' }, h('h1', {}, 'Değişiklik kümesi #' + cs.id), statusTag(cs.status)),
    h('p', { style: 'font-size:16px' }, '“', cs.intent, '”'),
    h('p', { class: 'muted small' }, cs.submittedBy + ' · ' + when(cs.createdAt) + ' · son değişiklik ' + when(cs.updatedAt) + ' (İstanbul saati)'),
    h('p', { class: 'notice ' + noticeClass(cs) }, cs.detail));

  const parts = [head];
  if (inflight.has(cs.id)) {
    parts.push(h('div', { class: 'panel' }, spinner(inflight.get(cs.id) === 'approve'
      ? 'Bu küme için onay işleniyor: ağ yeniden okunuyor ve kurallar denetleyiciye yazılıyor…' : 'Bu küme için ret işleniyor…')));
  } else if (cs.canApprove || cs.canReject) {
    parts.push(decisionPanel(cs));
  }

  const body = h('div', { class: 'panel' });
  body.append(h('h2', { style: 'margin-top:0' }, 'Kurallar'),
    cs.changes.length ? rulesTable(cs.changes) : h('p', { class: 'empty' }, 'Bu kümede kural yok.'));
  body.append(h('h2', {}, 'Çakışma denetimi'),
    cs.conflicts.length ? conflictList(cs.conflicts)
      : h('p', { class: 'muted' }, cs.changes.length ? 'Çakışma bulunmadı.' : 'Denetim yapılmadı (kural yok).'));
  if (cs.decision) {
    body.append(h('h2', {}, 'Karar'), h('p', {},
      tag(cs.decision.approved ? 'Onaylandı' : 'Reddedildi', cs.decision.approved ? 'ok' : 'bad'), ' ',
      cs.decision.actor, ' · ', when(cs.decision.at), cs.decision.note ? ' · “' + cs.decision.note + '”' : ''));
  }
  if (cs.applyLog.length) body.append(h('h2', {}, 'Uygulama kaydı'), h('ol', { class: 'log mono' }, cs.applyLog.map((l) => h('li', {}, l))));
  body.append(h('h2', {}, 'Çeviri'), translationDetails(cs.translation));
  body.append(h('h2', {}, 'Durum geçmişi'), history
    ? h('ul', { class: 'timeline' }, history.map((e) =>
      h('li', {}, statusTag(e.status), ' ', h('span', { class: 'small muted' }, when(e.at) + ' · ' + e.actor), h('div', { class: 'small' }, e.detail))))
    : h('p', { class: 'notice warn' }, 'Durum geçmişi okunamadı; sayfayı yenileyin.'));
  parts.push(body);
  return h('div', {}, h('p', {}, h('a', { href: '#/kuyruk' }, '← Değişiklik kümeleri')), parts);
}

function decisionPanel(cs) {
  const note = h('input', { type: 'text', maxlength: 500, id: 'note' });
  const reason = h('textarea', { maxlength: 1000, id: 'reason', required: true, 'aria-required': 'true', style: 'min-height:60px' });
  const status = h('div', {});
  const approve = h('button', { class: 'ok', type: 'button' }, 'Onayla ve ağa uygula');
  const reject = h('button', { class: 'bad', type: 'button' }, 'Reddet');

  async function decide(kind) {
    const who = currentUser();
    if (!who) return;
    if (kind === 'reject' && !reason.value.trim()) {
      toast('Ret için gerekçe yazın.', true);
      reason.focus();
      return;
    }
    if (inflight.has(cs.id)) return;
    inflight.set(cs.id, kind);
    approve.disabled = reject.disabled = true;
    status.replaceChildren(spinner(kind === 'approve'
      ? 'Ağ yeniden okunuyor, çakışma denetimi yineleniyor ve kurallar denetleyiciye yazılıyor…' : 'Reddediliyor…'));
    try {
      const body = kind === 'approve' ? { actor: who, note: note.value } : { actor: who, note: reason.value };
      const updated = await api('/change-sets/' + cs.id + '/' + kind, body);
      toast('Küme #' + cs.id + ': ' + (STATUS[updated.status] || [updated.status])[0]);
    } catch (e) {
      // 409: küme başka biri tarafından karara bağlanmış olabilir; sayfa sunucudaki son hâlle çizilir.
      toast('Küme #' + cs.id + ': ' + e.message, true);
    } finally {
      inflight.delete(cs.id);
      changeSetChanged(cs.id);
    }
  }
  approve.addEventListener('click', () => decide('approve'));
  reject.addEventListener('click', () => decide('reject'));

  const panel = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Uzman kararı'));
  if (cs.canApprove) {
    panel.append(h('p', { class: 'small muted' }, 'Onayda ağ yeniden okunur ve çakışma denetimi yinelenir. Engelleyici bir çakışma çıkarsa ya da ',
      'silinecek kural ağda artık aynı değilse küme uygulanmaz. Denetleyiciye yazarken hata olursa yapılanlar geri alınır.'),
    h('div', { class: 'row', style: 'align-items:flex-end' }, h('label', { class: 'field', for: 'note', style: 'flex:1;min-width:220px;margin:0' },
      h('span', {}, 'Onay notu (isteğe bağlı)'), note), approve));
  } else {
    panel.append(h('p', { class: 'notice bad' }, 'Engelleyici çakışma olduğu için bu küme onaylanamaz; yalnızca reddedilebilir.'));
  }
  if (cs.canReject) {
    panel.append(h('div', { class: 'row', style: 'margin-top:12px;align-items:flex-end' },
      h('label', { class: 'field', for: 'reason', style: 'flex:1;min-width:220px;margin:0' }, h('span', {}, 'Ret gerekçesi (zorunlu)'), reason), reject));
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

async function showNetwork() {
  const [rules, inventory, flows] = await Promise.all([
    api('/network/rules').catch((e) => e), api('/network/inventory'), api('/network/protected-flows')]);

  const page = h('div', {});
  const rulesPanel = h('div', { class: 'panel' }, h('h1', {}, 'Ağdaki kurallar'));
  if (rules instanceof Error) {
    rulesPanel.append(h('p', { class: 'notice bad' }, 'Denetleyiciden okunamadı: ' + rules.message));
  } else {
    const sorted = [...rules].sort((a, b) => b.priority - a.priority || a.switchId.localeCompare(b.switchId));
    const filter = h('input', { type: 'text', id: 'rule-filter', placeholder: 'ad, adres, eylem, protokol…' });
    const tbody = h('tbody', {});
    const fill = () => {
      const q = filter.value.trim().toLowerCase();
      const shown = sorted.filter((r) => !q || [r.action, r.protocol, r.source.name, r.source.value, r.destination.name,
        r.destination.value, r.port.name, r.port.value, r.controllerId].join(' ').toLowerCase().includes(q));
      tbody.replaceChildren(...shown.map((r) => h('tr', {},
        h('td', { class: 'mono small' }, r.controllerId),
        h('td', { class: 'num' }, r.priority),
        h('td', {}, actionTag(r.action)),
        h('td', {}, named(r.source)),
        h('td', {}, named(r.destination)),
        h('td', { class: 'mono' }, r.protocol),
        h('td', {}, named(r.port)))));
      if (!shown.length) tbody.append(h('tr', {}, h('td', { colspan: 7, class: 'empty' }, sorted.length ? 'Eşleşen kural yok.'
        : 'Denetleyici kullanıcı kuralı döndürmedi. (Varsayılan politika, öncelik 1, bu listede hiç gösterilmez.)')));
    };
    filter.addEventListener('input', fill);
    fill();
    rulesPanel.append(h('p', { class: 'muted small' }, 'Denetleyiciden şimdi okundu. Büyük öncelik önce uygulanır; varsayılan politika gösterilmez.'),
      h('label', { class: 'field', for: 'rule-filter' }, h('span', {}, 'Süz'), filter),
      h('table', {}, h('thead', {}, h('tr', {}, ['Denetleyici kimliği', 'Öncelik', 'Eylem', 'Kaynak', 'Hedef', 'Protokol', 'Port'].map((t) => h('th', {}, t)))), tbody));
  }

  const invPanel = h('div', { class: 'panel' }, h('h2', { style: 'margin-top:0' }, 'Envanter'),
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

// ------------------------------------------------------------------ başlangıç

(function start() {
  const user = document.getElementById('user');
  user.value = localStorage.getItem(USER_KEY) || '';
  user.addEventListener('change', () => localStorage.setItem(USER_KEY, user.value.trim()));
  window.addEventListener('hashchange', route);
  route();
}());

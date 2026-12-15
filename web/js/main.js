// Regista on the web: Up next, Following and Settings, like the app. Plain DOM, re-rendered on every change.

import * as Store from './store.js';
import * as Drive from './drive.js';
import * as Src from './sources.js';
import * as Rules from './rules.js';
import { key } from './rules.js';
import { canonical, norm } from './names.js';

const { s } = Store;
const $app = document.getElementById('app');

// ---------- tiny DOM helper ----------

function h(tag, props, ...kids) {
  const el = tag === 'svg' || tag === 'path' ? document.createElementNS('http://www.w3.org/2000/svg', tag) : document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (k === 'class') el.setAttribute('class', v);
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'style' && typeof v === 'object') Object.assign(el.style, v);
    else if (k in el && tag !== 'svg' && tag !== 'path') el[k] = v;
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const k of kids.flat(Infinity)) if (k != null && k !== false) el.append(k instanceof Node ? k : String(k));
  return el;
}

// Material Symbols (rounded), 24px grid.
const P = {
  upnext: 'M5 22q-.825 0-1.412-.587T3 20V6q0-.825.588-1.412T5 4h1V3q0-.425.288-.712T7 2t.713.288T8 3v1h8V3q0-.425.288-.712T17 2t.713.288T18 3v1h1q.825 0 1.413.588T21 6v14q0 .825-.587 1.413T19 22zm0-2h14V10H5zm0-12h14V6H5zm0 0V6zm4 6q-.425 0-.712-.288T8 13t.288-.712T9 12t.713.288T10 13t-.288.713T9 14m4 0q-.425 0-.712-.288T12 13t.288-.712T13 12t.713.288T14 13t-.288.713T13 14m4 0q-.425 0-.712-.288T16 13t.288-.712T17 12t.713.288T18 13t-.288.713T17 14',
  star: 'm8.85 16.825l3.15-1.9l3.15 1.925l-.825-3.6l2.775-2.4l-3.65-.325l-1.45-3.4l-1.45 3.375l-3.65.325l2.775 2.425zM12 17.275l-4.15 2.5q-.275.175-.575.15t-.525-.2t-.35-.437t-.05-.588l1.1-4.725L3.775 10.8q-.25-.225-.312-.513t.037-.562t.3-.45t.55-.225l4.85-.425l1.875-4.45q.125-.3.388-.45t.537-.15t.537.15t.388.45l1.875 4.45l4.85.425q.35.05.55.225t.3.45t.038.563t-.313.512l-3.675 3.175l1.1 4.725q.075.325-.05.588t-.35.437t-.525.2t-.575-.15z',
  starfill: 'm12 17.275l-4.15 2.5q-.275.175-.575.15t-.525-.2t-.35-.437t-.05-.588l1.1-4.725L3.775 10.8q-.25-.225-.312-.513t.037-.562t.3-.45t.55-.225l4.85-.425l1.875-4.45q.125-.3.388-.45t.537-.15t.537.15t.388.45l1.875 4.45l4.85.425q.35.05.55.225t.3.45t.038.563t-.313.512l-3.675 3.175l1.1 4.725q.075.325-.05.588t-.35.437t-.525.2t-.575-.15z',
  settings: 'M10.825 22q-.675 0-1.162-.45t-.588-1.1L8.85 18.8q-.325-.125-.612-.3t-.563-.375l-1.55.65q-.625.275-1.25.05t-.975-.8l-1.175-2.05q-.35-.575-.2-1.225t.675-1.075l1.325-1Q4.5 12.5 4.5 12.338v-.675q0-.163.025-.338l-1.325-1Q2.675 9.9 2.525 9.25t.2-1.225L3.9 5.975q.35-.575.975-.8t1.25.05l1.55.65q.275-.2.575-.375t.6-.3l.225-1.65q.075-.65.563-1.1T10.825 2h2.35q.675 0 1.163.45t.587 1.1l.225 1.65q.325.125.613.3t.562.375l1.55-.65q.625-.275 1.25-.05t.975.8l1.175 2.05q.35.575.2 1.225t-.675 1.075l-1.325 1q.025.175.025.338v.674q0 .163-.05.338l1.325 1q.525.425.675 1.075t-.2 1.225l-1.2 2.05q-.35.575-.975.8t-1.25-.05l-1.5-.65q-.275.2-.575.375t-.6.3l-.225 1.65q-.075.65-.562 1.1T13.175 22zm1.225-6.5q1.45 0 2.475-1.025T15.55 12t-1.025-2.475T12.05 8.5q-1.475 0-2.488 1.025T8.55 12t1.013 2.475T12.05 15.5',
  bell: 'M5 19q-.425 0-.712-.288T4 18t.288-.712T5 17h1v-7q0-2.075 1.25-3.687T10.5 4.2v-.7q0-.625.438-1.062T12 2t1.063.438T13.5 3.5v.7q2 .5 3.25 2.113T18 10v7h1q.425 0 .713.288T20 18t-.288.713T19 19zm7 3q-.825 0-1.412-.587T10 20h4q0 .825-.587 1.413T12 22',
  belloff: 'M17.35 16.5L8.1 7.25q.475-.425 1.088-.75t1.312-.5v-.5q0-.625.438-1.062T12 4t1.063.438T13.5 5.5v.5q2 .5 3.25 2.113T18 11.8zM12 22q-.825 0-1.412-.587T10 20h4q0 .825-.587 1.413T12 22M5 19q-.425 0-.712-.288T4 18t.288-.712T5 17h1v-6.2q0-.4.05-.8t.15-.8L2.1 5.1q-.275-.275-.275-.7t.275-.7t.7-.275t.7.275l17 17q.275.275.275.7t-.275.7t-.7.275t-.7-.275L16.15 19z',
  refresh: 'M12 20q-3.35 0-5.675-2.325T4 12t2.325-5.675T12 4q1.725 0 3.3.712T18 6.75V5q0-.425.288-.712T19 4t.713.288T20 5v5q0 .425-.288.713T19 11h-5q-.425 0-.712-.288T13 10t.288-.712T14 9h3.2q-.8-1.4-2.187-2.2T12 6Q9.5 6 7.75 7.75T6 12t1.75 4.25T12 18q1.7 0 3.113-.862t2.187-2.313q.2-.35.563-.487t.737-.013q.4.125.575.525t-.025.75q-1.025 2-2.925 3.2T12 20',
  search: 'M9.5 16q-2.725 0-4.612-1.888T3 9.5t1.888-4.612T9.5 3t4.613 1.888T16 9.5q0 1.1-.35 2.075T14.7 13.3l5.6 5.6q.275.275.275.7t-.275.7t-.7.275t-.7-.275l-5.6-5.6q-.75.6-1.725.95T9.5 16m0-2q1.875 0 3.188-1.312T14 9.5t-1.312-3.187T9.5 5T6.313 6.313T5 9.5t1.313 3.188T9.5 14',
  close: 'm12 13.4l-4.9 4.9q-.275.275-.7.275t-.7-.275t-.275-.7t.275-.7l4.9-4.9l-4.9-4.9q-.275-.275-.275-.7t.275-.7t.7-.275t.7.275l4.9 4.9l4.9-4.9q.275-.275.7-.275t.7.275t.275.7t-.275.7L13.4 12l4.9 4.9q.275.275.275.7t-.275.7t-.7.275t-.7-.275z',
  add: 'M11 13H6q-.425 0-.712-.288T5 12t.288-.712T6 11h5V6q0-.425.288-.712T12 5t.713.288T13 6v5h5q.425 0 .713.288T19 12t-.288.713T18 13h-5v5q0 .425-.288.713T12 19t-.712-.288T11 18z',
  download: 'M12 15.575q-.2 0-.375-.062T11.3 15.3l-3.6-3.6q-.3-.3-.288-.7t.288-.7q.3-.3.713-.312t.712.287L11 12.15V5q0-.425.288-.712T12 4t.713.288T13 5v7.15l1.875-1.875q.3-.3.713-.288t.712.313q.275.3.288.7t-.288.7l-3.6 3.6q-.15.15-.325.213t-.375.062M6 20q-.825 0-1.412-.587T4 18v-2q0-.425.288-.712T5 15t.713.288T6 16v2h12v-2q0-.425.288-.712T19 15t.713.288T20 16v2q0 .825-.587 1.413T18 20z',
  cloud: 'M6.5 20q-2.275 0-3.887-1.575T1 14.575q0-1.95 1.175-3.475T5.25 9.15q.625-2.3 2.5-3.725T12 4q2.925 0 4.963 2.038T19 11q1.725.2 2.863 1.488T23 15.5q0 1.875-1.312 3.188T18.5 20z',
  sync: 'M5.025 14.85q-.275-.7-.4-1.425T4.5 12q0-3.15 2.175-5.312T12 4.525V3.1q0-.35.313-.462t.562.112l2.6 2.6q.3.3.3.7t-.3.7l-2.6 2.6q-.25.225-.562.113T12 9.025V7.5q-1.875 0-3.187 1.313T7.5 12q0 .45.063.9t.212.875q.1.275.088.563t-.188.512q-.35.425-.887.363t-.763-.563ZM12 21.475l-2.575-2.6q-.3-.3-.3-.7t.3-.7l2.6-2.6q.25-.225.563-.112t.312.462V16.5q1.875 0 3.188-1.312T16.5 12q0-.45-.062-.9t-.213-.875q-.1-.275-.088-.562t.188-.513q.35-.425.888-.363t.762.563q.275.7.4 1.425T18.5 12q0 3.15-2.175 5.313T12 19.475V20.9q0 .35-.312.463t-.563-.113z',
  calendar: 'M12 14q-.425 0-.712-.288T11 13t.288-.712T12 12t.713.288T13 13t-.288.713T12 14m-4 0q-.425 0-.712-.288T7 13t.288-.712T8 12t.713.288T9 13t-.288.713T8 14m8 0q-.425 0-.712-.288T15 13t.288-.712T16 12t.713.288T17 13t-.288.713T16 14m-4 4q-.425 0-.712-.288T11 17t.288-.712T12 16t.713.288T13 17t-.288.713T12 18m-4 0q-.425 0-.712-.288T7 17t.288-.712T8 16t.713.288T9 17t-.288.713T8 18m8 0q-.425 0-.712-.288T15 17t.288-.712T16 16t.713.288T17 17t-.288.713T16 18M5 22q-.825 0-1.412-.587T3 20V6q0-.825.588-1.412T5 4h1V3q0-.425.288-.712T7 2t.713.288T8 3v1h8V3q0-.425.288-.712T17 2t.713.288T18 3v1h1q.825 0 1.413.588T21 6v14q0 .825-.587 1.413T19 22zm0-2h14V10H5z',
  phone: 'M7 23q-.825 0-1.412-.587T5 21V3q0-.825.588-1.412T7 1h10q.825 0 1.413.588T19 3v18q0 .825-.587 1.413T17 23zm0-5v3h10v-3zm5 2.5q.425 0 .713-.288T13 19.5t-.288-.712T12 18.5t-.712.288T11 19.5t.288.713t.712.287M7 16h10V6H7z',
  code: 'm9.4 16.6L4.8 12l4.6-4.6L8 6l-6 6l6 6zm5.2 0l4.6-4.6l-4.6-4.6L16 6l6 6l-6 6z',
  trophy: 'M7 21q-.425 0-.712-.288T6 20t.288-.712T7 19h4v-3.1q-1.225-.275-2.187-1.037T7.4 12.95q-1.875-.225-3.137-1.637T3 8V7q0-.825.588-1.412T5 5h2q0-.825.588-1.412T9 3h6q.825 0 1.413.588T17 5h2q.825 0 1.413.588T21 7v1q0 1.9-1.263 3.313T16.6 12.95q-.45 1.15-1.412 1.913T13 15.9V19h4q.425 0 .713.288T18 20t-.288.713T17 21zm0-10.2V7H5v1q0 .95.55 1.713T7 10.8m10 0q.9-.325 1.45-1.088T19 8V7h-2z',
  palette: 'M12 22q-2.05 0-3.875-.788t-3.187-2.15t-2.15-3.187T2 12q0-2.075.813-3.9t2.2-3.175T8.25 2.788T12.2 2q2 0 3.775.688t3.113 1.9t2.125 2.875T22 11.05q0 2.875-1.75 4.413T16 17h-1.85q-.225 0-.312.125t-.088.275q0 .3.375.863t.375 1.287q0 1.25-.687 1.85T12 22m-5.5-9q.65 0 1.075-.425T8 11.5t-.425-1.075T6.5 10t-1.075.425T5 11.5t.425 1.075T6.5 13m3-4q.65 0 1.075-.425T11 7.5t-.425-1.075T9.5 6t-1.075.425T8 7.5t.425 1.075T9.5 9m5 0q.65 0 1.075-.425T16 7.5t-.425-1.075T14.5 6t-1.075.425T13 7.5t.425 1.075T14.5 9m3 4q.65 0 1.075-.425T19 11.5t-.425-1.075T17.5 10t-1.075.425T16 11.5t.425 1.075T17.5 13',
  data: 'M12 21q-3.775 0-6.387-1.162T3 17V7q0-1.65 2.638-2.825T12 3t6.363 1.175T21 7v10q0 1.675-2.613 2.838T12 21m0-11.975q2.225 0 4.475-.638T19 7.025q-.275-.725-2.512-1.375T12 5q-2.275 0-4.462.638T5 7.025q.35.75 2.538 1.375T12 9.025',
  info: 'M12 17q.425 0 .713-.288T13 16v-4q0-.425-.288-.712T12 11t-.712.288T11 12v4q0 .425.288.713T12 17m0-8q.425 0 .713-.288T13 8t-.288-.712T12 7t-.712.288T11 8t.288.713T12 9m0 13q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2t3.9.788t3.175 2.137T21.213 8.1T22 12t-.788 3.9t-2.137 3.175t-3.175 2.138T12 22',
  person: 'M12 12q-1.65 0-2.825-1.175T8 8t1.175-2.825T12 4t2.825 1.175T16 8t-1.175 2.825T12 12m-8 6v-.8q0-.85.438-1.562T5.6 14.55q1.55-.775 3.15-1.162T12 13t3.25.388t3.15 1.162q.725.375 1.163 1.088T20 17.2v.8q0 .825-.587 1.413T18 20H6q-.825 0-1.412-.587T4 18',
  storage: 'M5 20q-.825 0-1.412-.587T3 18v-2q0-.825.588-1.412T5 14h14q.825 0 1.413.588T21 16v2q0 .825-.587 1.413T19 20zm2-2.5q.425 0 .713-.288T8 16.5t-.288-.712T7 15.5t-.712.288T6 16.5t.288.713T7 17.5M5 10q-.825 0-1.412-.587T3 8V6q0-.825.588-1.412T5 4h14q.825 0 1.413.588T21 6v2q0 .825-.587 1.413T19 10zm2-2.5q.425 0 .713-.288T8 6.5t-.288-.712T7 5.5t-.712.288T6 6.5t.288.713T7 7.5',
  whistle: 'M8 9a3 3 0 1 0 0 6a3 3 0 0 0 0-6',
  check: 'm9.55 15.15l8.475-8.475q.3-.3.7-.3t.7.3t.3.713t-.3.712l-9.175 9.2q-.3.3-.7.3t-.7-.3L4.55 13q-.3-.3-.288-.712t.313-.713t.713-.3t.712.3z',
};
const icon = (name, cls) => h('svg', { viewBox: '0 0 24 24', fill: 'currentColor', class: cls, 'aria-hidden': 'true' }, h('path', { d: P[name] }));
const googleLogo = () => {
  const svg = h('svg', { viewBox: '0 0 48 48' });
  svg.innerHTML = '<path fill="#FFC107" d="M43.6 20.5H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4C12.9 4 4 12.9 4 24s8.9 20 20 20s20-8.9 20-20c0-1.3-.1-2.4-.4-3.5"/><path fill="#FF3D00" d="m6.3 14.7l6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4C16.3 4 9.7 8.3 6.3 14.7"/><path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44"/><path fill="#1976D2" d="M43.6 20.5H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.4-.4-3.5"/>';
  return svg;
};

// ---------- formatting (your browser's time zone and locale) ----------

const fmtTime = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' });
const fmtDayLong = new Intl.DateTimeFormat(undefined, { weekday: 'long', day: 'numeric', month: 'long' });
const fmtWeekday = new Intl.DateTimeFormat(undefined, { weekday: 'long' });
const fmtShort = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short' });
const fmtFull = new Intl.DateTimeFormat(undefined, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
const dayStart = (t) => { const d = new Date(t); d.setHours(0, 0, 0, 0); return d.getTime(); };
const daysBetween = (a, b) => Math.round((dayStart(b) - dayStart(a)) / 86400000);

function dayHeader(t, now = Date.now()) {
  const d = daysBetween(now, t);
  return d === 0 ? 'Today' : d === 1 ? 'Tomorrow' : fmtDayLong.format(t);
}
function dayWord(t, now = Date.now()) {
  const d = daysBetween(now, t);
  return d === 0 ? 'today' : d === 1 ? 'tomorrow' : d === -1 ? 'yesterday' : d >= 2 && d <= 6 ? fmtWeekday.format(t) : fmtShort.format(t);
}
function until(t, now = Date.now()) {
  const min = Math.floor((t - now) / 60000);
  if (min <= 0) return 'now';
  if (min < 60) return `in ${min} min`;
  if (min < 1440) return `in ${Math.floor(min / 60)} h${min % 60 ? ` ${min % 60} min` : ''}`;
  return `in ${Math.floor(min / 1440)} d`;
}
function ago(t, now = Date.now()) {
  if (!t) return 'never';
  const min = Math.floor((now - t) / 60000);
  return min < 1 ? 'just now' : min < 60 ? `${min} min ago` : min < 1440 ? `${Math.floor(min / 60)} h ago` : `${Math.floor(min / 1440)} d ago`;
}
const kb = (b) => (b < 1024 ? `${b} bytes` : b < 1024 * 1024 ? `${(b / 1024).toFixed(b < 10240 ? 1 : 0)} KB` : `${(b / 1048576).toFixed(1)} MB`);
const tname = (t) => t.short || t.name;

// ---------- crests ----------

function crest(t, size = '') {
  const url = Store.logoFor(t);
  const mono = () => h('div', { class: `crest mono ${size}`, title: t.name }, (t.abbr || t.name.replace(/[^A-Za-z ]/g, '').split(/\s+/).filter(Boolean).map((w) => w[0]).join('').slice(0, 3) || '?').toUpperCase());
  if (!url) return mono();
  const img = h('img', { class: `crest ${size}`, src: url, alt: '', loading: 'lazy', referrerPolicy: 'no-referrer' });
  img.addEventListener('error', () => img.replaceWith(mono()), { once: true });
  return img;
}

// ---------- toast ----------

let toastEl = null, toastTimer = 0;
function toast(msg, action) {
  toastEl ||= document.body.appendChild(h('div', { class: 'toast', role: 'status' }));
  toastEl.replaceChildren(...[h('span', {}, msg), action && h('button', { onclick: () => { action.run(); toastEl.classList.remove('show'); } }, action.label)].filter(Boolean));
  toastEl.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove('show'), action ? 6000 : 3500);
}

// ---------- theme ----------

const mq = matchMedia('(prefers-color-scheme: dark)');
function applyTheme() {
  const { theme, pureBlack } = s.local;
  const dark = theme === 'dark' || (theme === 'system' && mq.matches);
  document.documentElement.dataset.theme = dark ? 'dark' : 'light';
  if (dark && pureBlack) document.documentElement.dataset.black = '1'; else delete document.documentElement.dataset.black;
  document.querySelectorAll('meta[name=theme-color]').forEach((m) => m.setAttribute('content', getComputedStyle(document.documentElement).getPropertyValue('--bg').trim()));
}
mq.addEventListener('change', applyTheme);

// ---------- routing ----------

const TABS = [
  { id: 'up-next', label: 'Up next', icon: 'upnext' },
  { id: 'following', label: 'Following', icon: 'star' },
  { id: 'settings', label: 'Settings', icon: 'settings' },
];
const route = () => (TABS.find((t) => location.hash === `#/${t.id}`) ?? TABS[0]).id;
const go = (id) => { location.hash = `#/${id}`; };
window.addEventListener('hashchange', () => { ui.filter = 'all'; render(); window.scrollTo(0, 0); });

const ui = { filter: 'all', query: '', results: null, searching: false, bigQuery: '', bigResults: null, showElo: false };

// ---------- shell ----------

function render() {
  applyTheme();
  const r = route();
  const ds = Drive.state;
  const who = ds.email
    ? h('div', { class: 'who', title: ds.error || '' }, h('span', { class: `dot ${ds.needsToken || ds.error ? 'warn' : ''}` }), h('span', {}, ds.needsToken ? 'Reconnect Google' : ds.email))
    : h('div', { class: 'who' }, h('span', { class: 'dot off' }), 'Only in this browser');
  const main = h('main', { id: 'main' });
  $app.replaceChildren(h('div', { class: 'shell' },
    h('nav', { class: 'rail' },
      h('div', { class: 'brand' }, h('img', { src: 'icon-512.png', alt: '' }), 'Regista'),
      TABS.map((t) => h('button', { class: `navbtn ${r === t.id ? 'on' : ''}`, onclick: () => go(t.id) }, icon(r === t.id && t.icon === 'star' ? 'starfill' : t.icon), t.label)),
      h('div', { class: 'spacer' }),
      h('button', { class: 'navbtn', style: { height: 'auto', padding: 0 }, onclick: () => go('settings') }, who)),
    main,
    h('nav', { class: 'bottom' }, TABS.map((t) => h('button', { class: r === t.id ? 'on' : '', onclick: () => go(t.id) },
      h('span', { class: 'pill' }, icon(r === t.id && t.icon === 'star' ? 'starfill' : t.icon)), t.label)))));
  (r === 'following' ? following : r === 'settings' ? settings : upNext)(main);
  document.title = r === 'up-next' ? 'Regista' : `${TABS.find((t) => t.id === r).label} · Regista`;
}

// Re-render without losing focus or scroll in an input the user is typing in.
let renderQueued = false;
function rerender() {
  if (renderQueued) return;
  renderQueued = true;
  requestAnimationFrame(() => {
    renderQueued = false;
    const a = document.activeElement;
    const id = a?.id;
    const pos = a?.selectionStart;
    const y = window.scrollY;
    render();
    if (id) { const el = document.getElementById(id); if (el) { el.focus(); try { el.setSelectionRange(pos, pos); } catch { /* not text */ } } }
    window.scrollTo(0, y);
  });
}

// ---------- Up next ----------

function upNext(main) {
  const list = Store.upNext();
  const now = Date.now();
  const muted = new Set(s.muted);
  const live = list.filter((x) => !muted.has(x.match.id));
  const next = live.find((x) => x.match.kickoff > now);

  const refreshBtn = h('button', { class: `icon-btn ${s.syncing ? 'spin' : ''}`, title: 'Update fixtures (R)', onclick: () => refresh() }, icon('refresh'));
  const icsBtn = h('button', { class: 'icon-btn', title: 'Add all to your calendar (.ics)', onclick: () => downloadIcs(live.filter((x) => x.match.kickoff > now).map((x) => x.match), 'regista.ics') }, icon('calendar'));
  main.append(h('div', { class: 'head' }, h('h1', {}, 'Up next'), live.length ? icsBtn : null, refreshBtn));
  main.append(h('p', { class: 'sub' }, next
    ? ['Next ', h('b', {}, `${tname(next.match.home)} v ${tname(next.match.away)}`), ` · ${dayWord(next.match.kickoff)} ${next.match.timeTbd ? '' : fmtTime.format(next.match.kickoff)} · ${until(next.match.kickoff)}`]
    : s.syncing ? 'Fetching fixtures…' : list.length ? 'Everything up next is muted' : ''));

  if (s.syncing && !s.matches.length) main.append(h('div', { class: 'progress' }, h('div', { style: { width: `${Math.round(s.progress * 100)}%` } })));
  if (s.sync.error && !s.syncing) {
    main.append(h('div', { class: 'card warn fade' }, h('h3', {}, "Couldn't update fixtures"), h('p', {}, s.sync.error + (s.matches.length ? `. Showing what was fetched ${ago(s.sync.at)}.` : '')),
      h('div', { class: 'row-btns' }, h('button', { class: 'btn tonal', onclick: () => refresh() }, 'Try again'), h('button', { class: 'btn text', onclick: () => go('settings') }, 'Data source'))));
  }
  if (Drive.state.needsToken) {
    main.append(h('div', { class: 'card accent fade' }, h('h3', {}, 'Reconnect Google'), h('p', {}, `Google sign-in for ${Drive.state.email} has expired, so changes here aren't syncing with your phone.`),
      h('button', { class: 'btn filled', onclick: connect }, googleLogo(), 'Reconnect')));
  }
  if (s.local.notify && 'Notification' in window && Notification.permission !== 'granted') {
    main.append(h('div', { class: 'card warn' }, h('h3', {}, 'Notifications are off'), h('p', {}, "Your browser hasn't allowed Regista's notifications."),
      h('button', { class: 'btn tonal', onclick: async () => { await Notification.requestPermission(); rerender(); } }, 'Allow')));
  }

  if (!list.length) {
    if (s.syncing && !s.matches.length) return;
    const nothing = !s.follows.length && !s.settings.bigMatchesOn;
    main.append(h('div', { class: 'card empty fade' }, h('div', { class: 'big' }, icon('trophy')),
      h('h3', {}, nothing ? 'Follow teams to get reminders' : 'Nothing to remind you about'),
      h('p', {}, nothing ? 'Follow a team, or turn on big matches.' : `No matches in the next ${s.settings.lookAheadDays} days. Follow more teams or widen what counts as a big match.`),
      h('button', { class: 'btn filled', onclick: () => go('following') }, icon('add'), 'Follow a team')));
    return footer(main);
  }

  // Filter chips: everything, teams you follow, big games.
  const isFollow = (x) => x.reasons.some((r) => r.kind === 'following' || r.kind === 'biggame');
  const counts = { all: list.length, following: list.filter(isFollow).length, big: list.filter((x) => !isFollow(x)).length };
  if (counts.following && counts.big) {
    main.append(h('div', { class: 'chips' }, [['all', 'All'], ['following', 'Your teams'], ['big', 'Big matches']].map(([id, label]) =>
      h('button', { class: `chip ${ui.filter === id ? 'on' : ''}`, onclick: () => { ui.filter = id; rerender(); } }, label, h('span', { class: 'n' }, counts[id])))));
  }
  const shown = list.filter((x) => ui.filter === 'all' || (ui.filter === 'following') === isFollow(x));

  let group = null, lastDay = null;
  for (const x of shown) {
    const d = dayStart(x.match.kickoff);
    if (d !== lastDay) {
      lastDay = d;
      const rel = daysBetween(now, x.match.kickoff);
      main.append(h('div', { class: 'day' }, dayHeader(x.match.kickoff), rel >= 2 && rel <= 6 ? h('span', { class: 'rel' }, `in ${rel} days`) : null));
      group = main.appendChild(h('div', { class: 'group' }));
    }
    group.append(matchRow(x, muted.has(x.match.id)));
  }
  footer(main);
}

function footer(main) {
  const src = s.sync.source ? `Fixtures from ${s.sync.source}, updated ${ago(s.sync.at)}` : '';
  main.append(h('div', { class: 'footer-note' }, src, h('span', { class: 'keys' }, src ? ' · ' : '', h('kbd', {}, 'R'), ' to update')));
}

function matchRow({ match: m, reasons }, isMuted) {
  const followed = (t) => Store.isFollowing(t);
  const status = m.status === 'LIVE' ? h('span', { class: 'tag live' }, 'Live') : m.status === 'POSTPONED' ? h('span', { class: 'tag' }, 'Postponed') : null;
  return h('button', { class: `match fade ${isMuted ? 'muted' : ''}`, onclick: () => openMatch(m, reasons) },
    h('div', { class: 'time' }, m.timeTbd ? 'TBD' : fmtTime.format(m.kickoff)),
    h('div', { class: 'teams' },
      h('div', { class: `team ${followed(m.home) ? 'followed' : ''}` }, crest(m.home), h('span', {}, m.home.name)),
      h('div', { class: `team ${followed(m.away) ? 'followed' : ''}` }, crest(m.away), h('span', {}, m.away.name)),
      h('div', { class: 'meta' }, status, h('span', {}, m.compName), h('span', { class: 'sep' }, '·'), h('span', {}, reasons[0].label))),
    h('div', { class: 'bell', title: isMuted ? 'Muted' : 'Reminders on' }, icon(isMuted ? 'belloff' : 'bell')));
}

function dialog(build) {
  const d = h('dialog', {});
  const close = () => d.close();
  d.addEventListener('close', () => d.remove());
  d.addEventListener('click', (e) => { if (e.target === d) close(); });
  d.append(h('div', { class: 'dlg', style: { position: 'relative' } }, h('button', { class: 'icon-btn ghost x', title: 'Close', onclick: close }, icon('close')), build(close)));
  document.body.append(d);
  d.showModal();
  return d;
}

function openMatch(m, reasons) {
  dialog((close) => {
    const muted = s.muted.includes(m.id);
    const leads = leadList();
    const facts = [
      ['Competition', m.compName],
      m.stage && !/^\d{4}/.test(m.stage) ? ['Stage', m.stage] : null,
      m.venue ? ['Venue', m.venue] : null,
      ['Reminders', muted ? 'Muted' : leads.length ? leads.map((l) => l.label).join(', ') : 'All off in Settings'],
    ].filter(Boolean);
    return [
      h('div', { class: 'versus' },
        h('div', { class: 'side' }, crest(m.home, 'lg'), m.home.name),
        h('div', { class: 'v' }, 'v'),
        h('div', { class: 'side' }, crest(m.away, 'lg'), m.away.name)),
      h('div', { class: 'when' }, m.timeTbd ? 'Time to be confirmed' : fmtTime.format(m.kickoff), h('small', {}, `${fmtFull.format(m.kickoff)} · ${until(m.kickoff)}`)),
      h('div', { class: 'chips', style: { justifyContent: 'center', margin: '16px 0 0' } }, reasons.map((r) => h('span', { class: 'tag accent' }, r.label))),
      h('div', { class: 'facts' }, facts.map(([k, v]) => h('div', {}, h('span', { class: 'k' }, k), h('span', {}, v)))),
      h('div', { class: 'actions' },
        h('a', { class: 'btn outline', href: gcalLink(m), target: '_blank', rel: 'noopener' }, icon('calendar'), 'Google Calendar'),
        h('button', { class: 'btn outline', onclick: () => downloadIcs([m], `${slug(m.home.name)}-v-${slug(m.away.name)}.ics`) }, icon('download'), '.ics'),
        h('button', { class: `btn ${muted ? 'filled' : 'tonal'}`, onclick: () => {
          Store.setMuted(m.id, !muted);
          close();
          toast(muted ? 'Reminders back on' : 'Muted', { label: 'Undo', run: () => Store.setMuted(m.id, muted) });
        } }, icon(muted ? 'bell' : 'belloff'), muted ? 'Remind me' : 'Mute this match')),
    ];
  });
}

// ---------- calendar ----------

const slug = (x) => norm(x).replace(/\s+/g, '-');
function leadList() {
  const st = s.settings;
  return [st.leadDay && { min: 1440, label: 'a day before' }, st.leadHour && { min: 60, label: 'an hour before' }, st.leadFive && { min: 5, label: '5 minutes before' }].filter(Boolean);
}
const icsDate = (t) => new Date(t).toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '');
const icsText = (x) => String(x).replace(/\\/g, '\\\\').replace(/[,;]/g, (c) => `\\${c}`).replace(/\n/g, '\\n');

function downloadIcs(matches, filename) {
  if (!matches.length) return toast('Nothing to add');
  const lines = ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Regista//Match reminders//EN', 'CALSCALE:GREGORIAN', 'X-WR-CALNAME:Regista'];
  const stamp = icsDate(Date.now());
  for (const m of matches) {
    lines.push('BEGIN:VEVENT', `UID:${m.id}@regista.savar.is-a.dev`, `DTSTAMP:${stamp}`, `DTSTART:${icsDate(m.kickoff)}`, `DTEND:${icsDate(m.kickoff + 2 * 3600000)}`,
      `SUMMARY:${icsText(`${m.home.name} v ${m.away.name}`)}`, `DESCRIPTION:${icsText([m.compName, m.stage].filter(Boolean).join(' · '))}`);
    if (m.venue) lines.push(`LOCATION:${icsText(m.venue)}`);
    for (const l of leadList()) lines.push('BEGIN:VALARM', 'ACTION:DISPLAY', `DESCRIPTION:${icsText(`${tname(m.home)} v ${tname(m.away)}`)}`, `TRIGGER:-PT${l.min}M`, 'END:VALARM');
    lines.push('END:VEVENT');
  }
  lines.push('END:VCALENDAR');
  const a = h('a', { href: URL.createObjectURL(new Blob([lines.join('\r\n')], { type: 'text/calendar' })), download: filename });
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  toast(matches.length === 1 ? 'Calendar file downloaded' : `${matches.length} matches in one calendar file`);
}

function gcalLink(m) {
  const p = new URLSearchParams({ action: 'TEMPLATE', text: `${m.home.name} v ${m.away.name}`, dates: `${icsDate(m.kickoff)}/${icsDate(m.kickoff + 2 * 3600000)}`, details: [m.compName, m.stage].filter(Boolean).join(' · '), location: m.venue || '' });
  return `https://calendar.google.com/calendar/render?${p}`;
}

// ---------- Following ----------

function following(main) {
  main.append(h('div', { class: 'head' }, h('h1', {}, 'Following')));
  main.append(h('p', { class: 'sub' }, s.follows.length ? `${s.follows.length} team${s.follows.length === 1 ? '' : 's'}` : 'Get reminders for every match of a team, or pick "Big games only".'));

  // Search
  const input = h('input', { id: 'q', type: 'text', enterkeyhint: 'search', placeholder: 'Club, country or player', value: ui.query, autocomplete: 'off', oninput: (e) => onSearch(e.target.value) });
  main.append(h('div', { class: 'search' }, icon('search'), input,
    ui.query ? h('button', { class: 'icon-btn ghost clear', title: 'Clear', onclick: () => { onSearch(''); } }, icon('close')) : null));
  if (ui.query.trim()) main.append(searchResults());
  else if (!s.catalog.length && s.syncing) main.append(h('div', { class: 'hint' }, 'Loading teams…'));

  // Your teams
  if (s.follows.length) {
    main.append(h('div', { class: 'section-title' }, 'Your teams'));
    const nextOf = new Map();
    for (const m of s.matches) {
      if (m.kickoff < Date.now() || m.status === 'FINISHED' || m.status === 'CANCELLED') continue;
      for (const f of s.follows) if (!nextOf.has(f) && (Store.sameTeam(f.team, m.home) || Store.sameTeam(f.team, m.away))) nextOf.set(f, m);
    }
    const sorted = [...s.follows].sort((a, b) => (a.team.nation - b.team.nation) || a.team.name.localeCompare(b.team.name));
    main.append(h('div', { class: 'list' }, sorted.map((f) => {
      const m = nextOf.get(f);
      const opp = m && (Store.sameTeam(f.team, m.home) ? m.away : m.home);
      return h('div', { class: 'item follow' }, crest(f.team, 'md'),
        h('div', { class: 'body' }, h('div', { class: 'title' }, f.team.name),
          h('div', { class: 'desc' }, m ? `Next: v ${tname(opp)} · ${dayWord(m.kickoff)}${m.timeTbd ? '' : ` ${fmtTime.format(m.kickoff)}`}` : f.team.nation ? 'National team' : 'No match in the next weeks')),
        h('div', { class: 'seg' },
          h('button', { class: f.mode === 'ALL' ? 'on' : '', title: 'Every match', onclick: () => Store.setMode(f.team, 'ALL') }, f.mode === 'ALL' ? icon('check') : null, 'Every match'),
          h('button', { class: f.mode === 'BIG' ? 'on' : '', title: 'Big games only', onclick: () => Store.setMode(f.team, 'BIG') }, f.mode === 'BIG' ? icon('check') : null, 'Big games')),
        h('button', { class: 'icon-btn ghost', title: 'Unfollow', onclick: () => {
          Store.unfollow(f.team);
          toast(`Unfollowed ${tname(f.team)}`, { label: 'Undo', run: () => Store.follow(f.team, f.mode) });
        } }, icon('close')));
    })));
  }

  // Big matches
  const st = s.settings;
  main.append(h('div', { class: 'section-title' }, 'Big matches'));
  const sw = (label, desc, val, onchange, ic) => h('label', { class: 'item click' }, ic ? h('div', { class: 'ic' }, icon(ic)) : null,
    h('div', { class: 'body' }, h('div', { class: 'title' }, label), desc ? h('div', { class: 'desc' }, desc) : null),
    h('span', { class: 'switch' }, h('input', { type: 'checkbox', checked: val, onchange: (e) => onchange(e.target.checked) }), h('span', { class: 'track' }), h('span', { class: 'thumb' })));
  const sel = (label, desc, val, opts, onchange, ic) => h('div', { class: 'item' }, ic ? h('div', { class: 'ic' }, icon(ic)) : null,
    h('div', { class: 'body' }, h('div', { class: 'title' }, label), desc ? h('div', { class: 'desc' }, desc) : null),
    h('select', { class: 'sel', onchange: (e) => onchange(Number(e.target.value)) }, opts.map(([v, l]) => h('option', { value: v, selected: v === val }, l))));
  const rows = [sw('Big matches', "Reminders for the biggest games, whoever's playing", st.bigMatchesOn, (v) => Store.updateSettings({ bigMatchesOn: v }), 'trophy')];
  rows.push(sw('Derbies and rivalries', 'El Clásico, North London derby, Spain v Portugal…', st.derbiesOn, (v) => Store.updateSettings({ derbiesOn: v })));
  rows.push(sw('Late knockout rounds', 'Champions League quarter-finals on, cup finals, World Cup knockouts', st.knockoutsOn, (v) => Store.updateSettings({ knockoutsOn: v })));
  rows.push(sel('Top clubs by Elo', Object.keys(s.elo).length ? `Club Elo, updated ${ago(s.eloAt)}` : 'Club Elo, updated daily', st.eloTopN, [[0, 'Off'], [10, 'Top 10'], [20, 'Top 20'], [30, 'Top 30'], [50, 'Top 50']], (v) => { Store.updateSettings({ eloTopN: v }); if (v && !Object.keys(s.elo).length) refresh(); }));
  rows.push(sel('Top national teams', 'World Football Elo, updated weekly', st.nationTopN, [[0, 'Off'], [10, 'Top 10'], [15, 'Top 15'], [20, 'Top 20'], [30, 'Top 30']], (v) => Store.updateSettings({ nationTopN: v })));
  main.append(h('div', { class: 'list' }, rows));

  // What counts as big
  main.append(h('div', { class: 'section-title' }, h('span', { class: 'grow' }, 'What counts as big'),
    s.big ? h('button', { class: 'btn text small', onclick: () => {
      const before = s.big;
      Store.resetBig();
      toast('Big teams back to the defaults', { label: 'Undo', run: () => Store.setBig(before) });
    } }, 'Reset to defaults') : null));
  main.append(h('p', { class: 'hint', style: { margin: '0 0 10px 4px' } }, 'A match between two big teams is a big match. Teams you follow on "Big games" remind you when they play one.'));
  const big = Store.bigTeams();
  const club = big.filter((t) => !t.nation), nat = big.filter((t) => t.nation);
  const chip = (t) => h('span', { class: 'bigteam' }, crest(t), tname(t), h('button', { title: `Remove ${t.name}`, onclick: () => Store.removeBig(t) }, icon('close')));
  if (club.length) main.append(h('div', { class: 'bigteams' }, club.map(chip)));
  if (nat.length) main.append(h('div', { class: 'bigteams', style: { marginTop: '6px' } }, nat.map(chip)));
  const bigInput = h('input', { id: 'bq', type: 'text', placeholder: 'Add a big team', value: ui.bigQuery, autocomplete: 'off', oninput: (e) => { ui.bigQuery = e.target.value; rerender(); } });
  main.append(h('div', { class: 'search', style: { marginTop: '12px' } }, icon('add'), bigInput));
  if (ui.bigQuery.trim()) {
    const hits = findTeams(ui.bigQuery).filter((t) => !Store.isBigTeam(t)).slice(0, 6);
    main.append(h('div', { class: 'list results' }, hits.length ? hits.map((t) => h('div', { class: 'item click', onclick: () => { Store.addBig(t); ui.bigQuery = ''; toast(`${tname(t)} counts as big`); } },
      crest(t, 'md'), h('div', { class: 'body' }, h('div', { class: 'title' }, t.name), h('div', { class: 'desc' }, t.nation ? 'National team' : 'Club')), icon('add'))) : h('div', { class: 'hint' }, `No teams match "${ui.bigQuery}"`)));
  }

  // Strongest right now
  if (st.eloTopN > 0 && Object.keys(s.elo).length) {
    main.append(h('div', { class: 'section-title' }, h('span', { class: 'grow' }, 'Strongest right now'),
      h('button', { class: 'btn text small', onclick: () => { ui.showElo = !ui.showElo; rerender(); } }, ui.showElo ? 'Hide list' : "See who's in")));
    if (ui.showElo) {
      const top = Object.entries(s.elo).sort((a, b) => a[1] - b[1]).slice(0, Math.max(st.eloTopN + 10, 30));
      const display = new Map(s.catalog.filter((t) => !t.nation).map((t) => [key(t), t.name]));
      main.append(h('div', { class: 'elo fade' }, top.map(([k, r]) => h('div', { class: r <= st.eloTopN ? 'in' : 'out' }, h('span', { class: 'n' }, r), display.get(k) ?? k.replace(/\b\w/g, (c) => c.toUpperCase())))));
    }
  }
}

function findTeams(q) {
  const n = norm(q), c = canonical(q);
  if (!n) return [];
  const pool = new Map();
  for (const t of [...s.catalog, ...Store.bigTeams(), ...s.matches.flatMap((m) => [m.home, m.away])]) if (!pool.has(`${t.nation}|${key(t)}`)) pool.set(`${t.nation}|${key(t)}`, t);
  const scored = [];
  for (const t of pool.values()) {
    const name = norm(t.name), short = norm(t.short || ''), k = key(t);
    let score = 0;
    if (k === c || name === n || short === n) score = 100;
    else if (name.startsWith(n) || short.startsWith(n) || k.startsWith(c)) score = 80;
    else if (name.split(' ').some((w) => w.startsWith(n)) || (t.abbr && t.abbr.toLowerCase() === q.trim().toLowerCase())) score = 60;
    else if (name.includes(n) || k.includes(c)) score = 40;
    if (score) scored.push([score - (t.nation ? 1 : 0), t]);
  }
  return scored.sort((a, b) => b[0] - a[0] || a[1].name.localeCompare(b[1].name)).map((x) => x[1]);
}

let searchSeq = 0, searchTimer = 0;
function onSearch(q) {
  ui.query = q;
  ui.results = null;
  clearTimeout(searchTimer);
  const seq = ++searchSeq;
  if (q.trim().length >= 3) {
    ui.searching = true;
    searchTimer = setTimeout(async () => {
      const players = await Src.searchPlayers(q, s.catalog).catch(() => []);
      if (seq === searchSeq) { ui.results = players; ui.searching = false; rerender(); }
    }, 450);
  } else ui.searching = false;
  rerender();
}

function followButton(t) {
  const f = Store.followOf(t);
  if (f) return h('button', { class: 'btn tonal small', onclick: (e) => { e.stopPropagation(); Store.unfollow(f.team); } }, icon('check'), 'Following');
  return h('button', { class: 'btn filled small', onclick: (e) => { e.stopPropagation(); Store.follow(t, 'ALL'); toast(`Following ${tname(t)}`); } }, icon('add'), 'Follow');
}

function searchResults() {
  const teams = findTeams(ui.query).slice(0, 8);
  const box = h('div', { class: 'results' });
  if (teams.length) {
    box.append(h('div', { class: 'label' }, 'Teams'), h('div', { class: 'list' }, teams.map((t) => h('div', { class: 'item' }, crest(t, 'md'),
      h('div', { class: 'body' }, h('div', { class: 'title' }, t.name), h('div', { class: 'desc' }, t.nation ? 'National team' : 'Club')), followButton(t)))));
  }
  if (ui.results?.length) {
    box.append(h('div', { class: 'label' }, 'Players'), h('div', { class: 'list' }, ui.results.map((p) => h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('person')),
      h('div', { class: 'body' }, h('div', { class: 'title' }, p.name), h('div', { class: 'desc' }, [p.club?.name, p.nation?.name].filter(Boolean).join(' · ') || p.subtitle || "Couldn't find this player's teams")),
      h('div', { class: 'row-btns' }, [p.club, p.nation].filter(Boolean).map((t) => {
        const on = Store.isFollowing(t);
        return h('button', { class: `btn ${on ? 'tonal' : 'outline'} small`, onclick: () => { on ? Store.unfollow(t) : (Store.follow(t), toast(`Following ${tname(t)}`)); } }, on ? icon('check') : icon('add'), tname(t));
      }))))));
  } else if (ui.searching) box.append(h('div', { class: 'hint' }, 'Looking for players…'));
  if (!teams.length && !ui.searching && !ui.results?.length) box.append(h('div', { class: 'hint' }, `No teams match "${ui.query}"`));
  return box;
}

// ---------- Settings ----------

function settings(main) {
  const st = s.settings, ds = Drive.state, use = Store.usage();
  main.append(h('div', { class: 'head', style: { marginBottom: '8px' } }, h('h1', {}, 'Settings')));

  // Account & sync
  main.append(h('div', { class: 'section-title' }, 'Sync'));
  if (!ds.email) {
    main.append(h('div', { class: 'card' },
      h('h3', {}, 'Sign in with Google'),
      h('p', {}, `Everything is saved in this browser. Sign in to keep your teams, big matches, mutes and reminder settings in step with the Regista app on your phone. They live in one small file (${kb(use.syncFile)}) in a hidden app folder of your own Google Drive; fixtures are never uploaded.`),
      h('button', { class: 'google', onclick: connect }, googleLogo(), 'Sign in with Google'),
      ds.error ? h('p', { class: 'err', style: { marginTop: '12px', marginBottom: 0 } }, ds.error) : null));
  } else {
    const status = ds.needsToken ? 'Sign-in expired: reconnect to sync' : ds.busy ? 'Syncing…' : ds.error ? ds.error : `Synced ${ago(ds.lastSync)}`;
    main.append(h('div', { class: 'list' },
      h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('cloud')),
        h('div', { class: 'body' }, h('div', { class: 'title' }, ds.email), h('div', { class: `desc ${ds.error || ds.needsToken ? 'err' : ''}` }, status)),
        ds.needsToken ? h('button', { class: 'btn filled small', onclick: connect }, 'Reconnect') : h('button', { class: `icon-btn ghost ${ds.busy ? 'spin' : ''}`, title: 'Sync now', onclick: () => Drive.sync() }, icon('sync'))),
      h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('storage')),
        h('div', { class: 'body' }, h('div', { class: 'title' }, 'In your Google Drive'), h('div', { class: 'desc' }, `${kb(ds.size || use.syncFile)} in Regista's hidden app folder`))),
      h('div', { class: 'item' }, h('div', { class: 'body' }, h('div', { class: 'desc' }, "Signing out keeps your choices in this browser and in Drive.")),
        h('button', { class: 'btn outline small', onclick: () => { Drive.signOut(); toast('Signed out'); } }, 'Sign out'))));
  }

  // Reminders
  const sw = (label, desc, val, onchange, ic) => h('label', { class: 'item click' }, ic ? h('div', { class: 'ic' }, icon(ic)) : null,
    h('div', { class: 'body' }, h('div', { class: 'title' }, label), desc ? h('div', { class: 'desc' }, desc) : null),
    h('span', { class: 'switch' }, h('input', { type: 'checkbox', checked: val, onchange: (e) => onchange(e.target.checked) }), h('span', { class: 'track' }), h('span', { class: 'thumb' })));
  main.append(h('div', { class: 'section-title' }, 'Reminders'));
  main.append(h('p', { class: 'hint', style: { margin: '0 0 10px 4px' } }, 'Used by your phone, calendar files from this site, and notifications while this tab is open.'));
  main.append(h('div', { class: 'list' },
    sw('A day before', null, st.leadDay, (v) => Store.updateSettings({ leadDay: v }), 'bell'),
    sw('An hour before', null, st.leadHour, (v) => Store.updateSettings({ leadHour: v })),
    sw('5 minutes before', null, st.leadFive, (v) => Store.updateSettings({ leadFive: v })),
    'Notification' in window ? sw('Notifications in this browser', Notification.permission === 'denied' ? 'Blocked in your browser settings' : 'While a Regista tab is open', s.local.notify && Notification.permission !== 'denied', async (v) => {
      if (v && Notification.permission !== 'granted') await Notification.requestPermission();
      Store.updateLocal({ notify: v && Notification.permission === 'granted' });
      scheduleNotifications();
    }) : null,
    h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('calendar')), h('div', { class: 'body' }, h('div', { class: 'title' }, 'Look ahead'), h('div', { class: 'desc' }, 'How far ahead to fetch fixtures')),
      h('select', { class: 'sel', onchange: (e) => { Store.updateSettings({ lookAheadDays: Number(e.target.value) }); refresh(); } }, Store.LOOK_AHEAD.map(([v, l]) => h('option', { value: v, selected: v === st.lookAheadDays }, l))))));

  // Look
  main.append(h('div', { class: 'section-title' }, 'Look'));
  main.append(h('div', { class: 'list' },
    h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('palette')), h('div', { class: 'body' }, h('div', { class: 'title' }, 'Theme')),
      h('div', { class: 'seg' }, [['system', 'System'], ['light', 'Light'], ['dark', 'Dark']].map(([v, l]) => h('button', { class: s.local.theme === v ? 'on' : '', onclick: () => Store.updateLocal({ theme: v }) }, l)))),
    document.documentElement.dataset.theme === 'dark' ? sw('Pure black', 'Black background in dark theme', s.local.pureBlack, (v) => Store.updateLocal({ pureBlack: v })) : null));

  // Data
  main.append(h('div', { class: 'section-title' }, 'Data'));
  const tokenInput = h('input', { class: 'field', id: 'fdtoken', type: 'password', placeholder: 'football-data.org token', value: st.fdToken, autocomplete: 'off', onchange: (e) => Store.updateSettings({ fdToken: e.target.value.trim() }) });
  main.append(h('div', { class: 'list' },
    h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('data')), h('div', { class: 'body' }, h('div', { class: 'title' }, 'Fixtures source'),
      h('div', { class: 'desc' }, st.source === 'AUTO' ? (st.fdToken ? 'ESPN, falling back to football-data.org' : 'Automatic: ESPN (add a token to enable the fallback)') : st.source === 'ESPN' ? 'No key, every competition' : 'Official API, top leagues + Champions League')),
      h('select', { class: 'sel', onchange: (e) => { Store.updateSettings({ source: e.target.value }); refresh(); } }, Object.entries(Store.SOURCES).map(([v, l]) => h('option', { value: v, selected: v === st.source }, l)))),
    st.source !== 'ESPN' ? h('div', { class: 'item', style: { flexWrap: 'wrap' } }, h('div', { class: 'body', style: { flexBasis: '100%' } }, h('div', { class: 'title' }, 'Token'),
      h('div', { class: 'desc' }, st.fdToken ? 'Set' : 'Not set: the fallback needs a free token', ' · ', h('a', { href: 'https://www.football-data.org/client/register', target: '_blank', rel: 'noopener' }, 'Get a free token'))), tokenInput) : null,
    h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('refresh')), h('div', { class: 'body' }, h('div', { class: 'title' }, 'Update now'),
      h('div', { class: `desc ${s.sync.error ? 'err' : ''}` }, s.syncing ? 'Updating…' : s.sync.error ? s.sync.error : s.sync.at ? `${s.sync.count} fixtures from ${s.sync.source}, ${ago(s.sync.at)}` : 'Never')),
      h('button', { class: `icon-btn ghost ${s.syncing ? 'spin' : ''}`, onclick: () => refresh() }, icon('refresh')))));

  // Storage
  main.append(h('div', { class: 'section-title' }, 'Storage'));
  main.append(h('div', { class: 'list' },
    h('div', { class: 'item' }, h('div', { class: 'ic' }, icon('storage')), h('div', { class: 'body' }, h('div', { class: 'title' }, `${kb(use.total)} in this browser`),
      h('div', { class: 'desc', style: { whiteSpace: 'normal' } }, `Fixtures ${kb(use.fixtures)} · team list ${kb(use.teams)} · ratings ${kb(use.ratings)} · your choices ${kb(use.choices)}`))),
    h('div', { class: 'item' }, h('div', { class: 'body' }, h('div', { class: 'desc' }, 'Clearing removes everything Regista keeps in this browser' + (ds.email ? ' (Drive keeps your choices)' : '') + '.')),
      h('button', { class: 'btn outline small', onclick: () => dialog((close) => [h('h2', {}, 'Clear this browser?'),
        h('p', {}, ds.email ? 'Fixtures, teams and your choices are removed here; signing in again brings your choices back from Drive.' : "Your follows, big teams and settings are only in this browser, so they'll be gone."),
        h('div', { class: 'actions' }, h('button', { class: 'btn text', onclick: close }, 'Cancel'), h('button', { class: 'btn filled', onclick: () => { Drive.signOut(); Store.clearAll(); } }, 'Clear'))]) }, 'Clear'))));

  // About
  main.append(h('div', { class: 'section-title' }, 'About'));
  main.append(h('div', { class: 'list' },
    h('a', { class: 'item click', href: 'https://github.com/savar95x/regista/releases/latest', target: '_blank', rel: 'noopener', style: { color: 'inherit', textDecoration: 'none' } }, h('div', { class: 'ic' }, icon('phone')),
      h('div', { class: 'body' }, h('div', { class: 'title' }, 'Regista for Android'), h('div', { class: 'desc' }, 'Reminders a day, an hour and 5 minutes before kick-off'))),
    h('a', { class: 'item click', href: 'https://github.com/savar95x/regista/tree/main/web', target: '_blank', rel: 'noopener', style: { color: 'inherit', textDecoration: 'none' } }, h('div', { class: 'ic' }, icon('code')),
      h('div', { class: 'body' }, h('div', { class: 'title' }, 'Source code'), h('div', { class: 'desc' }, 'Fixtures from ESPN and football-data.org, ratings from Club Elo and eloratings.net'))),
    h('div', { class: 'item keys' }, h('div', { class: 'ic' }, icon('info')), h('div', { class: 'body' }, h('div', { class: 'title' }, 'Keyboard'),
      h('div', { class: 'desc' }, h('kbd', {}, '1'), ' ', h('kbd', {}, '2'), ' ', h('kbd', {}, '3'), ' pages · ', h('kbd', {}, '/'), ' find a team · ', h('kbd', {}, 'R'), ' update')))));
}

// ---------- actions ----------

async function connect() {
  try {
    await Drive.connect();
    toast(Drive.state.error ? Drive.state.error : `Synced with ${Drive.state.email}`);
  } catch (e) {
    Drive.state.error = e.message;
    toast(e.message);
    rerender();
  }
}

async function refresh() {
  const err = await Store.refresh();
  if (err) toast(err);
  scheduleNotifications();
}

// ---------- notifications while the tab is open ----------

let timers = [];
function scheduleNotifications() {
  timers.forEach(clearTimeout);
  timers = [];
  if (!s.local.notify || !('Notification' in window) || Notification.permission !== 'granted') return;
  const now = Date.now();
  const sent = new Set(JSON.parse(sessionStorage.getItem('regista.notified') || '[]'));
  for (const { match: m, reasons } of Store.upNext()) {
    if (s.muted.includes(m.id) || m.timeTbd) continue;
    for (const l of leadList()) {
      const at = m.kickoff - l.min * 60000;
      const id = `${m.id}:${l.min}`;
      if (at < now - 60000 || at - now > 24 * 3600000 || sent.has(id)) continue;
      timers.push(setTimeout(() => {
        sent.add(id);
        sessionStorage.setItem('regista.notified', JSON.stringify([...sent]));
        const n = new Notification(`${tname(m.home)} v ${tname(m.away)}`, {
          body: `${l.min === 5 ? 'Kick-off in 5 minutes' : l.min === 60 ? 'Kick-off in an hour' : `Tomorrow at ${fmtTime.format(m.kickoff)}`} · ${reasons[0].label}`,
          icon: 'icon-512.png', tag: m.id,
        });
        n.onclick = () => { window.focus(); n.close(); };
      }, Math.max(0, at - now)));
    }
  }
}

// ---------- keyboard ----------

document.addEventListener('keydown', (e) => {
  if (e.metaKey || e.ctrlKey || e.altKey || document.querySelector('dialog[open]')) return;
  const typing = /^(INPUT|SELECT|TEXTAREA)$/.test(document.activeElement?.tagName);
  if (typing) { if (e.key === 'Escape') document.activeElement.blur(); return; }
  if (e.key >= '1' && e.key <= '3') go(TABS[Number(e.key) - 1].id);
  else if (e.key === 'r' || e.key === 'R') refresh();
  else if (e.key === '/') { e.preventDefault(); if (route() !== 'following') go('following'); setTimeout(() => document.getElementById('q')?.focus(), 30); }
});

// ---------- start ----------

Store.onChange((what) => {
  if (what === 'progress') {
    const bar = document.querySelector('.progress div');
    if (bar) { bar.style.width = `${Math.round(s.progress * 100)}%`; return; }
  }
  if (['follows', 'big', 'muted', 'settings', 'merged', 'synced'].includes(what)) scheduleNotifications();
  rerender();
});
Drive.onState(rerender);
render();
Store.syncIfStale();
scheduleNotifications();
if (Drive.connected()) Drive.sync();
setInterval(() => { if (document.visibilityState === 'visible') { Store.syncIfStale(); rerender(); } }, 5 * 60000);
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') { Store.syncIfStale(); rerender(); } });

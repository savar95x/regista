// Regista on the web: Up next, Results, Following and Settings, plus the match, league and "big" pages, in the
// Android app's family (Barlow, the whistle's lime and olive) but laid out as a website: a sidebar on wide screens,
// a top bar and tabs on phones, fixture rows that use the width. Plain DOM, re-rendered on every change, no motion.

import * as Store from './store.js?v=8';
import * as Drive from './drive.js?v=8';
import * as Src from './sources.js?v=8';
import * as Comps from './comps.js?v=8';
import * as Sheets from './lineups.js?v=8';
import * as Tables from './tables.js?v=8';
import { key } from './rules.js?v=8';
import { canonical, norm } from './names.js?v=8';

const { s } = Store;
const $app = document.getElementById('app');

// ---------- tiny DOM helper ----------

const SVG = new Set(['svg', 'path', 'rect', 'circle', 'line', 'g']);
function h(tag, props, ...kids) {
  const svg = SVG.has(tag);
  const el = svg ? document.createElementNS('http://www.w3.org/2000/svg', tag) : document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v == null || v === false) continue;
    if (k === 'class') el.setAttribute('class', v);
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'style' && typeof v === 'object') Object.assign(el.style, v);
    else if (!svg && k in el) el[k] = v;
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const c of kids.flat(Infinity)) if (c != null && c !== false) el.append(c instanceof Node ? c : String(c));
  return el;
}

// Material Symbols (rounded), 24px grid.
const P = {
  event: 'M5 22q-.825 0-1.412-.587T3 20V6q0-.825.588-1.412T5 4h1V3q0-.425.288-.712T7 2t.713.288T8 3v1h8V3q0-.425.288-.712T17 2t.713.288T18 3v1h1q.825 0 1.413.588T21 6v14q0 .825-.587 1.413T19 22zm0-2h14V10H5zm0-12h14V6H5zm0 0V6zm10 10q-.825 0-1.412-.587T13 16t.588-1.412T15 14t1.413.588T17 16t-.587 1.413T15 18',
  scoreboard: 'M17.5 13.5H16v-3h1.5zM20 4h-3V3q0-.425-.288-.712T16 2t-.712.288T15 3v1H9V3q0-.425-.288-.712T8 2t-.712.288T7 3v1H4q-.825 0-1.412.588T2 6v12q0 .825.588 1.413T4 20h16q.825 0 1.413-.587T22 18V6q0-.825-.587-1.412T20 4M9.5 11.5q0 .425-.288.713T8.5 12.5h-2v1h2.25q.325 0 .538.213t.212.537t-.213.538T8.75 15H5.75q-.325 0-.537-.213T5 14.25V12.5q0-.425.288-.712T6 11.5h2v-1H5.75q-.325 0-.537-.213T5 9.75t.213-.537T5.75 9H8.5q.425 0 .713.288T9.5 10zm3.25 6.5h-1.5v-1.5h1.5zm0-3.5h-1.5V13h1.5zm0-3.5h-1.5V9.5h1.5zm0-3.5h-1.5V6h1.5zM19 14.5q0 .425-.288.713T18 15.5h-2.5q-.425 0-.712-.288T14.5 14.5v-5q0-.425.288-.712T15.5 8.5H18q.425 0 .713.288T19 9.5z',
  star: 'm8.85 16.825l3.15-1.9l3.15 1.925l-.825-3.6l2.775-2.4l-3.65-.325l-1.45-3.4l-1.45 3.375l-3.65.325l2.775 2.425zM12 17.275l-4.15 2.5q-.275.175-.575.15t-.525-.2t-.35-.437t-.05-.588l1.1-4.725L3.775 10.8q-.25-.225-.312-.513t.037-.562t.3-.45t.55-.225l4.85-.425l1.875-4.45q.125-.3.388-.45t.537-.15t.537.15t.388.45l1.875 4.45l4.85.425q.35.05.55.225t.3.45t.038.563t-.313.512l-3.675 3.175l1.1 4.725q.075.325-.05.588t-.35.437t-.525.2t-.575-.15z',
  starfill: 'm12 17.275l-4.15 2.5q-.275.175-.575.15t-.525-.2t-.35-.437t-.05-.588l1.1-4.725L3.775 10.8q-.25-.225-.312-.513t.037-.562t.3-.45t.55-.225l4.85-.425l1.875-4.45q.125-.3.388-.45t.537-.15t.537.15t.388.45l1.875 4.45l4.85.425q.35.05.55.225t.3.45t.038.563t-.313.512l-3.675 3.175l1.1 4.725q.075.325-.05.588t-.35.437t-.525.2t-.575-.15z',
  settings: 'M10.825 22q-.675 0-1.162-.45t-.588-1.1L8.85 18.8q-.325-.125-.612-.3t-.563-.375l-1.55.65q-.625.275-1.25.05t-.975-.8l-1.175-2.05q-.35-.575-.2-1.225t.675-1.075l1.325-1Q4.5 12.5 4.5 12.338v-.675q0-.163.025-.338l-1.325-1Q2.675 9.9 2.525 9.25t.2-1.225L3.9 5.975q.35-.575.975-.8t1.25.05l1.55.65q.275-.2.575-.375t.6-.3l.225-1.65q.075-.65.563-1.1T10.825 2h2.35q.675 0 1.163.45t.587 1.1l.225 1.65q.325.125.613.3t.562.375l1.55-.65q.625-.275 1.25-.05t.975.8l1.175 2.05q.35.575.2 1.225t-.675 1.075l-1.325 1q.025.175.025.338v.674q0 .163-.05.338l1.325 1q.525.425.675 1.075t-.2 1.225l-1.2 2.05q-.35.575-.975.8t-1.25-.05l-1.5-.65q-.275.2-.575.375t-.6.3l-.225 1.65q-.075.65-.562 1.1T13.175 22zm1.225-6.5q1.45 0 2.475-1.025T15.55 12t-1.025-2.475T12.05 8.5q-1.475 0-2.488 1.025T8.55 12t1.013 2.475T12.05 15.5',
  bell: 'M5 19q-.425 0-.712-.288T4 18t.288-.712T5 17h1v-7q0-2.075 1.25-3.687T10.5 4.2v-.7q0-.625.438-1.062T12 2t1.063.438T13.5 3.5v.7q2 .5 3.25 2.113T18 10v7h1q.425 0 .713.288T20 18t-.288.713T19 19zm7 3q-.825 0-1.412-.587T10 20h4q0 .825-.587 1.413T12 22',
  belloff: 'M17.35 16.5L8.1 7.25q.475-.425 1.088-.75t1.312-.5v-.5q0-.625.438-1.062T12 4t1.063.438T13.5 5.5v.5q2 .5 3.25 2.113T18 11.8zM12 22q-.825 0-1.412-.587T10 20h4q0 .825-.587 1.413T12 22M5 19q-.425 0-.712-.288T4 18t.288-.712T5 17h1v-6.2q0-.4.05-.8t.15-.8L2.1 5.1q-.275-.275-.275-.7t.275-.7t.7-.275t.7.275l17 17q.275.275.275.7t-.275.7t-.7.275t-.7-.275L16.15 19z',
  refresh: 'M12 20q-3.35 0-5.675-2.325T4 12t2.325-5.675T12 4q1.725 0 3.3.712T18 6.75V5q0-.425.288-.712T19 4t.713.288T20 5v5q0 .425-.288.713T19 11h-5q-.425 0-.712-.288T13 10t.288-.712T14 9h3.2q-.8-1.4-2.187-2.2T12 6Q9.5 6 7.75 7.75T6 12t1.75 4.25T12 18q1.7 0 3.113-.862t2.187-2.313q.2-.35.563-.487t.737-.013q.4.125.575.525t-.025.75q-1.025 2-2.925 3.2T12 20',
  search: 'M9.5 16q-2.725 0-4.612-1.888T3 9.5t1.888-4.612T9.5 3t4.613 1.888T16 9.5q0 1.1-.35 2.075T14.7 13.3l5.6 5.6q.275.275.275.7t-.275.7t-.7.275t-.7-.275l-5.6-5.6q-.75.6-1.725.95T9.5 16m0-2q1.875 0 3.188-1.312T14 9.5t-1.312-3.187T9.5 5T6.313 6.313T5 9.5t1.313 3.188T9.5 14',
  close: 'm12 13.4l-4.9 4.9q-.275.275-.7.275t-.7-.275t-.275-.7t.275-.7l4.9-4.9l-4.9-4.9q-.275-.275-.275-.7t.275-.7t.7-.275t.7.275l4.9 4.9l4.9-4.9q.275-.275.7-.275t.7.275t.275.7t-.275.7L13.4 12l4.9 4.9q.275.275.275.7t-.275.7t-.7.275t-.7-.275z',
  add: 'M11 13H6q-.425 0-.712-.288T5 12t.288-.712T6 11h5V6q0-.425.288-.712T12 5t.713.288T13 6v5h5q.425 0 .713.288T19 12t-.288.713T18 13h-5v5q0 .425-.288.713T12 19t-.712-.288T11 18z',
  check: 'm9.55 15.15l8.475-8.475q.3-.3.7-.3t.7.3t.3.713t-.3.712l-9.175 9.2q-.3.3-.7.3t-.7-.3L4.55 13q-.3-.3-.288-.712t.313-.713t.713-.3t.712.3z',
  download: 'M12 15.575q-.2 0-.375-.062T11.3 15.3l-3.6-3.6q-.3-.3-.288-.7t.288-.7q.3-.3.713-.312t.712.287L11 12.15V5q0-.425.288-.712T12 4t.713.288T13 5v7.15l1.875-1.875q.3-.3.713-.288t.712.313q.275.3.288.7t-.288.7l-3.6 3.6q-.15.15-.325.213t-.375.062M6 20q-.825 0-1.412-.587T4 18v-2q0-.425.288-.712T5 15t.713.288T6 16v2h12v-2q0-.425.288-.712T19 15t.713.288T20 16v2q0 .825-.587 1.413T18 20z',
  calendar: 'M12 14q-.425 0-.712-.288T11 13t.288-.712T12 12t.713.288T13 13t-.288.713T12 14m-4 0q-.425 0-.712-.288T7 13t.288-.712T8 12t.713.288T9 13t-.288.713T8 14m8 0q-.425 0-.712-.288T15 13t.288-.712T16 12t.713.288T17 13t-.288.713T16 14m-4 4q-.425 0-.712-.288T11 17t.288-.712T12 16t.713.288T13 17t-.288.713T12 18m-4 0q-.425 0-.712-.288T7 17t.288-.712T8 16t.713.288T9 17t-.288.713T8 18m8 0q-.425 0-.712-.288T15 17t.288-.712T16 16t.713.288T17 17t-.288.713T16 18M5 22q-.825 0-1.412-.587T3 20V6q0-.825.588-1.412T5 4h1V3q0-.425.288-.712T7 2t.713.288T8 3v1h8V3q0-.425.288-.712T17 2t.713.288T18 3v1h1q.825 0 1.413.588T21 6v14q0 .825-.587 1.413T19 22zm0-2h14V10H5z',
  trophy: 'M7 21q-.425 0-.712-.288T6 20t.288-.712T7 19h4v-3.1q-1.225-.275-2.187-1.037T7.4 12.95q-1.875-.225-3.137-1.637T3 8V7q0-.825.588-1.412T5 5h2q0-.825.588-1.412T9 3h6q.825 0 1.413.588T17 5h2q.825 0 1.413.588T21 7v1q0 1.9-1.263 3.313T16.6 12.95q-.45 1.15-1.412 1.913T13 15.9V19h4q.425 0 .713.288T18 20t-.288.713T17 21zm0-10.2V7H5v1q0 .95.55 1.713T7 10.8m10 0q.9-.325 1.45-1.088T19 8V7h-2z',
  palette: 'M12 22q-2.05 0-3.875-.788t-3.187-2.15t-2.15-3.187T2 12q0-2.075.813-3.9t2.2-3.175T8.25 2.788T12.2 2q2 0 3.775.688t3.113 1.9t2.125 2.875T22 11.05q0 2.875-1.75 4.413T16 17h-1.85q-.225 0-.312.125t-.088.275q0 .3.375.863t.375 1.287q0 1.25-.687 1.85T12 22m-5.5-9q.65 0 1.075-.425T8 11.5t-.425-1.075T6.5 10t-1.075.425T5 11.5t.425 1.075T6.5 13m3-4q.65 0 1.075-.425T11 7.5t-.425-1.075T9.5 6t-1.075.425T8 7.5t.425 1.075T9.5 9m5 0q.65 0 1.075-.425T16 7.5t-.425-1.075T14.5 6t-1.075.425T13 7.5t.425 1.075T14.5 9m3 4q.65 0 1.075-.425T19 11.5t-.425-1.075T17.5 10t-1.075.425T16 11.5t.425 1.075T17.5 13',
  data: 'M12 21q-3.775 0-6.387-1.162T3 17V7q0-1.65 2.638-2.825T12 3t6.363 1.175T21 7v10q0 1.675-2.613 2.838T12 21m0-11.975q2.225 0 4.475-.638T19 7.025q-.275-.725-2.512-1.375T12 5q-2.275 0-4.462.638T5 7.025q.35.75 2.538 1.375T12 9.025',
  key: 'M7 14q-.825 0-1.412-.587T5 12t.588-1.412T7 10t1.413.588T9 12t-.587 1.413T7 14m0 4q-2.5 0-4.25-1.75T1 12t1.75-4.25T7 6q1.675 0 3.038.825T12.2 9h8.375q.2 0 .388.075t.337.225l2 2q.15.15.212.325t.063.375t-.063.375t-.212.325l-3.175 3.175q-.125.125-.3.2t-.35.1t-.35-.05t-.325-.175L17.5 15l-1.425 1.075q-.125.1-.275.15t-.3.05t-.313-.05t-.287-.15L13.375 15H12.2q-.8 1.35-2.163 2.175T7 18',
  person: 'M12 12q-1.65 0-2.825-1.175T8 8t1.175-2.825T12 4t2.825 1.175T16 8t-1.175 2.825T12 12m-8 6v-.8q0-.85.438-1.562T5.6 14.55q1.55-.775 3.15-1.162T12 13t3.25.388t3.15 1.162q.725.375 1.163 1.088T20 17.2v.8q0 .825-.587 1.413T18 20H6q-.825 0-1.412-.587T4 18',
  storage: 'M5 20q-.825 0-1.412-.587T3 18v-2q0-.825.588-1.412T5 14h14q.825 0 1.413.588T21 16v2q0 .825-.587 1.413T19 20zm2-2.5q.425 0 .713-.288T8 16.5t-.288-.712T7 15.5t-.712.288T6 16.5t.288.713T7 17.5M5 10q-.825 0-1.412-.587T3 8V6q0-.825.588-1.412T5 4h14q.825 0 1.413.588T21 6v2q0 .825-.587 1.413T19 10zm2-2.5q.425 0 .713-.288T8 6.5t-.288-.712T7 5.5t-.712.288T6 6.5t.288.713T7 7.5',
  cloud: 'M6.5 20q-2.275 0-3.887-1.575T1 14.575q0-1.95 1.175-3.475T5.25 9.15q.625-2.3 2.5-3.725T12 4q2.925 0 4.963 2.038T19 11q1.725.2 2.863 1.488T23 15.5q0 1.875-1.312 3.188T18.5 20z',
  sync: 'M5.025 14.85q-.275-.7-.4-1.425T4.5 12q0-3.15 2.175-5.312T12 4.525V3.1q0-.35.313-.462t.562.112l2.6 2.6q.3.3.3.7t-.3.7l-2.6 2.6q-.25.225-.562.113T12 9.025V7.5q-1.875 0-3.187 1.313T7.5 12q0 .45.063.9t.212.875q.1.275.088.563t-.188.512q-.35.425-.887.363t-.763-.563ZM12 21.475l-2.575-2.6q-.3-.3-.3-.7t.3-.7l2.6-2.6q.25-.225.563-.112t.312.462V16.5q1.875 0 3.188-1.312T16.5 12q0-.45-.062-.9t-.213-.875q-.1-.275-.088-.562t.188-.513q.35-.425.888-.363t.762.563q.275.7.4 1.425T18.5 12q0 3.15-2.175 5.313T12 19.475V20.9q0 .35-.312.463t-.563-.113z',
  phone: 'M7 23q-.825 0-1.412-.587T5 21V3q0-.825.588-1.412T7 1h10q.825 0 1.413.588T19 3v18q0 .825-.587 1.413T17 23zm0-5v3h10v-3zm5 2.5q.425 0 .713-.288T13 19.5t-.288-.712T12 18.5t-.712.288T11 19.5t.288.713t.712.287M7 16h10V6H7z',
  code: 'm9.4 16.6L4.8 12l4.6-4.6L8 6l-6 6l6 6zm5.2 0l4.6-4.6l-4.6-4.6L16 6l6 6l-6 6z',
  info: 'M12 17q.425 0 .713-.288T13 16v-4q0-.425-.288-.712T12 11t-.712.288T11 12v4q0 .425.288.713T12 17m0-8q.425 0 .713-.288T13 8t-.288-.712T12 7t-.712.288T11 8t.288.713T12 9m0 13q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2t3.9.788t3.175 2.137T21.213 8.1T22 12t-.788 3.9t-2.137 3.175t-3.175 2.138T12 22',
  keyboard: 'M4 19q-.825 0-1.412-.587T2 17V7q0-.825.588-1.412T4 5h16q.825 0 1.413.588T22 7v10q0 .825-.587 1.413T20 19zm5-3h6q.425 0 .713-.288T16 15t-.288-.712T15 14H9q-.425 0-.712.288T8 15t.288.713T9 16m-4-3h2v-2H5zm3 0h2v-2H8zm3 0h2v-2h-2zm3 0h2v-2h-2zm3 0h2v-2h-2zM5 10h2V8H5zm3 0h2V8H8zm3 0h2V8h-2zm3 0h2V8h-2zm3 0h2V8h-2z',
  back: 'm7.825 13l4.9 4.9q.3.3.288.7t-.313.7q-.3.275-.7.288t-.7-.288l-6.6-6.6q-.15-.15-.213-.325T4.425 12t.063-.375t.212-.325l6.6-6.6q.275-.275.688-.275t.712.275q.3.3.3.713t-.3.712L7.825 11H19q.425 0 .713.288T20 12t-.288.713T19 13z',
  chevron: 'M12.6 12L8.7 8.1q-.275-.275-.275-.7t.275-.7t.7-.275t.7.275l4.6 4.6q.15.15.213.325t.062.375t-.062.375t-.213.325l-4.6 4.6q-.275.275-.7.275t-.7-.275t-.275-.7t.275-.7z',
  open: 'M5 21q-.825 0-1.412-.587T3 19V5q0-.825.588-1.412T5 3h6q.425 0 .713.288T12 4t-.288.713T11 5H5v14h14v-6q0-.425.288-.712T20 12t.713.288T21 13v6q0 .825-.587 1.413T19 21zM19 6.4L10.4 15q-.275.275-.7.275T9 15t-.275-.7t.275-.7L17.6 5H15q-.425 0-.712-.288T14 4t.288-.712T15 3h5q.425 0 .713.288T21 4v5q0 .425-.288.713T20 10t-.712-.288T19 9z',
  up: 'M11 7.825L6.1 12.7q-.3.3-.712.3t-.713-.3t-.3-.712t.3-.713l6.6-6.6q.15-.15.325-.212T12 4.4t.375.063t.325.212l6.6 6.6q.3.3.3.712t-.3.713t-.712.3t-.713-.3L13 7.825V19q0 .425-.288.713T12 20t-.712-.288T11 19z',
  down: 'M11 16.175V5q0-.425.288-.712T12 4t.713.288T13 5v11.175l4.9-4.875q.3-.3.7-.3t.7.3t.3.713t-.3.712l-6.6 6.6q-.15.15-.325.213T12 19.6t-.375-.062t-.325-.213l-6.6-6.6q-.3-.3-.3-.712t.3-.713t.713-.3t.712.3z',
  leaderboard: 'M7.5 21H2V9h5.5zm7.25-18h-5.5v18h5.5zM22 11h-5.5v10H22z',
  trending: 'M16 6l2.29 2.29l-4.88 4.88l-4-4L2 16.59L3.41 18l6-6l4 4l6.3-6.29L22 12V6z',
  flame: 'M12 22q-3.35 0-5.675-2.325T4 14q0-2.85 1.7-5.475T10.375 4.1q.55-.3 1.088.013T12 5.05v.75q0 .85.588 1.438t1.437.587q.425 0 .813-.187t.687-.538q.2-.25.513-.312t.587.137Q18.2 8 19.1 9.9T20 14q0 3.35-2.325 5.675T12 22m0-2q.85 0 1.425-.575T14 18q0-.475-.187-.9t-.538-.775L12 15.1l-1.275 1.225q-.35.35-.537.775T10 18q0 .85.575 1.425T12 20',
  tree: 'M15 21v-3h-4V8H9v3H2V3h7v3h6V3h7v8h-7V8h-2v8h2v-3h7v8z',
  shield: 'M12 22q-3.475-.875-5.737-3.988T4 11.1V5l8-3l8 3v6.1q0 3.8-2.262 6.913T12 22',
  globe: 'M12 22q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2t3.9.788t3.175 2.137T21.213 8.1T22 12t-.788 3.9t-2.137 3.175t-3.175 2.138T12 22m-1-2.05V18q-.825 0-1.412-.587T9 16v-1l-4.8-4.8q-.075.45-.137.9T4 12q0 3.025 1.988 5.3T11 19.95m6.9-2.55q1.025-1.125 1.563-2.512T20 12q0-2.45-1.362-4.475T15 4.6V5q0 .825-.587 1.413T13 7h-2v2q0 .425-.288.713T10 10H8v2h6q.425 0 .713.288T15 13v3h1q.65 0 1.175.388T17.9 17.4',
  contrast: 'M12 22q-2.075 0-3.9-.788t-3.175-2.137T2.788 15.9T2 12t.788-3.9t2.137-3.175T8.1 2.788T12 2t3.9.788t3.175 2.137T21.213 8.1T22 12t-.788 3.9t-2.137 3.175t-3.175 2.138T12 22m1-2.075q2.975-.375 4.988-2.613T20 12t-2.013-5.312T13 4.075z',
  logout: 'M5 21q-.825 0-1.412-.587T3 19V5q0-.825.588-1.412T5 3h6q.425 0 .713.288T12 4t-.288.713T11 5H5v14h6q.425 0 .713.288T12 20t-.288.713T11 21zm12.175-8H10q-.425 0-.712-.288T9 12t.288-.712T10 11h7.175L15.3 9.125q-.275-.275-.275-.675t.275-.7t.7-.313t.725.288L20.3 11.3q.3.3.3.7t-.3.7l-3.575 3.575q-.3.3-.712.288t-.713-.313q-.275-.3-.262-.712t.287-.688z',
  trash: 'M7 21q-.825 0-1.412-.587T5 19V6q-.425 0-.712-.288T4 5t.288-.712T5 4h4q0-.425.288-.712T10 3h4q.425 0 .713.288T15 4h4q.425 0 .713.288T20 5t-.288.713T19 6v13q0 .825-.587 1.413T17 21zm3-4q.425 0 .713-.288T11 16V9q0-.425-.288-.712T10 8t-.712.288T9 9v7q0 .425.288.713T10 17m4 0q.425 0 .713-.288T15 16V9q0-.425-.288-.712T14 8t-.712.288T13 9v7q0 .425.288.713T14 17',
  tab: 'M4 21q-.825 0-1.412-.587T2 19V5q0-.825.588-1.412T4 3h16q.825 0 1.413.588T22 5v14q0 .825-.587 1.413T20 21zm0-2h16V9H4z',
  ball: 'M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10s10-4.48 10-10S17.52 2 12 2m1 3.3l1.35-.95a8.01 8.01 0 0 1 4.38 3.34l-.39 1.34l-1.35.46L13 6.7zm-3.35-.95L11 5.3v1.4L7.01 9.49l-1.35-.46l-.39-1.34a8.1 8.1 0 0 1 4.38-3.34M7.08 17.11l-1.14.1A7.94 7.94 0 0 1 4 12c0-.12.01-.23.02-.35l1-.73l1.38.48l1.46 4.34zm7.42 2.48c-.79.26-1.63.41-2.5.41s-1.71-.15-2.5-.41l-.69-1.49l.64-1.1h5.11l.64 1.11zM14.27 15H9.73l-1.35-4.02L12 8.44l3.63 2.54zm3.79 2.21l-1.14-.1l-.79-1.37l1.46-4.34l1.39-.47l1 .73c.01.11.02.22.02.34c0 1.99-.73 3.81-1.94 5.21',
};
const icon = (name, cls) => h('svg', { viewBox: '0 0 24 24', fill: 'currentColor', class: cls, 'aria-hidden': 'true' }, h('path', { d: P[name] }));
const googleLogo = () => {
  const svg = h('svg', { viewBox: '0 0 48 48', class: 'g' });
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
const cap = (x) => x.charAt(0).toUpperCase() + x.slice(1);

function dayHeader(t, now = Date.now()) {
  const d = daysBetween(now, t);
  return d === 0 ? 'Today' : d === 1 ? 'Tomorrow' : d === -1 ? 'Yesterday' : fmtDayLong.format(t);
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
  const d = Math.floor(min / 1440);
  return `in ${d} day${d === 1 ? '' : 's'}`;
}
function ago(t, now = Date.now()) {
  if (!t) return 'never';
  const min = Math.floor((now - t) / 60000);
  return min < 1 ? 'just now' : min < 60 ? `${min} min ago` : min < 1440 ? `${Math.floor(min / 60)} h ago` : `${Math.floor(min / 1440)} d ago`;
}
const kb = (b) => (b < 1024 ? `${b} bytes` : b < 1024 * 1024 ? `${(b / 1024).toFixed(b < 10240 ? 1 : 0)} KB` : `${(b / 1048576).toFixed(1)} MB`);
const tname = (t) => t.short || t.name;
const plural = (n, w) => `${n} ${w}${n === 1 ? '' : 's'}`;

// ---------- crests ----------

function crest(t, size = '') {
  const url = Store.logoFor(t);
  const mono = () => h('span', { class: `crest mono ${size}`, title: t.name }, (t.abbr || t.name.replace(/[^A-Za-z ]/g, '').split(/\s+/).filter(Boolean).map((w) => w[0]).join('').slice(0, 3) || '?').toUpperCase());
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
const isDark = () => s.local.theme === 'dark' || (s.local.theme !== 'light' && mq.matches);
function applyTheme() {
  const dark = isDark();
  document.documentElement.dataset.theme = dark ? 'dark' : 'light';
  if (dark && s.local.pureBlack) document.documentElement.dataset.black = '1'; else delete document.documentElement.dataset.black;
  const bg = getComputedStyle(document.documentElement).getPropertyValue('--bg').trim();
  document.querySelectorAll('meta[name=theme-color]').forEach((m) => m.setAttribute('content', bg));
}
mq.addEventListener('change', () => rerender());
// The pitch lies on its side when there's room for it.
const wide = matchMedia('(min-width: 800px)');
wide.addEventListener('change', () => { if (route().page === 'match') rerender(); });

// ---------- routing ----------

const TABS = [
  { id: 'up-next', label: 'Up next', icon: 'event' },
  { id: 'results', label: 'Results', icon: 'scoreboard' },
  { id: 'following', label: 'Following', icon: 'star', on: 'starfill' },
  { id: 'settings', label: 'Settings', icon: 'settings' },
];
const PARENT = { leagues: 'following', league: 'following', big: 'following' };

function route() {
  const [page, ...rest] = location.hash.replace(/^#\/?/, '').split('/');
  const arg = decodeURIComponent(rest.join('/'));
  if (['up-next', 'results', 'following', 'settings', 'leagues', 'big'].includes(page)) return { page, arg };
  if ((page === 'match' || page === 'league') && arg) return { page, arg };
  return { page: 'up-next', arg: '' };
}
const tabOf = (r) => (r.page === 'match' ? ui.matchFrom : PARENT[r.page] ?? r.page);
const go = (path) => { location.hash = `#/${path}`; };

const ui = {
  filter: 'all', query: '', results: null, searching: false, bigQuery: '', showElo: false,
  matchFrom: 'up-next', inApp: false, scroll: new Map(), leagueLoad: {},
};

/** Back from a sub-page: the browser's own back when it came from inside Regista, else the page above it. */
function back(fallback) {
  if (ui.inApp) history.back(); else go(fallback);
}

let lastHash = location.hash;
window.addEventListener('hashchange', () => {
  ui.scroll.set(lastHash, window.scrollY);
  ui.inApp = true;
  const r = route();
  if (r.page !== 'match') ui.matchFrom = TABS.some((t) => t.id === r.page) ? r.page : PARENT[r.page] ?? ui.matchFrom;
  lastHash = location.hash;
  render();
  window.scrollTo(0, ui.scroll.get(location.hash) ?? 0);
});

// ---------- shell ----------

function syncLine() {
  const ds = Drive.state;
  if (!ds.email) return h('a', { class: 'sync-line', href: '#/settings', title: 'Sign in to sync with your phone' }, h('span', { class: 'dot off' }), h('span', { class: 'sl-text' }, 'Only in this browser'));
  const bad = ds.needsToken || ds.error;
  return h('a', { class: `sync-line ${bad ? 'warn' : ''}`, href: '#/settings', title: ds.error || ds.email },
    h('span', { class: `dot ${ds.busy ? 'busy' : bad ? 'warn' : 'on'}` }), h('span', { class: 'sl-text' }, ds.needsToken ? 'Reconnect Google' : ds.error ? "Couldn't sync" : ds.email));
}

// ---------- motion ----------
// Every change re-renders the page, so nothing persists to animate. A control that changed since the
// render just before draws itself in its old state, and after() flips it once it is on screen.
let renderSeq = 0, lastRoute = null, lastTab = null, flips = [];
const memo = new Map();
function was(key, val) {
  const m = memo.get(key);
  memo.set(key, { val, seq: renderSeq });
  return m && m.seq === renderSeq - 1 ? m.val : val;
}
const after = (fn) => flips.push(fn);
const still = matchMedia('(prefers-reduced-motion: reduce)');

function render() {
  renderSeq++;
  flips = [];
  applyTheme();
  const r = route();
  const tab = tabOf(r);
  const key = location.hash;
  const moved = lastRoute !== null && key !== lastRoute;
  const tabMoved = lastTab !== null && tab !== lastTab;
  lastRoute = key; lastTab = tab;
  const main = h('main', { id: 'main', class: moved && !still.matches ? 'enter' : '' });
  const brand = () => h('a', { class: 'brand', href: '#/up-next' }, h('img', { src: 'icon-512.png?v=8', alt: '' }), h('span', {}, 'Regista'));
  $app.replaceChildren(
    h('aside', { class: 'side' },
      brand(),
      h('nav', { class: 'side-nav', 'aria-label': 'Pages' }, TABS.map((t) => h('a', { class: `nav-item ${tab === t.id ? 'on' : ''} ${tab === t.id && tabMoved ? 'fresh' : ''}`, href: `#/${t.id}`, 'aria-current': tab === t.id ? 'page' : null },
        h('span', { class: 'nav-ic' }, icon(tab === t.id && t.on ? t.on : t.icon)), t.label))),
      h('div', { class: 'grow' }),
      syncLine()),
    h('header', { class: 'top' }, brand(), h('div', { class: 'grow' }), syncLine()),
    main,
    h('nav', { class: 'tabs', 'aria-label': 'Pages' }, TABS.map((t) => h('a', { class: `${tab === t.id ? 'on' : ''} ${tab === t.id && tabMoved ? 'fresh' : ''}`, href: `#/${t.id}`, 'aria-current': tab === t.id ? 'page' : null },
      h('span', { class: 'pill' }, icon(tab === t.id && t.on ? t.on : t.icon)), t.label))));
  const page = { 'up-next': upNext, results, following, settings, leagues, league, big, match: matchPage }[r.page];
  page(main, r.arg);
  const titles = { 'up-next': '', results: 'Results', following: 'Following', settings: 'Settings', leagues: 'Leagues', big: 'What counts as big' };
  const t = r.page === 'match' ? matchTitle(r.arg) : r.page === 'league' ? Comps.name(r.arg) : titles[r.page];
  document.title = t ? `${t} · Regista` : 'Regista';
  if (flips.length && !still.matches) { void $app.offsetWidth; flips.forEach((f) => f()); }
  else flips.forEach((f) => f());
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

// ---------- shared pieces ----------

function pageHead(title, sub, ...tools) {
  tools = tools.filter(Boolean);
  return h('div', { class: 'page-head' },
    h('div', { class: 'ph-text' }, h('h1', {}, title), sub ? h('p', { class: 'subline' }, sub) : null),
    tools.length ? h('div', { class: 'ph-tools' }, tools) : null);
}

function subHead(title, sub, fallback, ...tools) {
  tools = tools.filter(Boolean);
  return h('div', { class: 'page-head sub' },
    h('button', { class: 'icon-btn back', title: 'Back (Esc)', 'aria-label': 'Back', onclick: () => back(fallback) }, icon('back')),
    h('div', { class: 'ph-text' }, h('h1', {}, title), sub ? h('p', { class: 'subline' }, sub) : null),
    tools.length ? h('div', { class: 'ph-tools' }, tools) : null);
}

const iconBtn = (name, title, onclick, cls = '') => h('button', { class: `icon-btn ${cls}`, title, 'aria-label': title, onclick }, icon(name));
const heading = (text, ...end) => h('h2', { class: 'heading' }, h('span', {}, text), end);
const group = (...rows) => h('div', { class: 'group' }, rows);

/** A settings-style row: optional tonal icon, title and description, something at the end. */
function row({ ic, title, desc, end, href, onclick, cls = '', descCls = '' }) {
  const kids = [ic ? h('span', { class: 'row-ic' }, icon(ic)) : null,
    h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, title), desc ? h('span', { class: `row-desc ${descCls}` }, desc) : null), end];
  const ext = href && /^https?:/.test(href);
  if (href) return h('a', { class: `row click ${cls}`, href, target: ext ? '_blank' : null, rel: ext ? 'noopener' : null }, kids);
  if (onclick) return h('button', { class: `row click ${cls}`, onclick }, kids);
  return h('div', { class: `row ${cls}` }, kids);
}

function switchEl(val, onchange, key = '') {
  const shown = key ? was(`sw:${key}`, val) : val;
  const input = h('input', { type: 'checkbox', checked: shown, onchange: (e) => onchange(e.target.checked) });
  if (shown !== val) after(() => { input.checked = val; });
  return h('span', { class: 'switch' }, input, h('span', { class: 'track' }, h('span', { class: 'thumb' }, icon('check'))));
}

function switchRow(opts, val, onchange) {
  return h('label', { class: 'row click' }, opts.ic ? h('span', { class: 'row-ic' }, icon(opts.ic)) : null,
    h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, opts.title), opts.desc ? h('span', { class: 'row-desc' }, opts.desc) : null),
    switchEl(val, onchange, opts.title));
}

function select(val, opts, onchange, label) {
  return h('select', { class: 'sel', 'aria-label': label, onchange: (e) => onchange(e.target.value) }, opts.map(([v, l]) => h('option', { value: v, selected: String(v) === String(val) }, l)));
}

/** Material segmented buttons: equal cells, the fill slides to the picked one and its check grows in. */
function seg(items, active, onpick, cls = '', key = '') {
  const shown = key ? was(`seg:${key}`, active) : active;
  const at = (id) => Math.max(0, items.findIndex(([x]) => x === id));
  const btns = items.map(([id, label, n]) =>
    h('button', { class: shown === id ? 'on' : '', 'aria-pressed': active === id ? 'true' : 'false', onclick: () => onpick(id) },
      h('span', { class: 'ck' }, icon('check')), h('span', { class: 'lbl' }, label), n != null ? h('span', { class: 'n' }, n) : null));
  const fill = h('span', { class: 'seg-fill', 'aria-hidden': 'true' });
  const el = h('div', { class: `seg ${cls}`, role: 'group', style: `--n:${items.length};--i:${at(shown)}` }, fill, btns);
  if (shown !== active) after(() => { el.style.setProperty('--i', at(active)); btns.forEach((b, i) => b.classList.toggle('on', items[i][0] === active)); });
  return el;
}

function note(cls, title, text, ...actions) {
  return h('div', { class: `note ${cls}` }, h('div', { class: 'note-text' }, h('b', {}, title), text ? h('span', {}, text) : null), actions.length ? h('div', { class: 'note-actions' }, actions) : null);
}

function empty(ic, title, text, action) {
  return h('div', { class: 'empty' }, h('span', { class: 'empty-ic' }, icon(ic)), h('h3', {}, title), text ? h('p', {}, text) : null, action);
}

function footer(page) {
  const src = s.sync.source ? `Fixtures from ${s.sync.source}${s.sync.fallback ? ', as ESPN didn’t answer' : ''}, updated ${ago(s.sync.at)}` : '';
  page.append(h('div', { class: 'foot' }, src, h('span', { class: 'keys' }, src ? ' · ' : '', h('kbd', {}, 'R'), ' to update')));
}

const progress = () => h('div', { class: 'progress' }, h('div', { style: { width: `${Math.round(s.progress * 100)}%` } }));

function warnings(page) {
  if (s.sync.error && !s.syncing) {
    page.append(note('warn', "Couldn't update fixtures", s.sync.error + (s.matches.length ? `. Showing what was fetched ${ago(s.sync.at)}.` : '.'),
      h('button', { class: 'btn tonal small', onclick: () => refresh() }, 'Try again')));
  }
  if (Drive.state.needsToken) {
    page.append(note('accent', 'Reconnect Google', `Sign-in for ${Drive.state.email} has ended, so changes here aren't syncing with your phone.`,
      h('button', { class: 'btn filled small', onclick: connect }, 'Reconnect')));
  }
  if (s.local.notify && 'Notification' in window && Notification.permission !== 'granted') {
    page.append(note('warn', 'Notifications are off', "Your browser hasn't allowed Regista's notifications.",
      h('button', { class: 'btn tonal small', onclick: async () => { await Notification.requestPermission(); rerender(); } }, 'Allow')));
  }
}

// ---------- match rows (Up next and Results) ----------

/** Did this side win? null for a draw, or a match without a score. A shoot-out decides a draw. */
function won(m, home) {
  if (!Store.hasScore(m)) return null;
  const [a, b] = m.homeScore !== m.awayScore ? [m.homeScore, m.awayScore] : [m.homePens, m.awayPens];
  if (a == null || b == null || a === b) return null;
  return home ? a > b : b > a;
}

function matchRow({ match: m, reasons }, isMuted) {
  const done = Store.hasScore(m);
  const live = m.status === 'LIVE' || (!done && m.kickoff <= Date.now() && m.status === 'SCHEDULED');
  const side = (t, home) => h('span', { class: `m-team ${home ? 'm-home' : 'm-away'} ${Store.isFollowing(t) ? 'followed' : ''} ${won(m, home) ? 'won' : ''}` },
    crest(t), h('span', { class: 'm-name' }, t.name), done ? h('span', { class: 'm-sc' }, home ? m.homeScore : m.awayScore) : null);
  const time = done ? 'FT' : m.status === 'POSTPONED' ? 'PP' : m.timeTbd ? 'TBD' : fmtTime.format(m.kickoff);
  const pens = done && m.homePens != null && m.awayPens != null ? `${m.homePens}–${m.awayPens} on pens` : '';
  const tag = live ? h('span', { class: 'tag live' }, 'Live') : m.status === 'POSTPONED' ? h('span', { class: 'tag warn' }, 'Postponed') : null;
  return h('a', { class: `match ${isMuted ? 'muted' : ''} ${done ? 'done' : ''}`, href: `#/match/${encodeURIComponent(m.id)}` },
    h('span', { class: 'm-time' }, h('span', {}, time), tag ? tag.cloneNode(true) : null),
    side(m.home, true),
    h('span', { class: 'm-mid' }, done ? `${m.homeScore} – ${m.awayScore}` : 'v'),
    side(m.away, false),
    h('span', { class: 'm-meta' }, tag, h('span', { class: 'm-comp' }, m.compName), h('span', { class: 'm-why' }, reasons[0].label), pens ? h('span', { class: 'm-pens' }, pens) : null),
    h('span', { class: 'm-bell', title: done ? null : isMuted ? 'Muted' : 'Reminders on' }, done ? null : icon(isMuted ? 'belloff' : 'bell')));
}

function dayGroups(page, list, muted, now) {
  let grp = null, lastDay = null;
  for (const x of list) {
    const d = dayStart(x.match.kickoff);
    if (d !== lastDay) {
      lastDay = d;
      const rel = daysBetween(now, x.match.kickoff);
      page.append(h('h2', { class: 'day' }, h('span', {}, dayHeader(x.match.kickoff, now)),
        rel >= 2 && rel <= 6 ? h('span', { class: 'rel' }, `in ${rel} days`) : rel <= -2 ? h('span', { class: 'rel' }, `${-rel} days ago`) : null));
      grp = page.appendChild(h('div', { class: 'group matches' }));
    }
    grp.append(matchRow(x, muted.has(x.match.id)));
  }
}

// ---------- Up next ----------

function upNext(main) {
  const list = Store.upNext();
  const now = Date.now();
  const muted = new Set(s.muted);
  const live = list.filter((x) => !muted.has(x.match.id));
  const next = live.find((x) => x.match.kickoff > now);
  const isFollow = (x) => x.reasons.some((r) => r.kind === 'following' || r.kind === 'league' || r.kind === 'biggame');
  const counts = { all: list.length, following: list.filter(isFollow).length, big: list.filter((x) => !isFollow(x)).length };
  const both = counts.following > 0 && counts.big > 0;
  if (!both) ui.filter = 'all';

  const sub = next
    ? ['Next: ', h('b', {}, `${tname(next.match.home)} v ${tname(next.match.away)}`), `, ${dayWord(next.match.kickoff, now)}${next.match.timeTbd ? '' : ` at ${fmtTime.format(next.match.kickoff)}`}, ${until(next.match.kickoff, now)}`]
    : s.syncing && !s.matches.length ? 'Fetching fixtures…' : list.length ? 'Everything up next is muted' : null;
  const upcoming = live.filter((x) => x.match.kickoff > now).map((x) => x.match);
  const page = h('div', { class: 'list-page' });
  main.append(page);
  page.append(pageHead('Up next', sub,
    both ? seg([['all', 'All', counts.all], ['following', 'Yours', counts.following], ['big', 'Big', counts.big]], ui.filter, (id) => { ui.filter = id; rerender(); }, 'filter', 'filter') : null,
    upcoming.length ? iconBtn('calendar', 'Add all to your calendar (.ics)', () => downloadIcs(upcoming, 'regista.ics')) : null,
    iconBtn('refresh', 'Update fixtures (R)', () => refresh(), s.syncing ? 'spin' : '')));

  if (s.syncing && !s.matches.length) page.append(progress());
  warnings(page);

  if (!list.length) {
    if (s.syncing && !s.matches.length) return;
    const nothing = !s.follows.length && !s.leagues.length && !s.settings.bigMatchesOn;
    page.append(empty('trophy', nothing ? 'Follow teams to get reminders' : 'Nothing to remind you about',
      nothing ? 'Follow a team or a league, or turn on big matches.' : `No matches in the next ${plural(s.settings.lookAheadDays, 'day')}. Follow more teams or widen what counts as a big match.`,
      h('a', { class: 'btn filled', href: '#/following' }, icon('add'), 'Follow a team')));
    return footer(page);
  }
  dayGroups(page, list.filter((x) => ui.filter === 'all' || (ui.filter === 'following') === isFollow(x)), muted, now);
  footer(page);
}

// ---------- Results ----------

function results(main) {
  const list = Store.results();
  const page = h('div', { class: 'list-page' });
  main.append(page);
  page.append(pageHead('Results', list.length ? `Final scores from the last ${plural(Store.RESULT_DAYS, 'day')}` : null,
    iconBtn('refresh', 'Update fixtures (R)', () => refresh(), s.syncing ? 'spin' : '')));
  if (s.sync.error && !s.syncing) warnings(page);
  if (!list.length) {
    if (s.syncing && !s.matches.length) return page.append(progress());
    page.append(empty('scoreboard', 'No results yet', `The scores of the matches Regista reminds you about show here once they're played, for ${plural(Store.RESULT_DAYS, 'day')}.`));
    return footer(page);
  }
  dayGroups(page, list, new Set(), Date.now());
  footer(page);
}

// ---------- the match page ----------

function matchTitle(id) {
  const x = Store.matchById(id);
  return x ? `${tname(x.match.home)} v ${tname(x.match.away)}` : 'Match';
}

function matchPage(main, id) {
  const x = Store.matchById(id);
  const from = ui.matchFrom;
  const page = h('div', { class: 'match-page' });
  main.append(page);
  if (!x) {
    page.append(subHead('Match', null, from),
      empty('event', s.syncing ? 'Loading…' : "This match isn't here any more", s.syncing ? null : 'Regista keeps the next few weeks of fixtures and the last week of results.',
        s.syncing ? null : h('a', { class: 'btn tonal', href: `#/${from}` }, 'Back to the list')));
    return;
  }
  const { match: m, reasons } = x;
  const now = Date.now();
  Sheets.load(m);
  const sheet = Sheets.sheets.get(m.id) ?? { state: Sheets.available(m) ? 'loading' : 'none' };
  const evs = (m.events?.length ? m.events : sheet.events) ?? [];
  page.append(subHead(m.compName, stageOf(m) || null, from));
  page.append(hero(m, now));
  const cards = h('div', { class: 'mp-cards' });
  if (evs.length) cards.append(scorers(evs, sheet.state === 'ready' ? sheet.lineups.assists : []));
  cards.append(about(m, reasons));
  if (!Store.hasScore(m) && m.status !== 'CANCELLED') cards.append(remindersCard(m, now));
  page.append(cards);
  page.append(lineupsSection(m, sheet, evs));
}

function hero(m, now) {
  const done = Store.hasScore(m);
  const live = m.status === 'LIVE' || (!done && m.kickoff <= now && m.status === 'SCHEDULED');
  const team = (t, home) => h('div', { class: `fo-team ${won(m, home) ? 'won' : ''}` }, crest(t, 'xl'), h('span', {}, t.name));
  const day = cap(dayWord(m.kickoff, now));
  const off = m.status === 'POSTPONED' || m.status === 'CANCELLED';
  const lines = done ? ['Full time', day] : m.status === 'POSTPONED' ? ['Postponed'] : m.status === 'CANCELLED' ? ['Called off']
    : m.kickoff > now && m.kickoff - now < 86400000 && !m.timeTbd ? [day, cap(until(m.kickoff, now))] : [day];
  return h('section', { class: 'hero' },
    team(m.home, true),
    h('div', { class: 'fo-mid' },
      h('div', { class: 'fo-score' }, done ? `${m.homeScore} – ${m.awayScore}` : m.timeTbd ? 'TBD' : fmtTime.format(m.kickoff)),
      done && m.homePens != null && m.awayPens != null ? h('div', { class: 'fo-pens' }, `${m.homePens} – ${m.awayPens} on penalties`) : null,
      live ? h('span', { class: 'tag live' }, 'Live') : null,
      lines.map((l) => h('div', { class: `fo-line ${off ? 'err' : ''}` }, l))),
    team(m.away, false));
}

function scorers(evs, assists) {
  return h('section', { class: 'panel' }, h('h3', { class: 'panel-title' }, 'Goals'),
    h('div', { class: 'events' }, evs.map((e) => {
      const text = `${e.player || 'Goal'}${e.kind === 'PENALTY' ? ' (pen)' : e.kind === 'OWN_GOAL' ? ' (og)' : ''}`;
      const a = Sheets.assistFor(e, evs, assists);
      const what = h('span', { class: 'ev-text' }, h('span', { class: 'ev-who' }, text), a ? h('small', {}, `Assist: ${Sheets.surname({ name: a.by })}`) : null);
      const min = h('span', { class: 'ev-min' }, e.minute);
      return h('div', { class: 'ev' },
        h('div', { class: 'ev-home' }, e.home ? [what, min] : null),
        h('div', { class: 'ev-mark' }, e.kind === 'RED_CARD' ? h('span', { class: 'redcard', title: 'Red card' }) : icon('ball', 'ev-ball')),
        h('div', { class: 'ev-away' }, e.home ? null : [min, what]));
    })));
}

function about(m, reasons) {
  const day = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'long', year: 'numeric' }).format(m.kickoff);
  const facts = [
    ['When', m.timeTbd ? `${fmtFull.format(m.kickoff)}, time to be confirmed` : `${fmtFull.format(m.kickoff)}, ${fmtTime.format(m.kickoff)}`],
    m.venue ? ['Where', m.venue] : null,
  ].filter(Boolean);
  return h('section', { class: 'panel' },
    h('h3', { class: 'panel-title' }, 'About this match'),
    h('dl', { class: 'facts' }, facts.map(([k, v]) => [h('dt', {}, k), h('dd', {}, v)])),
    reasons.length ? h('div', { class: 'pills' }, reasons.slice(0, 3).map((r) => h('span', { class: 'pill-tag' }, r.label))) : null,
    h('div', { class: 'panel-actions' },
      h('a', { class: 'btn tonal small', href: `https://www.google.com/search?q=${encodeURIComponent(`${m.home.name} vs ${m.away.name} ${day}`)}`, target: '_blank', rel: 'noopener' }, icon('search'), 'Search on Google')));
}

function remindersCard(m, now) {
  const muted = s.muted.includes(m.id);
  const leads = leadList();
  return h('section', { class: 'panel' },
    h('h3', { class: 'panel-title' }, 'Reminders'),
    h('div', { class: 'leads' }, leads.length ? leads.map((l) => {
      const at = m.kickoff - l.min * 60000;
      const past = at <= now;
      return h('div', { class: 'lead' }, h('span', {}, cap(l.label)),
        h('span', { class: !past && !muted ? 'on' : 'quiet' }, m.timeTbd ? 'When the time is set' : past ? 'Passed' : `${cap(dayWord(at, now))}, ${fmtTime.format(at)}`));
    }) : h('div', { class: 'lead' }, h('span', { class: 'quiet' }, 'Every reminder is off in Settings'))),
    h('label', { class: 'lead mute' }, h('span', {}, 'Remind me about this match'), switchEl(!muted, (on) => {
      Store.setMuted(m.id, !on);
      toast(on ? 'Reminders back on' : 'Muted', { label: 'Undo', run: () => Store.setMuted(m.id, muted) });
    }, `mute:${m.id}`)),
    h('div', { class: 'panel-actions' },
      h('a', { class: 'btn tonal small', href: gcalLink(m), target: '_blank', rel: 'noopener' }, icon('calendar'), 'Google Calendar'),
      h('button', { class: 'btn text small', onclick: () => downloadIcs([m], `${slug(m.home.name)}-v-${slug(m.away.name)}.ics`) }, icon('download'), 'Calendar file')));
}

function lineupsSection(m, sheet, evs) {
  const sec = h('section', { class: 'lineups' }, heading('Line-ups'));
  if (sheet.state === 'loading') sec.append(h('p', { class: 'hint center' }, 'Loading the line-ups…'));
  else if (sheet.state === 'none') sec.append(h('p', { class: 'hint center' }, !Sheets.available(m) ? 'No line-ups for this competition.' : Store.hasScore(m) ? 'ESPN has no line-ups for this match.' : "Line-ups show here once they're announced, usually about an hour before kick-off."));
  else if (sheet.state === 'failed') sec.append(h('div', { class: 'center' }, h('p', { class: 'hint' }, "Couldn't load the line-ups."), h('button', { class: 'btn text', onclick: () => Sheets.load(m, true) }, 'Try again')));
  else {
    const l = sheet.lineups;
    const homeA = Sheets.assistCounter(l.home, l.assists), awayA = Sheets.assistCounter(l.away, l.assists);
    sec.append(pitch(m, l, evs, homeA, awayA, wide.matches));
    sec.append(h('div', { class: 'benches' }, bench(m.home, l.home, evs.filter((e) => e.home), homeA), bench(m.away, l.away, evs.filter((e) => !e.home), awayA)));
  }
  return sec;
}

/**
 * Both starting elevens on one pitch, each team in rows as ESPN's positions place them, every player a numbered disc
 * in their kit colour with the surname under it, a ball per goal, an "A" per assist, a red card and an arrow if they
 * went off. On a wide screen the pitch lies on its side (home on the left attacking right); on a phone it stands up
 * like the app's (away in the top half attacking down, home in the bottom half attacking up).
 */
function pitch(m, l, evs, homeA, awayA, landscape) {
  const away = Sheets.rows(l.away.starters), home = Sheets.rows(l.home.starters);
  const R = Math.max(away.length, home.length, 4);
  const W = landscape ? 105 : 100;
  const H = landscape ? 68 : Math.round(100 * (2 * (R * 0.2 + 0.095) + 0.1));
  const [homeKit, awayKit] = Sheets.kits(l);
  const st = { fill: 'none', stroke: 'currentColor', 'stroke-width': 1.5, 'vector-effect': 'non-scaling-stroke' };
  const dot = (cx, cy) => h('circle', { cx, cy, r: 0.55, fill: 'currentColor' });
  const pad = 2.5;
  const lines = h('svg', { class: 'pitch-lines', viewBox: `0 0 ${W} ${H}`, 'aria-hidden': 'true' },
    h('rect', { x: pad, y: pad, width: W - 2 * pad, height: H - 2 * pad, rx: 0.8, ...st }));
  if (landscape) {
    const cy = H / 2;
    lines.append(h('line', { x1: W / 2, y1: pad, x2: W / 2, y2: H - pad, ...st }), h('circle', { cx: W / 2, cy, r: 9.15, ...st }), dot(W / 2, cy));
    for (const left of [true, false]) {
      const gx = left ? pad : W - pad, dir = left ? 1 : -1;
      lines.append(h('rect', { x: left ? gx : gx - 16.5, y: cy - 20.15, width: 16.5, height: 40.3, ...st }));
      lines.append(h('rect', { x: left ? gx : gx - 5.5, y: cy - 9.15, width: 5.5, height: 18.3, ...st }));
      const sx = gx + dir * 11, ex = gx + dir * 16.5, dy = Math.sqrt(9.15 ** 2 - (ex - sx) ** 2);
      lines.append(dot(sx, cy), h('path', { d: `M${ex} ${cy - dy} A9.15 9.15 0 0 ${left ? 1 : 0} ${ex} ${cy + dy}`, ...st }));
    }
  } else {
    const boxW = W * 0.59, boxH = W * 0.2, sixW = W * 0.27, sixH = W * 0.07, arc = W * 0.11;
    lines.append(h('line', { x1: pad, y1: H / 2, x2: W - pad, y2: H / 2, ...st }), h('circle', { cx: W / 2, cy: H / 2, r: W * 0.135, ...st }), dot(W / 2, H / 2));
    for (const top of [true, false]) {
      const gy = top ? pad : H - pad, dir = top ? 1 : -1;
      lines.append(h('rect', { x: (W - boxW) / 2, y: top ? gy : gy - boxH, width: boxW, height: boxH, ...st }));
      lines.append(h('rect', { x: (W - sixW) / 2, y: top ? gy : gy - sixH, width: sixW, height: sixH, ...st }));
      const sy = gy + dir * boxH * 0.7, ey = gy + dir * boxH, dx = Math.sqrt(Math.max(0, arc * arc - (ey - sy) ** 2));
      lines.append(dot(W / 2, sy), h('path', { d: `M${W / 2 - dx} ${ey} A${arc} ${arc} 0 0 ${top ? 0 : 1} ${W / 2 + dx} ${ey}`, ...st }));
    }
  }
  const board = h('div', { class: `pitch ${landscape ? 'land' : 'tall'}`, style: { aspectRatio: `${W} / ${H}` } }, lines);
  const place = (teamRows, isHome, kit, assists) => {
    const mine = evs.filter((e) => e.home === isHome);
    const n = teamRows.length;
    teamRows.forEach((r, i) => {
      // From the team's own goal line (0) to halfway (1): keeper near goal, the front row short of halfway.
      const along = 0.1 + 0.76 * (n === 1 ? 0 : i / (n - 1));
      // Facing the other way, a team's left flank is on the viewer's other side.
      const ordered = isHome ? r : [...r].reverse();
      ordered.forEach((p, j) => {
        const across = 0.12 + 0.76 * (j + 0.5) / ordered.length;
        const [x, y] = landscape ? [isHome ? along / 2 : 1 - along / 2, across] : [across, isHome ? 1 - along / 2 : along / 2];
        board.append(pitchPlayer(p, mine, assists(p), kit, isHome, m, { left: `${(x * 100).toFixed(2)}%`, top: `${(y * 100).toFixed(2)}%` }));
      });
    });
  };
  place(home, true, homeKit, homeA);
  place(away, false, awayKit, awayA);
  const tag = (t, cls) => h('span', { class: `team-tag ${cls}` }, crest(t, 'xs'), tname(t));
  board.append(landscape ? tag(m.home, 'tl') : tag(m.away, 'tl'), landscape ? tag(m.away, 'tr') : tag(m.home, 'bl'));
  return board;
}

function pitchPlayer(p, mine, assists, kit, isHome, m, pos) {
  const goals = mine.filter((e) => (e.kind === 'GOAL' || e.kind === 'PENALTY') && Sheets.sameName(e.player, p.name)).length;
  const red = mine.some((e) => e.kind === 'RED_CARD' && Sheets.sameName(e.player, p.name));
  const gk = Sheets.row(p) === 0;
  const style = !gk && kit ? { background: kit, color: Sheets.inkOn(kit) } : null;
  let name = Sheets.surname(p);
  if (name.length > 11 && name.includes('-')) name = name.replace('-', '-\u200b');
  return h('a', { class: 'pp', style: pos, href: `https://www.google.com/search?q=${encodeURIComponent(`${m.home.name} vs ${m.away.name} lineups`)}`, target: '_blank', rel: 'noopener', title: `${p.name}${p.number ? `, ${p.number}` : ''}` },
    h('span', { class: `disc ${gk ? 'gk' : kit ? '' : isHome ? 'home' : 'away'}`, style },
      p.number || '·',
      goals ? h('span', { class: 'mk goal', title: 'Scored' }, icon('ball'), goals > 1 ? h('b', {}, goals) : null) : null,
      assists ? h('span', { class: 'mk ast', title: 'Assist' }, assists > 1 ? `A${assists}` : 'A') : null,
      red ? h('span', { class: 'mk red', title: 'Red card' }) : null,
      p.wentOff ? h('span', { class: 'mk off', title: 'Went off' }, icon('down')) : null),
    h('span', { class: 'pn' }, name));
}

function bench(t, l, mine, assists) {
  return h('div', { class: 'bench' },
    h('h3', { class: 'bench-title' }, crest(t, 'xs'), `${tname(t)} substitutes`),
    l.bench.length ? h('div', { class: 'group' }, l.bench.map((p) => {
      const ev = mine.filter((e) => Sheets.sameName(e.player, p.name));
      const goals = ev.filter((e) => e.kind === 'GOAL' || e.kind === 'PENALTY').length;
      const a = assists(p);
      return h('div', { class: `pl ${p.cameOn ? '' : 'unused'}` },
        h('span', { class: 'pl-no' }, p.number),
        h('span', { class: 'pl-name' }, h('span', { class: 'pl-text' }, p.name),
          Array.from({ length: goals }, () => icon('ball', 'pl-ic')),
          a ? h('span', { class: 'ast-inline' }, a > 1 ? `A${a}` : 'A') : null,
          ev.some((e) => e.kind === 'RED_CARD') ? h('span', { class: 'redcard sm' }) : null,
          p.cameOn ? icon('up', 'pl-ic on') : null, p.wentOff ? icon('down', 'pl-ic') : null),
        h('span', { class: 'pl-line' }, p.line));
    })) : h('p', { class: 'hint pad' }, 'No substitutes listed'));
}

// ---------- calendar ----------

const slug = (x) => norm(x).replace(/\s+/g, '-');
/** The stage worth saying ("Quarterfinals - 1st Leg"), not ESPN's season name ("2026 27 english premier league"). */
const stageOf = (m) => (m.stage && !/^\d{4}/.test(m.stage) && m.stage !== m.compName ? m.stage : '');
function leadList() {
  const st = s.settings;
  return [st.leadDay && { min: 1440, label: 'a day before', short: '1 day' }, st.leadHour && { min: 60, label: 'an hour before', short: '1 hour' }, st.leadFive && { min: 5, label: '5 minutes before', short: '5 min' }].filter(Boolean);
}
const icsDate = (t) => new Date(t).toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '');
const icsText = (x) => String(x).replace(/\\/g, '\\\\').replace(/[,;]/g, (c) => `\\${c}`).replace(/\n/g, '\\n');

function downloadIcs(matches, filename) {
  if (!matches.length) return toast('Nothing to add');
  const lines = ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Regista//Match reminders//EN', 'CALSCALE:GREGORIAN', 'X-WR-CALNAME:Regista'];
  const stamp = icsDate(Date.now());
  for (const m of matches) {
    lines.push('BEGIN:VEVENT', `UID:${m.id}@regista.savar.is-a.dev`, `DTSTAMP:${stamp}`, `DTSTART:${icsDate(m.kickoff)}`, `DTEND:${icsDate(m.kickoff + 2 * 3600000)}`,
      `SUMMARY:${icsText(`${m.home.name} v ${m.away.name}`)}`, `DESCRIPTION:${icsText([m.compName, stageOf(m)].filter(Boolean).join(' · '))}`);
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
  const p = new URLSearchParams({ action: 'TEMPLATE', text: `${m.home.name} v ${m.away.name}`, dates: `${icsDate(m.kickoff)}/${icsDate(m.kickoff + 2 * 3600000)}`, details: [m.compName, stageOf(m)].filter(Boolean).join(' · '), location: m.venue || '' });
  return `https://calendar.google.com/calendar/render?${p}`;
}

// ---------- Following ----------

function following(main) {
  const cups = s.leagues.filter((x) => Comps.cups.includes(x)).length;
  const sub = [s.follows.length ? plural(s.follows.length, 'team') : null, s.leagues.length - cups ? plural(s.leagues.length - cups, 'league') : null, cups ? plural(cups, 'cup') : null].filter(Boolean).join(', ');
  const page = h('div', { class: 'wide-page' });
  main.append(page);
  page.append(pageHead('Following', sub || 'Teams, leagues and the big matches you get reminders for'));

  const input = h('input', { id: 'q', type: 'search', enterkeyhint: 'search', placeholder: 'Find a club, country or player', value: ui.query, autocomplete: 'off', oninput: (e) => onSearch(e.target.value) });
  page.append(h('div', { class: 'search' }, icon('search'), input, ui.query ? iconBtn('close', 'Clear', () => onSearch(''), 'ghost') : h('kbd', { class: 'keys' }, '/')));
  if (ui.query.trim()) page.append(searchResults());

  const left = h('div', { class: 'col' }), right = h('div', { class: 'col' });
  page.append(h('div', { class: 'cols' }, left, right));

  // Teams
  left.append(heading('Teams'));
  if (s.follows.length) {
    const nextOf = new Map();
    const now = Date.now();
    for (const m of s.matches) {
      if (m.kickoff < now || m.status === 'FINISHED' || m.status === 'CANCELLED') continue;
      for (const f of s.follows) if (!nextOf.has(f) && (Store.sameTeam(f.team, m.home) || Store.sameTeam(f.team, m.away))) nextOf.set(f, m);
    }
    const sorted = [...s.follows].sort((a, b) => (a.team.nation - b.team.nation) || a.team.name.localeCompare(b.team.name));
    left.append(group(sorted.map((f) => {
      const m = nextOf.get(f);
      const opp = m && (Store.sameTeam(f.team, m.home) ? m.away : m.home);
      return h('div', { class: 'row team-row' }, crest(f.team, 'md'),
        h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, f.team.name),
          h('span', { class: 'row-desc' }, m ? h('a', { class: 'link', href: `#/match/${encodeURIComponent(m.id)}` }, `Next: v ${tname(opp)}, ${dayWord(m.kickoff)}${m.timeTbd ? '' : ` ${fmtTime.format(m.kickoff)}`}`) : f.team.nation ? 'National team' : 'No match in the next weeks')),
        select(f.mode, [['ALL', 'Every match'], ['BIG', 'Big games only']], (v) => Store.setMode(f.team, v), `Reminders for ${f.team.name}`),
        iconBtn('close', `Unfollow ${f.team.name}`, () => {
          Store.unfollow(f.team);
          toast(`Unfollowed ${tname(f.team)}`, { label: 'Undo', run: () => Store.follow(f.team, f.mode) });
        }, 'ghost'));
    })));
  } else {
    left.append(h('p', { class: 'hint pad' }, 'Search above for a club or a country, or pick teams from a league. "Big games only" reminds you only when they play another big team.'));
  }

  // Leagues and cups
  right.append(heading('Leagues and cups'));
  right.append(group(
    [...s.leagues].sort((a, b) => Comps.order(a) - Comps.order(b)).map((x) => leagueRow(x, !Comps.cups.includes(x))),
    row({ ic: 'add', title: s.leagues.length ? 'Follow another league' : 'Follow a league or cup', desc: 'Every match, or pick teams from it', href: '#/leagues', end: icon('chevron', 'chev') })));

  // Big matches
  const st = s.settings;
  right.append(heading('Big matches'));
  right.append(group(
    switchRow({ ic: 'trophy', title: 'Big matches', desc: "The biggest games, whoever's playing" }, st.bigMatchesOn, (v) => Store.updateSettings({ bigMatchesOn: v })),
    switchRow({ ic: 'flame', title: 'Derbies and rivalries', desc: 'El Clásico, the North London derby, Spain v Portugal…' }, st.derbiesOn, (v) => Store.updateSettings({ derbiesOn: v })),
    switchRow({ ic: 'tree', title: 'Late knockout rounds', desc: 'Champions League quarter-finals on, cup finals' }, st.knockoutsOn, (v) => Store.updateSettings({ knockoutsOn: v })),
    switchRow({ ic: 'leaderboard', title: 'Top of the table', desc: 'Six-pointers in the race for the top 4, and the top 4 count as big' }, st.tableOn, (v) => { Store.updateSettings({ tableOn: v }); if (v && !Object.keys(s.tables).length) refresh(); }),
    switchRow({ ic: 'trending', title: 'In-form clubs', desc: "Clubs far above last season's finish, against big or top-4 clubs" }, st.inFormOn, (v) => { Store.updateSettings({ inFormOn: v }); if (v && !Object.keys(s.tables).length) refresh(); }),
    row({ ic: 'shield', title: 'Top clubs by Elo', desc: Object.keys(s.elo).length ? `Club Elo, updated ${ago(s.eloAt)}` : 'Club Elo, updated daily',
      end: select(st.eloTopN, [[0, 'Off'], [10, 'Top 10'], [20, 'Top 20'], [30, 'Top 30'], [50, 'Top 50']], (v) => { Store.updateSettings({ eloTopN: Number(v) }); if (Number(v) && !Object.keys(s.elo).length) refresh(); }, 'Top clubs by Elo') }),
    row({ ic: 'globe', title: 'Top national teams', desc: 'World Football Elo, updated weekly',
      end: select(st.nationTopN, [[0, 'Off'], [10, 'Top 10'], [15, 'Top 15'], [20, 'Top 20'], [30, 'Top 30']], (v) => Store.updateSettings({ nationTopN: Number(v) }), 'Top national teams') }),
    row({ ic: 'star', title: 'What counts as big', desc: `${plural(Store.bigTeams().length, 'big team')}${s.big ? ', edited by you' : ''}`, href: '#/big', end: icon('chevron', 'chev') })));
}

/** A league: open it (a cup just follows), the trailing button follows or unfollows the whole of it. */
function leagueRow(x, openable) {
  const on = Store.isFollowingLeague(x);
  const picked = openable ? Store.teamsIn(x).filter((t) => Store.isFollowing(t)).length : 0;
  const toggle = (e) => {
    e?.preventDefault(); e?.stopPropagation();
    if (on) Store.unfollowLeague(x); else { Store.followLeague(x); toast(`Every ${Comps.name(x)} match`); }
  };
  const desc = on ? 'Every match' : picked ? `${plural(picked, 'team')} followed` : null;
  if (!openable) return row({ ic: 'trophy', title: Comps.name(x), desc, onclick: toggle, end: h('span', { class: `icon-btn ${on ? 'tonal' : ''}`, 'aria-hidden': 'true' }, icon(on ? 'check' : 'add')) });
  const btn = h('button', { class: `icon-btn ${on ? 'tonal' : ''}`, title: on ? `Stop following all of ${Comps.name(x)}` : `Follow every ${Comps.name(x)} match`, 'aria-pressed': on ? 'true' : 'false', onclick: toggle }, icon(on ? 'check' : 'add'));
  return row({ ic: 'trophy', title: Comps.name(x), desc, href: `#/league/${x}`, end: btn });
}

function leagues(main) {
  const page = h('div', { class: 'wide-page' });
  main.append(page);
  page.append(subHead('Leagues', 'Follow a whole league or cup for every one of its matches, or open a league to pick teams', 'following'));
  const domestic = Comps.clubLeagues.filter((x) => !x.startsWith('uefa.'));
  const europe = Comps.clubLeagues.filter((x) => x.startsWith('uefa.'));
  page.append(h('div', { class: 'cols' },
    h('div', { class: 'col' }, heading('Leagues'), group(domestic.map((x) => leagueRow(x, true)))),
    h('div', { class: 'col' }, heading('Europe'), group(europe.map((x) => leagueRow(x, true))), heading('Cups'), group(Comps.cups.map((x) => leagueRow(x, false))))));
}

function league(main, x) {
  const name = Comps.name(x);
  const teams = Store.teamsIn(x);
  if (!s.leagueTeams[x] && !ui.leagueLoad[x]) {
    ui.leagueLoad[x] = 'loading';
    Src.leagueTeams(x, Comps.isInternational(x))
      .then((list) => { if (list.length) { ui.leagueLoad[x] = 'done'; Store.saveLeagueTeams(x, list); } else { ui.leagueLoad[x] = 'failed'; rerender(); } })
      .catch(() => { ui.leagueLoad[x] = 'failed'; rerender(); });
  }
  const page = h('div', { class: 'wide-page' });
  main.append(page);
  const picked = teams.filter((t) => Store.isFollowing(t)).length;
  page.append(subHead(name, picked ? `${plural(picked, 'team')} followed` : 'Follow the whole league, or just the teams you want', 'leagues'));
  page.append(group(switchRow({ ic: 'trophy', title: 'Every match', desc: `Reminders for all ${name} matches` }, Store.isFollowingLeague(x), (v) => (v ? Store.followLeague(x) : Store.unfollowLeague(x)))));
  page.append(heading('Teams'));
  if (!teams.length) {
    page.append(ui.leagueLoad[x] === 'failed'
      ? h('div', { class: 'center' }, h('p', { class: 'hint' }, "Couldn't load the teams"), h('button', { class: 'btn text', onclick: () => { delete ui.leagueLoad[x]; rerender(); } }, 'Try again'))
      : h('p', { class: 'hint center' }, 'Loading the teams…'));
    return;
  }
  page.append(h('div', { class: 'team-grid' }, teams.map((t) => {
    const f = Store.followOf(t);
    return h('button', { class: `team-tile ${f ? 'on' : ''}`, 'aria-pressed': f ? 'true' : 'false', title: f ? `Unfollow ${t.name}` : `Follow ${t.name}`,
      onclick: () => { if (f) Store.unfollow(f.team); else { Store.follow(t, 'ALL'); toast(`Following ${tname(t)}`); } } },
    crest(t, 'md'), h('span', { class: 'tt-body' }, h('span', { class: 'tt-name' }, t.name), f ? h('span', { class: 'tt-desc' }, f.mode === 'ALL' ? 'Every match' : 'Big games only') : null),
    h('span', { class: `icon-btn ${f ? 'tonal' : ''}`, 'aria-hidden': 'true' }, icon(f ? 'check' : 'add')));
  })));
}

function big(main) {
  const st = s.settings;
  const page = h('div', { class: 'narrow-page' });
  main.append(page);
  page.append(subHead('What counts as big', `A match is big when both teams are big, it's a derby, or it's late in a knockout. A team is big if it's on your list below, among the strongest right now${st.tableOn ? ', or in the top 4 of a big league' : ''}.`, 'following',
    s.big ? h('button', { class: 'btn text small', onclick: () => {
      const before = s.big;
      Store.resetBig();
      toast('Big teams back to the defaults', { label: 'Undo', run: () => Store.setBig(before) });
    } }, 'Reset to defaults') : null));
  const all = Store.bigTeams();
  const chip = (t) => h('span', { class: 'bigteam' }, crest(t, 'xs'), tname(t), h('button', { title: `Remove ${t.name}`, 'aria-label': `Remove ${t.name}`, onclick: () => Store.removeBig(t) }, icon('close')));
  const club = all.filter((t) => !t.nation), nat = all.filter((t) => t.nation);
  page.append(heading('Clubs'), h('div', { class: 'bigteams' }, club.length ? club.map(chip) : h('p', { class: 'hint' }, 'None')));
  page.append(heading('National teams'), h('div', { class: 'bigteams' }, nat.length ? nat.map(chip) : h('p', { class: 'hint' }, 'None')));
  const bigInput = h('input', { id: 'bq', type: 'search', placeholder: 'Add a big team', value: ui.bigQuery, autocomplete: 'off', oninput: (e) => { ui.bigQuery = e.target.value; rerender(); } });
  page.append(h('div', { class: 'search spaced' }, icon('add'), bigInput));
  if (ui.bigQuery.trim()) {
    const hits = findTeams(ui.bigQuery).filter((t) => !Store.isBigTeam(t)).slice(0, 6);
    page.append(hits.length ? group(hits.map((t) => h('button', { class: 'row click', onclick: () => { Store.addBig(t); ui.bigQuery = ''; toast(`${tname(t)} counts as big`); } },
      crest(t, 'md'), h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, t.name), h('span', { class: 'row-desc' }, t.nation ? 'National team' : 'Club')), icon('add', 'chev'))))
      : h('p', { class: 'hint pad' }, `No teams match "${ui.bigQuery}"`));
  }
  if (st.tableOn || st.inFormOn) page.append(thisSeason(st));
  if (st.eloTopN > 0 && Object.keys(s.elo).length) {
    page.append(heading('Strongest clubs right now', h('button', { class: 'btn text small', onclick: () => { ui.showElo = !ui.showElo; rerender(); } }, ui.showElo ? 'Hide' : 'Show')));
    page.append(h('p', { class: 'hint pad' }, `The top ${st.eloTopN} by Club Elo count as big too.`));
    if (ui.showElo) {
      const top = Object.entries(s.elo).sort((a, b) => a[1] - b[1]).slice(0, Math.max(st.eloTopN + 10, 30));
      const display = new Map(s.catalog.filter((t) => !t.nation).map((t) => [key(t), t.name]));
      page.append(h('ol', { class: 'elo' }, top.map(([k, r]) => h('li', { class: r <= st.eloTopN ? 'in' : 'out' }, h('span', { class: 'n' }, r), display.get(k) ?? k.replace(/\b\w/g, (c) => c.toUpperCase())))));
    }
  }
}

/** Each big league this season: its top 4 (big while they're there) and its in-form clubs, as chips. */
function thisSeason(st) {
  const wrap = h('div', {}, heading('This season'));
  const tables = Tables.leagues.map((x) => s.tables[x]).filter(Boolean);
  if (!tables.length) { wrap.append(h('p', { class: 'hint pad' }, 'League tables load on the next update.')); return wrap; }
  const idx = Tables.index(s.tables);
  const byId = new Map([...s.catalog, ...Object.values(s.leagueTeams).flat()].filter((t) => !t.nation).map((t) => [t.id, t]));
  const team = (r) => byId.get(r.id) ?? { id: r.id, name: r.name, short: r.name, nation: false };
  wrap.append(group(tables.map((t) => {
    const settled = (t.rows[0]?.played ?? 0) >= Tables.MIN_PLAYED;
    const top = st.tableOn ? t.rows.slice(0, 4) : [];
    const form = st.inFormOn ? t.rows.filter((r) => Tables.inForm(idx.of(team(r)))) : [];
    const lastById = new Map((t.last ?? []).map((r) => [r.id, r.rank]));
    const seen = new Set();
    const chips = [...top, ...form].filter((r) => !seen.has(r.id) && seen.add(r.id)).map((r) => {
      const last = lastById.get(r.id);
      const hot = form.includes(r);
      const note = top.includes(r) && !hot ? Tables.ordinal(r.rank) : last ? `${Tables.ordinal(r.rank)}, was ${Tables.ordinal(last)}` : `${Tables.ordinal(r.rank)}, came up`;
      return h('span', { class: `chip ${hot ? 'hot' : ''}` }, crest(team(r), 'xs'), h('span', {}, tname(team(r))), h('span', { class: 'chip-note' }, note));
    });
    const desc = settled ? [st.tableOn ? 'Top 4 count as big' : null, st.inFormOn ? (form.length ? 'in form: well above last season' : 'nobody in form') : null].filter(Boolean).join(' · ') : `Counts from matchday ${Tables.MIN_PLAYED}`;
    return h('div', { class: 'row season' }, h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, Comps.name(t.slug)), h('span', { class: 'row-desc' }, desc),
      settled && chips.length ? h('span', { class: 'chips' }, chips) : null));
  })));
  return wrap;
}

function findTeams(q) {
  const n = norm(q), c = canonical(q);
  if (!n) return [];
  const pool = new Map();
  for (const t of [...s.catalog, ...Object.values(s.leagueTeams).flat(), ...Store.bigTeams(), ...s.matches.flatMap((m) => [m.home, m.away])]) if (!pool.has(`${t.nation}|${key(t)}`)) pool.set(`${t.nation}|${key(t)}`, t);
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
  if (f) return h('button', { class: 'btn tonal small', onclick: () => Store.unfollow(f.team) }, icon('check'), 'Following');
  return h('button', { class: 'btn filled small', onclick: () => { Store.follow(t, 'ALL'); toast(`Following ${tname(t)}`); } }, icon('add'), 'Follow');
}

function searchResults() {
  const teams = findTeams(ui.query).slice(0, 8);
  const box = h('div', { class: 'results' });
  if (teams.length) {
    box.append(heading('Teams'), group(teams.map((t) => h('div', { class: 'row' }, crest(t, 'md'),
      h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, t.name), h('span', { class: 'row-desc' }, t.nation ? 'National team' : 'Club')), followButton(t)))));
  }
  if (ui.results?.length) {
    box.append(heading('Players'), group(ui.results.map((p) => h('div', { class: 'row wrap' }, h('span', { class: 'row-ic' }, icon('person')),
      h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, p.name), h('span', { class: 'row-desc' }, [p.club?.name, p.nation?.name].filter(Boolean).join(' · ') || p.subtitle || "Couldn't find this player's teams")),
      h('span', { class: 'row-btns' }, [p.club, p.nation].filter(Boolean).map((t) => {
        const on = Store.isFollowing(t);
        return h('button', { class: `btn ${on ? 'tonal' : 'outline'} small`, onclick: () => { if (on) Store.unfollow(t); else { Store.follow(t); toast(`Following ${tname(t)}`); } } }, icon(on ? 'check' : 'add'), tname(t));
      }))))));
  } else if (ui.searching) box.append(h('p', { class: 'hint pad' }, 'Looking for players…'));
  if (!teams.length && !ui.searching && !ui.results?.length) box.append(h('p', { class: 'hint pad' }, `No teams match "${ui.query}"`));
  return box;
}

// ---------- Settings ----------

function settings(main) {
  const st = s.settings, ds = Drive.state, use = Store.usage();
  const page = h('div', { class: 'narrow-page' });
  main.append(page);
  page.append(pageHead('Settings'));

  // Reminders
  const leads = leadList();
  const said = leads.map((l) => l.short);
  page.append(heading('Reminders'));
  page.append(group(
    // As in the app: one row with what's on, and a short list of tick boxes behind it.
    row({ ic: 'bell', title: 'Remind me', desc: said.length ? `${said.length > 1 ? `${said.slice(0, -1).join(', ')} and ${said.at(-1)}` : said[0]} before kick-off` : 'Off',
      onclick: leadDialog, end: icon('chevron', 'chev') }),
    'Notification' in window ? switchRow({ ic: 'tab', title: 'Notifications in this browser', desc: Notification.permission === 'denied' ? 'Blocked in your browser settings' : 'While a Regista tab is open' },
      s.local.notify && Notification.permission !== 'denied', async (v) => {
        if (v && Notification.permission !== 'granted') await Notification.requestPermission();
        Store.updateLocal({ notify: v && Notification.permission === 'granted' });
        scheduleNotifications();
      }) : null,
    row({ ic: 'calendar', title: 'Look ahead', desc: 'How far ahead to fetch fixtures',
      end: select(st.lookAheadDays, Store.LOOK_AHEAD, (v) => { Store.updateSettings({ lookAheadDays: Number(v) }); refresh(); }, 'Look ahead') })));

  // Look
  page.append(heading('Look'));
  page.append(group(
    h('div', { class: 'row stack' }, h('span', { class: 'row-ic' }, icon('palette')), h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, 'Theme')),
      seg([['system', 'Auto'], ['light', 'Light'], ['dark', 'Dark']], s.local.theme, (v) => Store.updateLocal({ theme: v }), 'full', 'theme')),
    isDark() ? switchRow({ ic: 'contrast', title: 'Pure black', desc: 'A black background in the dark theme' }, s.local.pureBlack, (v) => Store.updateLocal({ pureBlack: v })) : null));

  // Sync
  page.append(heading('Sync'));
  if (!ds.email) {
    page.append(h('div', { class: 'panel signin' },
      h('h3', { class: 'panel-title' }, 'Sync with your phone'),
      h('p', {}, `Everything is saved in this browser. Sign in to keep your teams, leagues, big matches, mutes and reminder settings in step with Regista on your phone. They live in one small file (${kb(use.syncFile)}) in a hidden app folder of your own Google Drive; fixtures are never uploaded.`),
      h('button', { class: 'google', onclick: connect }, googleLogo(), 'Sign in with Google'),
      ds.error ? h('p', { class: 'err' }, ds.error) : null));
  } else {
    const status = ds.needsToken ? 'Sign-in ended: reconnect to sync' : ds.busy ? 'Syncing…' : ds.error ? ds.error : `Synced ${ago(ds.lastSync)}`;
    page.append(group(
      row({ ic: 'cloud', title: ds.email, desc: status, descCls: ds.error || ds.needsToken ? 'err' : '',
        end: ds.needsToken ? h('button', { class: 'btn filled small', onclick: connect }, 'Reconnect') : iconBtn('sync', 'Sync now', () => (Drive.hasToken() ? Drive.sync() : connect()), ds.busy ? 'spin' : '') }),
      row({ ic: 'storage', title: 'In your Google Drive', desc: `${kb(ds.size || use.syncFile)} in Regista's hidden app folder` }),
      row({ ic: 'logout', title: 'Sign out', desc: 'Your choices stay in this browser and in Drive', end: h('button', { class: 'btn outline small', onclick: () => { Drive.signOut(); toast('Signed out'); } }, 'Sign out') })));
  }

  // Data
  page.append(heading('Data'));
  const tokenInput = h('input', { class: 'field', id: 'fdtoken', type: 'password', placeholder: 'Paste a token', value: st.fdToken, autocomplete: 'off', onchange: (e) => Store.updateSettings({ fdToken: e.target.value.trim() }) });
  page.append(group(
    row({ ic: 'refresh', title: 'Update now', desc: s.syncing ? 'Updating…' : s.sync.error ? s.sync.error : s.sync.at ? `${plural(s.sync.count, 'fixture')} from ${s.sync.source}, ${ago(s.sync.at)}` : 'Never', descCls: s.sync.error ? 'err' : '',
      end: iconBtn('refresh', 'Update now', () => refresh(), s.syncing ? 'spin' : '') }),
    h('div', { class: 'row wrap' }, h('span', { class: 'row-ic' }, icon('key')),
      h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, 'football-data.org token'),
        h('span', { class: 'row-desc' }, st.fdToken ? 'Set. Stands in when ESPN doesn’t answer. ' : 'Optional. A stand-in for when ESPN doesn’t answer. ', h('a', { class: 'link', href: 'https://www.football-data.org/client/register', target: '_blank', rel: 'noopener' }, 'Get a free token'))),
      tokenInput)));

  // Storage
  page.append(heading('Storage'));
  page.append(group(
    row({ ic: 'data', title: `${kb(use.total)} in this browser`, desc: `Fixtures ${kb(use.fixtures)} · team lists ${kb(use.teams)} · ratings ${kb(use.ratings)} · your choices ${kb(use.choices)}` }),
    row({ ic: 'trash', title: 'Clear this browser', desc: 'Removes everything Regista keeps here' + (ds.email ? '; Drive keeps your choices' : ''),
      end: h('button', { class: 'btn outline small', onclick: () => dialog((close) => [h('h2', {}, 'Clear this browser?'),
        h('p', {}, ds.email ? 'Fixtures, teams and your choices are removed here; signing in again brings your choices back from Drive.' : "Your follows, big teams and settings are only in this browser, so they'll be gone."),
        h('div', { class: 'dlg-actions' }, h('button', { class: 'btn text', onclick: close }, 'Cancel'), h('button', { class: 'btn filled', onclick: () => { Drive.signOut(); Store.clearAll(); } }, 'Clear'))]) }, 'Clear') })));

  // About
  page.append(heading('About'));
  page.append(group(
    row({ ic: 'phone', title: 'Regista for Android', desc: 'Reminders a day, an hour and 5 minutes before kick-off', href: 'https://github.com/savar95x/regista/releases/latest', end: icon('open', 'chev') }),
    row({ ic: 'info', title: 'About Regista', desc: 'Why it exists and how it works', href: 'https://savar.is-a.dev/work/regista/', end: icon('open', 'chev') }),
    row({ ic: 'code', title: 'Source code', desc: 'Fixtures from ESPN and football-data.org, ratings from Club Elo and eloratings.net', href: 'https://github.com/savar95x/regista/tree/main/web', end: icon('open', 'chev') }),
    h('div', { class: 'row keys' }, h('span', { class: 'row-ic' }, icon('keyboard')), h('span', { class: 'row-body' }, h('span', { class: 'row-title' }, 'Keyboard'),
      h('span', { class: 'row-desc' }, h('kbd', {}, '1'), '–', h('kbd', {}, '4'), ' pages · ', h('kbd', {}, '/'), ' find a team · ', h('kbd', {}, 'R'), ' update · ', h('kbd', {}, 'Esc'), ' back')))));
}

function leadDialog() {
  const st = s.settings;
  const tick = (k, label) => h('label', { class: 'tick-row' },
    h('span', { class: 'tick' }, h('input', { type: 'checkbox', checked: !!st[k], onchange: (e) => Store.updateSettings({ [k]: e.target.checked }) }), h('span', { class: 'box' }, icon('check'))),
    h('span', {}, label));
  dialog((close) => [h('h2', {}, 'Remind me'),
    h('div', { class: 'ticks' }, tick('leadDay', 'A day before'), tick('leadHour', 'An hour before'), tick('leadFive', '5 minutes before')),
    h('div', { class: 'dlg-actions' }, h('button', { class: 'btn text', onclick: close }, 'Done'))]);
}

function dialog(build) {
  const d = h('dialog', {});
  const close = () => { if (still.matches) return d.close(); d.classList.add('out'); setTimeout(() => d.close(), 120); };
  d.addEventListener('close', () => d.remove());
  d.addEventListener('click', (e) => { if (e.target === d) close(); });
  d.addEventListener('cancel', (e) => { e.preventDefault(); close(); });
  d.append(h('div', { class: 'dlg' }, build(close)));
  document.body.append(d);
  d.showModal();
  return d;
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

// A click or key press is when a browser lets Google's quiet renewal popup open.
function renewOnGesture() {
  if (Drive.connected() && Drive.wantsRenewal()) Drive.renewQuietly();
}
document.addEventListener('pointerdown', renewOnGesture, true);
document.addEventListener('keydown', renewOnGesture, true);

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
        n.onclick = () => { window.focus(); go(`match/${encodeURIComponent(m.id)}`); n.close(); };
      }, Math.max(0, at - now)));
    }
  }
}

// ---------- keyboard ----------

document.addEventListener('keydown', (e) => {
  if (e.metaKey || e.ctrlKey || e.altKey || document.querySelector('dialog[open]')) return;
  const typing = /^(INPUT|SELECT|TEXTAREA)$/.test(document.activeElement?.tagName);
  if (typing) { if (e.key === 'Escape') document.activeElement.blur(); return; }
  const r = route();
  if (e.key >= '1' && e.key <= '4') go(TABS[Number(e.key) - 1].id);
  else if (e.key === 'r' || e.key === 'R') refresh();
  else if (e.key === 'Escape' && (r.page === 'match' || PARENT[r.page])) back(r.page === 'match' ? ui.matchFrom : r.page === 'league' ? 'leagues' : 'following');
  else if (e.key === '/') { e.preventDefault(); if (r.page !== 'following') go('following'); setTimeout(() => document.getElementById('q')?.focus(), 30); }
});

// ---------- start ----------

Store.onChange((what) => {
  if (what === 'progress') {
    const bar = document.querySelector('.progress div');
    if (bar) { bar.style.width = `${Math.round(s.progress * 100)}%`; return; }
  }
  if (['follows', 'leagues', 'big', 'muted', 'settings', 'merged', 'synced'].includes(what)) scheduleNotifications();
  rerender();
});
Sheets.onChange(() => { if (route().page === 'match') rerender(); });
Drive.onState(rerender);
render();
Drive.prepare();
Store.syncIfStale();
scheduleNotifications();
if (Drive.connected()) Drive.sync();
setInterval(() => { if (document.visibilityState === 'visible') { Store.syncIfStale(); rerender(); } }, 5 * 60000);
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') { Store.syncIfStale(); rerender(); } });

// Icon set — stroke-based, 24px viewBox, geometric/precise

const Icon = ({ d, size = 22, sw = 1.7, fill = 'none', children, viewBox = '0 0 24 24', ...rest }) => (
  <svg viewBox={viewBox} width={size} height={size} fill={fill} stroke="currentColor"
       strokeWidth={sw} strokeLinecap="round" strokeLinejoin="round" {...rest}>
    {d ? <path d={d}/> : children}
  </svg>
);

const I = {
  // Nav
  home: (p) => <Icon {...p}><rect x="3.5" y="3.5" width="7" height="7" rx="1.6"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.6"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.6"/><rect x="13.5" y="13.5" width="7" height="7" rx="1.6"/></Icon>,
  cal:  (p) => <Icon {...p}><rect x="3.5" y="5" width="17" height="15.5" rx="2.4"/><line x1="8" y1="3" x2="8" y2="7"/><line x1="16" y1="3" x2="16" y2="7"/><line x1="3.5" y1="10" x2="20.5" y2="10"/></Icon>,
  plus: (p) => <Icon {...p} sw={2.4}><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></Icon>,
  day:  (p) => <Icon {...p}><rect x="3.5" y="5" width="17" height="15.5" rx="2.4"/><line x1="3.5" y1="10" x2="20.5" y2="10"/><circle cx="8" cy="15" r="1.2" fill="currentColor" stroke="none"/><circle cx="12" cy="15" r="1.2" fill="currentColor" stroke="none"/><circle cx="16" cy="15" r="1.2" fill="currentColor" stroke="none"/></Icon>,
  menu: (p) => <Icon {...p}><line x1="3.5" y1="8" x2="20.5" y2="8"/><line x1="3.5" y1="16" x2="20.5" y2="16"/></Icon>,

  // Items
  car: (p) => <Icon {...p}><path d="M5 17H4a1.5 1.5 0 0 1-1.5-1.5V12a2 2 0 0 1 2-2h.7l1.8-3.4A2 2 0 0 1 8.8 5.5h6.4a2 2 0 0 1 1.8 1.1L18.8 10h.7a2 2 0 0 1 2 2v3.5A1.5 1.5 0 0 1 20 17h-1"/><circle cx="7.5" cy="17" r="2"/><circle cx="16.5" cy="17" r="2"/></Icon>,
  user: (p) => <Icon {...p}><circle cx="12" cy="8" r="3.5"/><path d="M5 20c1.2-3.5 4-5 7-5s5.8 1.5 7 5"/></Icon>,
  users: (p) => <Icon {...p}><circle cx="9" cy="8" r="3.2"/><path d="M3.5 19c1-3 3-4.2 5.5-4.2s4.5 1.2 5.5 4.2"/><circle cx="17" cy="8.5" r="2.6"/><path d="M16 14.8c2 .2 3.6 1.4 4.5 4.2"/></Icon>,
  doc: (p) => <Icon {...p}><path d="M14 3.5H7A2 2 0 0 0 5 5.5v13a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8.5z"/><polyline points="14 3.5 14 8.5 19 8.5"/><line x1="9" y1="13" x2="15" y2="13"/><line x1="9" y1="16.5" x2="14" y2="16.5"/></Icon>,
  wrench: (p) => <Icon {...p}><path d="M14.7 6.3a3.5 3.5 0 0 1 4.5 4.5l-3.4-1.1-1.1-3.4zM13.2 10.5L4 19.6a1.7 1.7 0 0 1-2.4-2.4l9.1-9.1"/></Icon>,
  receipt: (p) => <Icon {...p}><path d="M5 3.5h14v17l-2.5-1.5L14 20.5l-2.5-1.5L9 20.5l-2.5-1.5L4 20.5V3.5z" fill="none"/><line x1="8" y1="8" x2="16" y2="8"/><line x1="8" y1="11.5" x2="16" y2="11.5"/><line x1="8" y1="15" x2="13" y2="15"/></Icon>,
  euro: (p) => <Icon {...p}><path d="M17 6a7 7 0 1 0 0 12"/><line x1="4" y1="10" x2="13" y2="10"/><line x1="4" y1="13.5" x2="13" y2="13.5"/></Icon>,

  // Actions
  bell: (p) => <Icon {...p}><path d="M18 10a6 6 0 0 0-12 0c0 6-2.5 8-2.5 8h17S18 16 18 10z"/><path d="M13.7 21a2 2 0 0 1-3.4 0"/></Icon>,
  search: (p) => <Icon {...p}><circle cx="11" cy="11" r="6.5"/><line x1="16" y1="16" x2="20" y2="20"/></Icon>,
  chev: (p) => <Icon {...p}><polyline points="9 5 16 12 9 19"/></Icon>,
  chevL: (p) => <Icon {...p}><polyline points="15 5 8 12 15 19"/></Icon>,
  chevD: (p) => <Icon {...p}><polyline points="5 9 12 16 19 9"/></Icon>,
  chevU: (p) => <Icon {...p}><polyline points="5 15 12 8 19 15"/></Icon>,
  more: (p) => <Icon {...p}><circle cx="5.5" cy="12" r="1.5" fill="currentColor"/><circle cx="12" cy="12" r="1.5" fill="currentColor"/><circle cx="18.5" cy="12" r="1.5" fill="currentColor"/></Icon>,
  close: (p) => <Icon {...p} sw={2}><line x1="6" y1="6" x2="18" y2="18"/><line x1="18" y1="6" x2="6" y2="18"/></Icon>,
  check: (p) => <Icon {...p} sw={2.4}><polyline points="4.5 12.5 10 18 20 6.5"/></Icon>,
  phone: (p) => <Icon {...p}><path d="M5 5a2 2 0 0 1 2-2h2l1.5 4-2 1.4a13 13 0 0 0 6.1 6.1l1.4-2L20 14v2a2 2 0 0 1-2 2A15 15 0 0 1 5 5z"/></Icon>,
  msg: (p) => <Icon {...p}><path d="M4 5.5a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2h-8L5 20v-3.5H6a2 0 0 0 0 0z"/><line x1="8" y1="9" x2="16" y2="9"/><line x1="8" y1="12" x2="13" y2="12"/></Icon>,
  pin: (p) => <Icon {...p}><path d="M12 21s-7-7-7-12a7 7 0 1 1 14 0c0 5-7 12-7 12z"/><circle cx="12" cy="9" r="2.5"/></Icon>,
  clock: (p) => <Icon {...p}><circle cx="12" cy="12" r="8.5"/><polyline points="12 7.5 12 12 15.5 14"/></Icon>,
  arrow: (p) => <Icon {...p}><line x1="5" y1="12" x2="19" y2="12"/><polyline points="13 6 19 12 13 18"/></Icon>,
  arrowU: (p) => <Icon {...p}><line x1="12" y1="19" x2="12" y2="5"/><polyline points="6 11 12 5 18 11"/></Icon>,
  download: (p) => <Icon {...p}><path d="M5 17v2a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-2"/><polyline points="7 11 12 16 17 11"/><line x1="12" y1="4" x2="12" y2="16"/></Icon>,
  share: (p) => <Icon {...p}><circle cx="6" cy="12" r="2.5"/><circle cx="18" cy="6" r="2.5"/><circle cx="18" cy="18" r="2.5"/><line x1="8.5" y1="11" x2="15.5" y2="7"/><line x1="8.5" y1="13" x2="15.5" y2="17"/></Icon>,
  qr: (p) => <Icon {...p}><rect x="3.5" y="3.5" width="7" height="7" rx="1.2"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.2"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.2"/><line x1="14" y1="14" x2="14" y2="17"/><line x1="17" y1="14" x2="17" y2="20"/><line x1="20" y1="17" x2="17" y2="17"/><line x1="20" y1="20" x2="14" y2="20"/></Icon>,
  spark: (p) => <Icon {...p}><path d="M12 3l1.6 5.4L19 10l-5.4 1.6L12 17l-1.6-5.4L5 10l5.4-1.6L12 3z"/></Icon>,
  fuel: (p) => <Icon {...p}><rect x="4" y="3.5" width="10" height="17" rx="1.6"/><line x1="4" y1="9" x2="14" y2="9"/><path d="M14 9h2a2 2 0 0 1 2 2v6a1.5 1.5 0 1 1-3 0v-3a1.5 1.5 0 0 0-1.5-1.5H14"/></Icon>,
  oil: (p) => <Icon {...p}><path d="M12 3s-5 6-5 10a5 5 0 0 0 10 0c0-4-5-10-5-10z"/></Icon>,
  brake: (p) => <Icon {...p}><circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="3.5"/><line x1="12" y1="3.5" x2="12" y2="6.5"/><line x1="12" y1="17.5" x2="12" y2="20.5"/><line x1="3.5" y1="12" x2="6.5" y2="12"/><line x1="17.5" y1="12" x2="20.5" y2="12"/></Icon>,
  tire: (p) => <Icon {...p}><circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="2.5"/><line x1="12" y1="3.5" x2="12" y2="9.5"/><line x1="12" y1="14.5" x2="12" y2="20.5"/><line x1="3.5" y1="12" x2="9.5" y2="12"/><line x1="14.5" y1="12" x2="20.5" y2="12"/></Icon>,
  battery: (p) => <Icon {...p}><rect x="3" y="7" width="16" height="11" rx="2"/><line x1="19" y1="11" x2="21" y2="11"/><line x1="19" y1="14" x2="21" y2="14"/><line x1="8" y1="10" x2="8" y2="15"/><line x1="6" y1="12.5" x2="10" y2="12.5"/><line x1="14" y1="12.5" x2="16" y2="12.5"/></Icon>,
  filter: (p) => <Icon {...p}><polygon points="4 5 20 5 14 12 14 19 10 17 10 12"/></Icon>,
  shield: (p) => <Icon {...p}><path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6l8-3z"/></Icon>,
  zap: (p) => <Icon {...p}><polygon points="13 2 4 14 11 14 10 22 19 10 13 10"/></Icon>,
  cam: (p) => <Icon {...p}><path d="M4 7.5a2 2 0 0 1 2-2h2l1.5-2h5L16 5.5h2a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z"/><circle cx="12" cy="12.5" r="3.5"/></Icon>,
  paper: (p) => <Icon {...p}><path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><polyline points="14 3 14 8 19 8"/></Icon>,
  settings: (p) => <Icon {...p}><circle cx="12" cy="12" r="3"/><path d="M19.4 14a1.6 1.6 0 0 0 .3 1.8l.1.1a2 2 0 0 1-2.8 2.8l-.1-.1a1.6 1.6 0 0 0-1.8-.3 1.6 1.6 0 0 0-1 1.5V20a2 2 0 0 1-4 0v-.1a1.6 1.6 0 0 0-1-1.5 1.6 1.6 0 0 0-1.8.3l-.1.1a2 2 0 0 1-2.8-2.8l.1-.1A1.6 1.6 0 0 0 4.6 14a1.6 1.6 0 0 0-1.5-1H3a2 2 0 0 1 0-4h.1A1.6 1.6 0 0 0 4.6 8a1.6 1.6 0 0 0-.3-1.8l-.1-.1a2 2 0 0 1 2.8-2.8l.1.1A1.6 1.6 0 0 0 9 3.6a1.6 1.6 0 0 0 1-1.5V2a2 2 0 0 1 4 0v.1a1.6 1.6 0 0 0 1 1.5 1.6 1.6 0 0 0 1.8-.3l.1-.1a2 2 0 0 1 2.8 2.8l-.1.1A1.6 1.6 0 0 0 19.4 8c0 .6.4 1.2 1 1.5h.1a2 2 0 0 1 0 4H21a1.6 1.6 0 0 0-1.5 1z"/></Icon>,
  bookmark: (p) => <Icon {...p}><path d="M6 3.5h12v17l-6-4-6 4z"/></Icon>,
  trend: (p) => <Icon {...p}><polyline points="3 17 9 11 13 15 21 7"/><polyline points="14 7 21 7 21 14"/></Icon>,
};

window.I = I;

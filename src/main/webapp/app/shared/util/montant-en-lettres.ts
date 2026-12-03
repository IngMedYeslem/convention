/**
 * Montant en toutes lettres pour les documents officiels (facture, lettre de paiement),
 * en français ou en arabe selon la langue de l'interface.
 */

// ── Français ────────────────────────────────────────────────────────────────

const FR_ONES = [
  '',
  'un',
  'deux',
  'trois',
  'quatre',
  'cinq',
  'six',
  'sept',
  'huit',
  'neuf',
  'dix',
  'onze',
  'douze',
  'treize',
  'quatorze',
  'quinze',
  'seize',
  'dix-sept',
  'dix-huit',
  'dix-neuf',
];

function frBelowHundred(n: number): string {
  if (n < 20) return FR_ONES[n];
  const t = Math.floor(n / 10);
  const u = n % 10;
  if (t === 7) return u === 1 ? 'soixante-et-onze' : 'soixante-' + FR_ONES[10 + u];
  if (t === 8) return u === 0 ? 'quatre-vingts' : 'quatre-vingt-' + FR_ONES[u];
  if (t === 9) return 'quatre-vingt-' + FR_ONES[10 + u];
  const liaison = u === 1 ? '-et-un' : u === 0 ? '' : '-' + FR_ONES[u];
  return ['', '', 'vingt', 'trente', 'quarante', 'cinquante', 'soixante'][t] + liaison;
}

function frBelowThousand(n: number): string {
  if (n < 100) return frBelowHundred(n);
  const h = Math.floor(n / 100);
  const r = n % 100;
  const cent = h === 1 ? 'cent' : FR_ONES[h] + ' cent' + (r === 0 ? 's' : '');
  return r === 0 ? cent : cent + ' ' + frBelowHundred(r);
}

export function entierEnFrancais(n: number): string {
  if (n === 0) return 'zéro';
  let r = '';
  if (n >= 1_000_000_000) {
    const b = Math.floor(n / 1_000_000_000);
    r += (b === 1 ? 'un milliard' : frBelowThousand(b) + ' milliards') + ' ';
    n %= 1_000_000_000;
  }
  if (n >= 1_000_000) {
    const m = Math.floor(n / 1_000_000);
    r += (m === 1 ? 'un million' : frBelowThousand(m) + ' millions') + ' ';
    n %= 1_000_000;
  }
  if (n >= 1000) {
    const k = Math.floor(n / 1000);
    r += (k === 1 ? 'mille' : frBelowThousand(k) + ' mille') + ' ';
    n %= 1000;
  }
  if (n > 0) r += frBelowThousand(n);
  return r.trim();
}

// ── Arabe ───────────────────────────────────────────────────────────────────

const AR_ONES = ['', 'واحد', 'اثنان', 'ثلاثة', 'أربعة', 'خمسة', 'ستة', 'سبعة', 'ثمانية', 'تسعة'];
const AR_TENS = ['', 'عشرة', 'عشرون', 'ثلاثون', 'أربعون', 'خمسون', 'ستون', 'سبعون', 'ثمانون', 'تسعون'];
const AR_HUNDREDS = ['', 'مائة', 'مائتان', 'ثلاثمائة', 'أربعمائة', 'خمسمائة', 'ستمائة', 'سبعمائة', 'ثمانمائة', 'تسعمائة'];

function arBelowHundred(n: number): string {
  if (n < 10) return AR_ONES[n];
  if (n === 10) return 'عشرة';
  if (n === 11) return 'أحد عشر';
  if (n === 12) return 'اثنا عشر';
  if (n < 20) return AR_ONES[n - 10] + ' عشر';
  const t = Math.floor(n / 10);
  const u = n % 10;
  return u === 0 ? AR_TENS[t] : AR_ONES[u] + ' و' + AR_TENS[t];
}

function arBelowThousand(n: number): string {
  const h = Math.floor(n / 100);
  const r = n % 100;
  return [AR_HUNDREDS[h], arBelowHundred(r)].filter(Boolean).join(' و');
}

/** Groupe (milliers, millions…) avec l'accord arabe : 1, 2, 3-10 (pluriel), 11-99 (singulier accusatif). */
function arGroupe(n: number, un: string, deux: string, pluriel: string): string {
  if (n === 1) return un;
  if (n === 2) return deux;
  const r = n % 100;
  const nom = r >= 3 && r <= 10 ? pluriel : r >= 11 ? un + 'ًا' : un;
  // « مائتا ألف » : le duel perd son ن devant le nom (idafa)
  const nombre = r === 0 && Math.floor(n / 100) === 2 ? 'مائتا' : arBelowThousand(n);
  return nombre + ' ' + nom;
}

export function entierEnArabe(n: number): string {
  if (n === 0) return 'صفر';
  const parts: string[] = [];
  const groupes: [number, string, string, string][] = [
    [1_000_000_000, 'مليار', 'ملياران', 'مليارات'],
    [1_000_000, 'مليون', 'مليونان', 'ملايين'],
    [1000, 'ألف', 'ألفان', 'آلاف'],
  ];
  for (const [valeur, un, deux, pluriel] of groupes) {
    if (n >= valeur) {
      parts.push(arGroupe(Math.floor(n / valeur), un, deux, pluriel));
      n %= valeur;
    }
  }
  if (n > 0) parts.push(arBelowThousand(n));
  return parts.join(' و');
}

// ── Montant ─────────────────────────────────────────────────────────────────

export function montantEnLettres(amount: number, lang: string | undefined): string {
  if (!amount || isNaN(amount) || amount <= 0) return '—';
  const entier = Math.floor(amount);
  const centimes = Math.round((amount - entier) * 100);
  if (lang?.startsWith('ar')) {
    // devant le nom de la monnaie, « ألفًا » devient « ألف » (pas de tanwin)
    let r = 'فقط ' + entierEnArabe(entier).replace(/ًا$/, '') + ' أوقية';
    if (centimes > 0) r += ' و' + entierEnArabe(centimes) + ' سنتيم';
    return r + ' لا غير';
  }
  let r = entierEnFrancais(entier) + (entier > 1 ? ' ouguiyas' : ' ouguiya');
  if (centimes > 0) r += ' et ' + entierEnFrancais(centimes) + (centimes > 1 ? ' centimes' : ' centime');
  return r.charAt(0).toUpperCase() + r.slice(1);
}

/** Date longue dans la langue de l'interface (chiffres latins conservés en arabe). */
export function dateLongue(d: unknown, lang: string | undefined): string {
  if (!d) return '—';
  const dt = typeof (d as { toDate?: () => Date }).toDate === 'function' ? (d as { toDate: () => Date }).toDate() : new Date(d as string);
  const locale = lang?.startsWith('ar') ? 'ar-u-nu-latn' : 'fr-FR';
  return dt.toLocaleDateString(locale, { day: '2-digit', month: 'long', year: 'numeric' });
}

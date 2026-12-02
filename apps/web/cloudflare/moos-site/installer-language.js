// Old MoOS links used an English fragment on the Arabic guide.
const legacyTarget = document.getElementById(location.hash.slice(1));
const alternate = legacyTarget?.matches('.mo3-guide-legacy')
  ? legacyTarget.querySelector('a[data-guide-alternate]')
  : null;
if (alternate) location.replace(alternate.href);

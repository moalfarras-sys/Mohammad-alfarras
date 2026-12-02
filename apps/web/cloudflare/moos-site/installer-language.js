// Old MoOS links used an English fragment on the Arabic guide.
const legacyTarget = document.getElementById(location.hash.slice(1));
const alternate = legacyTarget?.querySelector('a[data-guide-alternate]');
if (alternate) location.replace(alternate.href);

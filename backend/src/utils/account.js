// Keep this in sync with Android's AccountEmail.kt. School accounts use
// unquoted ASCII addresses. Only the server decides which domains can sign in.
const label = /^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$/;
const atom = /^[a-z0-9!#$%&'*+/=?^_`{|}~-]+$/;

function validDomain(domain) {
  const parts = domain.split('.');
  return domain.length <= 253 && parts.length >= 2 &&
    parts.every((part) => label.test(part)) && /^[a-z]{2,63}$/.test(parts.at(-1));
}

function normalizeEmail(value) {
  if (typeof value !== 'string') return null;
  const text = value.trim();
  if (text.length > 254 || /[^!-~]/.test(text)) return null;
  const email = text.toLowerCase();
  const [local, domain, extra] = email.split('@');
  if (extra !== undefined || !domain || !validDomain(domain) || local.length > 64 ||
      !local.split('.').every((part) => atom.test(part))) return null;
  return email;
}

function parseDomains(config) {
  if (!config.trim()) return [];
  const domains = config.split(',').map((item) => item.trim().toLowerCase());
  if (!domains.every(validDomain)) {
    throw new Error('ALLOWED_EMAIL_DOMAINS cần chứa tên miền cách nhau bằng dấu phẩy, ví dụ usth.edu.vn,st.usth.edu.vn');
  }
  return [...new Set(domains)];
}

const allowedEmailDomains = parseDomains(process.env.ALLOWED_EMAIL_DOMAINS || '');

function isAllowedEmail(email) {
  return allowedEmailDomains.length === 0 || allowedEmailDomains.includes(email.split('@')[1]);
}

function validAccount(user) {
  const email = normalizeEmail(user.email);
  return email !== null && isAllowedEmail(email) && ['STUDENT', 'TEACHER', 'ADMIN'].includes(user.role);
}

module.exports = { normalizeEmail, parseDomains, allowedEmailDomains, isAllowedEmail, validAccount };

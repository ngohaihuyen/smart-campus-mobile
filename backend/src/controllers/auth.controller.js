const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const pool = require('../config/db');
const { ok, AppError, badRequest, forbidden } = require('../utils/http');
const { readBody } = require('../utils/validate');
const { normalizeEmail, allowedEmailDomains, isAllowedEmail, validAccount } = require('../utils/account');
const { toUser } = require('../utils/mappers');

// No public registration: the team decided to drop POST /api/auth/register.
// Accounts are provided by the school (seed.sql on branch feature/database for local testing).

const TOKEN_TTL_SECONDS = Number(process.env.JWT_EXPIRES_IN_SECONDS || 3600);

// A02 POST /api/auth/login  { email, password }
async function login(req, res) {
  const body = readBody(req.body, ['email', 'password']);
  if (typeof body.email !== 'string' || !body.email.trim() || typeof body.password !== 'string' || !body.password) {
    throw badRequest('Vui lòng nhập email và mật khẩu');
  }

  const email = normalizeEmail(body.email);
  if (!email) throw badRequest('Vui lòng nhập email hợp lệ');
  if (!isAllowedEmail(email)) {
    throw forbidden(`Chỉ chấp nhận tài khoản email của trường (@${allowedEmailDomains.join(', @')})`);
  }

  const [rows] = await pool.query('SELECT * FROM users WHERE email = ?', [email]);
  const user = rows[0];
  // Same message for "wrong email" and "wrong password" so nobody can probe which emails exist
  if (!user || normalizeEmail(user.email) !== email || !(await bcrypt.compare(body.password, user.password_hash))) {
    throw new AppError(401, 'INVALID_CREDENTIALS', 'Email hoặc mật khẩu không đúng');
  }

  if (!validAccount(user)) throw forbidden();

  const accessToken = jwt.sign({ sub: String(user.user_id), role: user.role }, process.env.JWT_SECRET, {
    algorithm: 'HS256',
    expiresIn: TOKEN_TTL_SECONDS,
  });
  return ok(res, { accessToken, tokenType: 'Bearer', expiresIn: TOKEN_TTL_SECONDS, user: toUser(user) }, 'Đăng nhập thành công');
}

// GET /api/auth/me  (extra, not in the catalogue) - lets the app check a saved token on startup
function me(req, res) {
  return ok(res, req.user);
}

module.exports = { login, me };

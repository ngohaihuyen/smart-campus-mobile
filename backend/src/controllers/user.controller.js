const pool = require('../config/db');
const { ok } = require('../utils/http');
const { readPaging, queryText, optionalText, oneOf } = require('../utils/validate');
const { toUser } = require('../utils/mappers');

// AD05: include every account, even if it has no booking history.
async function listUsers(req, res) {
  const { page, limit, offset } = readPaging(req.query);
  const role = queryText(req.query, 'role');
  const search = optionalText(queryText(req.query, 'q'), 'q', { maxChars: 254 });
  const filters = [];
  const params = [];
  if (role !== undefined) {
    filters.push('role = ?');
    params.push(oneOf(role, 'role', ['STUDENT', 'TEACHER', 'ADMIN']));
  }
  if (search) {
    // Use the column's accent-insensitive collation, treating wildcard characters literally.
    const pattern = '%' + search.replace(/[!%_]/g, '!$&') + '%';
    filters.push("(full_name LIKE ? ESCAPE '!' OR email LIKE ? ESCAPE '!' OR CAST(user_id AS CHAR) = ?)");
    params.push(pattern, pattern, search.replace(/^#/, ''));
  }
  const where = filters.length ? 'WHERE ' + filters.join(' AND ') : '';
  const [[{ total }]] = await pool.query(`SELECT COUNT(*) AS total FROM users ${where}`, params);
  const [rows] = await pool.query(
    `SELECT user_id, full_name, email, role, created_at FROM users ${where}
     ORDER BY full_name, user_id LIMIT ? OFFSET ?`, [...params, limit, offset]
  );
  res.set('Cache-Control', 'private, no-store');
  return ok(res, { items: rows.map(toUser), page, limit, total: Number(total) });
}

module.exports = { listUsers };

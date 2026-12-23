// Existing installations keep all bookings and rooms. Once installed, only read/write access is needed.
async function ensurePhotoTable(pool) {
  try {
    await pool.query('SELECT version FROM facility_photos LIMIT 0');
  } catch (err) {
    if (err.code !== 'ER_NO_SUCH_TABLE') throw err;
    await pool.query(`CREATE TABLE IF NOT EXISTS facility_photos (
    facility_id BIGINT UNSIGNED NOT NULL,
    version CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    cover MEDIUMBLOB NOT NULL,
    thumbnail MEDIUMBLOB NOT NULL,
    PRIMARY KEY (facility_id),
    CONSTRAINT fk_photos_facility FOREIGN KEY (facility_id)
        REFERENCES facilities (facility_id) ON DELETE CASCADE
) ENGINE = InnoDB`);
  }
}

module.exports = { ensurePhotoTable };

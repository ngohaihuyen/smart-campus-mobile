const sharp = require('sharp');
const { randomUUID } = require('node:crypto');
const { AppError } = require('./http');

const MAX_BYTES = 1024 * 1024;
const invalidPhoto = () => new AppError(400, 'INVALID_PHOTO', 'Ảnh phòng phải là ảnh JPEG hợp lệ tối đa 1 MiB');

// Decode before starting a transaction. Re-encoding strips metadata, including GPS coordinates.
async function preparePhoto(value) {
  if (value === undefined || value === null) return value;
  if (typeof value !== 'string' || value.length > 4 * Math.ceil(MAX_BYTES / 3)) throw invalidPhoto();
  const bytes = Buffer.from(value, 'base64');
  if (bytes.length > MAX_BYTES || bytes.toString('base64') !== value ||
      bytes[0] !== 0xff || bytes[1] !== 0xd8 || bytes[2] !== 0xff) throw invalidPhoto();
  try {
    const image = sharp(bytes, { limitInputPixels: 4096 * 4096, failOn: 'warning' }).rotate();
    const cover = await image.resize(1280, 1280, { fit: 'inside', withoutEnlargement: true }).jpeg({ quality: 86 }).toBuffer();
    const thumbnail = await sharp(cover).resize(200, 200, { fit: 'cover' }).jpeg({ quality: 80 }).toBuffer();
    return { version: randomUUID(), cover, thumbnail };
  } catch {
    throw invalidPhoto();
  }
}

// The caller holds the room lock. Omission preserves the current image, explicit null removes it.
async function savePhoto(conn, facilityId, photo) {
  if (photo === undefined) return;
  if (photo === null) {
    await conn.query('DELETE FROM facility_photos WHERE facility_id = ?', [facilityId]);
  } else {
    await conn.query('REPLACE INTO facility_photos (facility_id, version, cover, thumbnail) VALUES (?, ?, ?, ?)',
      [facilityId, photo.version, photo.cover, photo.thumbnail]);
  }
}

module.exports = { preparePhoto, savePhoto };

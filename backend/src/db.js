require('dotenv').config();
const mysql = require('mysql2/promise');

const pool = mysql.createPool({
  host: process.env.DB_HOST || '127.0.0.1',
  port: Number(process.env.DB_PORT || 3307),
  user: process.env.DB_USER || 'root',
  password: process.env.DB_PASSWORD || 'fitlog_root',
  database: process.env.DB_NAME || 'fitlog',
  dateStrings: true,
  decimalNumbers: true,
  connectionLimit: 10,
  allowPublicKeyRetrieval: true,
});

module.exports = pool;

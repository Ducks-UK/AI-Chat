'use strict';
const http = require('node:http');
const crypto = require('node:crypto');
const HOST = '127.0.0.1';
const HTTP_PORT = 8765;
const WS_PORT = 8766;
const TIMEOUT_MS = 45000;
let browser = null;
const pending = new Map();

function frame(opcode, payload = Buffer.alloc(0)) {
  const data = Buffer.isBuffer(payload) ? payload : Buffer.from(payload);
  let header;
  if (data.length < 126) {
    header = Buffer.from([0x80 | opcode, data.length]);
  } else if (data.length < 65536) {
    header = Buffer.alloc(4); header[0] = 0x80 | opcode; header[1] = 126; header.writeUInt16BE(data.length, 2);
  } else {
    header = Buffer.alloc(10); header[0] = 0x80 | opcode; header[1] = 127; header.writeBigUInt64BE(BigInt(data.length), 2);
  }
  return Buffer.concat([header, data]);
}
function sendJson(socket, value) { if (!socket.destroyed) socket.write(frame(1, JSON.stringify(value))); }
function closeSocket(socket) { if (!socket.destroyed) socket.end(frame(8)); }

const httpServer = http.createServer(async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  if (req.method === 'GET' && req.url === '/health') {
    res.writeHead(200); res.end(JSON.stringify({ ok: true, browserConnected: !!browser && !browser.destroyed })); return;
  }
  if (req.method !== 'POST' || req.url !== '/generate') {
    res.writeHead(404); res.end(JSON.stringify({ error: 'Not found' })); return;
  }
  if (!browser || browser.destroyed) {
    res.writeHead(503); res.end(JSON.stringify({ error: 'Open DuckGPT-Minecraft.html in a WebGPU-capable browser first.' })); return;
  }
  let body = '';
  try {
    for await (const chunk of req) {
      body += chunk;
      if (body.length > 16384) throw new Error('Request too large');
    }
    const input = JSON.parse(body);
    if (typeof input.message !== 'string' || !input.message.trim() || typeof input.model !== 'string') throw new Error('Expected model and non-empty message');
    const id = crypto.randomUUID();
    const result = await new Promise((resolve, reject) => {
      const timer = setTimeout(() => { pending.delete(id); reject(new Error('DuckGPT model timed out')); }, TIMEOUT_MS);
      pending.set(id, {
        resolve: value => { clearTimeout(timer); resolve(value); },
        reject: error => { clearTimeout(timer); reject(error); }
      });
      sendJson(browser, { type: 'generate', id, model: input.model, message: input.message });
    });
    res.writeHead(200); res.end(JSON.stringify({ text: result }));
  } catch (error) {
    const status = /too large|Expected/.test(error.message) ? 400 : 502;
    res.writeHead(status); res.end(JSON.stringify({ error: String(error.message || error).slice(0, 240) }));
  }
});

const wsServer = http.createServer();
wsServer.on('upgrade', (req, socket) => {
  const key = req.headers['sec-websocket-key'];
  if (!key || req.headers.upgrade?.toLowerCase() !== 'websocket') { socket.destroy(); return; }
  const accept = crypto.createHash('sha1').update(key + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11').digest('base64');
  socket.write('HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ' + accept + '\r\n\r\n');
  if (browser && !browser.destroyed) closeSocket(browser);
  browser = socket;
  let buffer = Buffer.alloc(0);
  socket.on('data', chunk => {
    buffer = Buffer.concat([buffer, chunk]);
    while (buffer.length >= 2) {
      const opcode = buffer[0] & 0x0f;
      const masked = !!(buffer[1] & 0x80);
      let length = buffer[1] & 0x7f;
      let offset = 2;
      if (length === 126) { if (buffer.length < 4) return; length = buffer.readUInt16BE(2); offset = 4; }
      else if (length === 127) { if (buffer.length < 10) return; const big = buffer.readBigUInt64BE(2); if (big > 1048576n) { socket.destroy(); return; } length = Number(big); offset = 10; }
      const maskBytes = masked ? 4 : 0;
      if (buffer.length < offset + maskBytes + length) return;
      let payload = Buffer.from(buffer.subarray(offset + maskBytes, offset + maskBytes + length));
      if (masked) { const mask = buffer.subarray(offset, offset + 4); for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i % 4]; }
      buffer = buffer.subarray(offset + maskBytes + length);
      if (opcode === 8) { closeSocket(socket); return; }
      if (opcode === 9) { socket.write(frame(10, payload)); continue; }
      if (opcode !== 1) continue;
      let message;
      try { message = JSON.parse(payload.toString('utf8')); } catch { continue; }
      const job = pending.get(message.id);
      if (!job) continue;
      pending.delete(message.id);
      if (typeof message.text === 'string' && message.text.trim()) job.resolve(message.text.trim());
      else job.reject(new Error(message.error || 'DuckGPT returned no text'));
    }
  });
  socket.on('close', () => {
    if (browser === socket) browser = null;
    for (const [id, job] of pending) { pending.delete(id); job.reject(new Error('DuckGPT browser tab disconnected')); }
  });
  socket.on('error', () => socket.destroy());
});

httpServer.listen(HTTP_PORT, HOST, () => console.log(`DuckGPT HTTP bridge: http://${HOST}:${HTTP_PORT}/generate`));
wsServer.listen(WS_PORT, HOST, () => console.log(`Waiting for DuckGPT browser page on ws://${HOST}:${WS_PORT}`));
process.on('SIGINT', () => { for (const job of pending.values()) job.reject(new Error('Bridge shutting down')); httpServer.close(); wsServer.close(); process.exit(0); });

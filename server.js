const express = require('express');
const path = require('path');

const app = express();
const PORT = process.env.PORT || 3000;
const HOST = '0.0.0.0';

app.get('/', (req, res) => {
  res.sendFile(path.join(__dirname, 'index-112.html'));
});

app.get('/index.html', (req, res) => {
  res.sendFile(path.join(__dirname, 'index-112.html'));
});

app.get('/admin', (req, res) => {
  res.sendFile(path.join(__dirname, 'admin.html'));
});

app.get('/admin.html', (req, res) => {
  res.sendFile(path.join(__dirname, 'admin.html'));
});

app.get('/style.css', (req, res) => {
  res.sendFile(path.join(__dirname, 'style-1.css'));
});

app.get('/firebase-messaging-sw.js', (req, res) => {
  res.setHeader('Content-Type', 'application/javascript');
  res.sendFile(path.join(__dirname, 'firebase-messaging-sw.js'));
});

app.get('/api/tts', async (req, res) => {
  try {
    const rawText = String(req.query.text || '').trim();
    const lang = String(req.query.lang || 'hi').toLowerCase().startsWith('en') ? 'en' : 'hi';
    if (!rawText) {
      return res.status(400).json({ error: 'Missing text parameter' });
    }
    const text = rawText.slice(0, 200);
    const ttsUrl = `https://translate.google.com/translate_tts?ie=UTF-8&total=1&idx=0&textlen=${text.length}&client=tw-ob&tl=${encodeURIComponent(lang)}&q=${encodeURIComponent(text)}`;
    const upstream = await fetch(ttsUrl, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36',
        'Referer': 'https://translate.google.com/'
      }
    });
    if (!upstream.ok) {
      return res.status(502).json({ error: 'TTS upstream failed' });
    }
    const arrayBuf = await upstream.arrayBuffer();
    res.setHeader('Content-Type', 'audio/mpeg');
    res.setHeader('Cache-Control', 'public, max-age=86400');
    res.send(Buffer.from(arrayBuf));
  } catch (err) {
    console.error('TTS error:', err.message);
    res.status(500).json({ error: 'TTS failed' });
  }
});

app.use(express.static(__dirname, {
  index: 'index-112.html'
}));

app.listen(PORT, HOST, () => {
  console.log(`hrry.test server listening on http://${HOST}:${PORT}`);
});

module.exports = async (req, res) => {
  try {
    const parsedUrl = new URL(req.url || '/api/tts', 'http://localhost');
    const query = req.query || Object.fromEntries(parsedUrl.searchParams.entries());
    const rawText = String(query.text || '').trim();
    const lang = String(query.lang || 'hi').toLowerCase().startsWith('en') ? 'en' : 'hi';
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
    return res.status(200).send(Buffer.from(arrayBuf));
  } catch (err) {
    console.error('TTS error:', err.message);
    return res.status(500).json({ error: 'TTS failed' });
  }
};

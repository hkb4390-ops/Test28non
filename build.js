const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');

const root = __dirname;
const distDir = path.join(root, 'dist');

// 1. Validate JS syntax
for (const file of ['server.js', 'app.js', 'api/tts.js']) {
  const full = path.join(root, file);
  if (fs.existsSync(full)) {
    execSync(`node --check "${full}"`, { stdio: 'inherit' });
  }
}

// 2. Prepare clean dist/ output for Vercel static deployment
fs.rmSync(distDir, { recursive: true, force: true });
fs.mkdirSync(distDir, { recursive: true });

const copyMappings = [
  ['index-112.html', 'index.html'],
  ['index-112.html', 'index-112.html'],
  ['admin.html', 'admin.html'],
  ['style-1.css', 'style.css'],
  ['style-1.css', 'style-1.css'],
  ['app.js', 'app.js'],
  ['firebase-messaging-sw.js', 'firebase-messaging-sw.js']
];

for (const [src, dest] of copyMappings) {
  const srcPath = path.join(root, src);
  const destPath = path.join(distDir, dest);
  if (fs.existsSync(srcPath)) {
    fs.copyFileSync(srcPath, destPath);
  }
}

// Copy public/assets if present so logo image resolves at /public/assets/...
const assetsSrc = path.join(root, 'public', 'assets');
const assetsDest = path.join(distDir, 'public', 'assets');
if (fs.existsSync(assetsSrc)) {
  fs.cpSync(assetsSrc, assetsDest, { recursive: true });
}

console.log('Vercel dist build complete:', fs.readdirSync(distDir));

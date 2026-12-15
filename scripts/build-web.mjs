// Builds www/ from src/: patches the LifeOutline page to use the Supabase backend,
// bundles the libraries locally (so the Android app works offline) and copies assets.
import fs from 'node:fs';
import path from 'node:path';

const root = path.resolve(path.dirname(new URL(import.meta.url).pathname), '..');
const src = (f) => path.join(root, 'src', f);
const out = (f) => path.join(root, 'www', f);
fs.rmSync(path.join(root, 'www'), { recursive: true, force: true });
fs.mkdirSync(path.join(root, 'www', 'vendor'), { recursive: true });

let html = fs.readFileSync(src('app.html'), 'utf8');
const patch = (from, to, label) => {
  if (!html.includes(from)) throw new Error('Patch target not found: ' + label);
  html = html.split(from).join(to);
};

// 1. Load the backend before the app script runs.
patch('</title>',
  '</title>\n<script src="vendor/supabase.js"></script>\n<script src="config.js"></script>\n<script src="backend.js"></script>',
  'head scripts');
// 2. Wait for sign-in instead of falling back to device-only storage after 10 seconds.
patch('const timer=setTimeout(goLocal,10000);', 'const timer=window.LO_BACKEND?0:setTimeout(goLocal,10000);', 'boot timer');
// 3. Markdown libraries from the bundled copies.
patch('https://cdn.jsdelivr.net/npm/marked@12.0.2/marked.min.js', 'vendor/marked.min.js', 'marked');
patch('https://cdn.jsdelivr.net/npm/dompurify@3.5.0/dist/purify.min.js', 'vendor/purify.min.js', 'dompurify');
// 4. Let the Android layer know whenever the screen is redrawn.
patch('function render(){updUndo();', 'function render(){if(window.LO_hook)setTimeout(window.LO_hook,0);updUndo();', 'render hook');
// 5. Account panel at the top of Settings.
patch('<div class="mb" role="dialog" aria-modal="true" aria-label="Settings"><div class="ph"><h2>Settings</h2><button class="x" id="mx" aria-label="Close">×</button></div>',
  '<div class="mb" role="dialog" aria-modal="true" aria-label="Settings"><div class="ph"><h2>Settings</h2><button class="x" id="mx" aria-label="Close">×</button></div>${window.LO_accountHTML?window.LO_accountHTML():\'\'}',
  'settings account');
// 6. Wording about where data lives.
patch("saved privately to your Claude account, so it follows you to any device.", "synced to your LifeOutline account, so it follows you to your phone and the web.", 'data wording');
patch("kept for the last 14 days in your account", "kept for the last 14 days in your LifeOutline account", 'backup wording');
// 7. Expose a small API for the Android layer (share to Inbox, quick add, notifications).
const api = `
window.LO={get S(){return S},today,
  ready:()=>S.mode!=='loading',
  nextActions:()=>{S.C=calc();return nextActions(S.C,true)},
  capture:(txt)=>{flushAll();if(S.ws!=='me')S.ws='me';S.C=calc();const u=[];const ib=inbox(u);const n=T({parent:ib,ord:ordEnd(ib),title:String(txt).replace(/\\s+/g,' ').trim().slice(0,500)});u.push(...rec([n.id]));save(n);pushU(u,'Added to Inbox',1);render();toast('Added to Inbox: '+n.title,true)},
  openCapture:()=>{flushAll();S.view='inbox';saveUI();render();window.scrollTo(0,0);const i=document.getElementById('ibfi');if(i)i.focus()},
  openTask:(id)=>{if(!S.W.me.tasks[id])return;S.ws='me';S.sel=id;if(!['todo','outline','calendar','inbox'].includes(S.view))S.view='todo';render();renderPanel(true)},
  toast};
`;
const end = html.lastIndexOf('}\n</script>');
if (end < 0) throw new Error('Patch target not found: script end');
html = html.slice(0, end) + api + html.slice(end);

fs.writeFileSync(out('index.html'), html);
fs.copyFileSync(src('backend.js'), out('backend.js'));
fs.copyFileSync(src('config.js'), out('config.js'));
fs.copyFileSync(path.join(root, 'node_modules/@supabase/supabase-js/dist/umd/supabase.js'), out('vendor/supabase.js'));
fs.copyFileSync(path.join(root, 'node_modules/marked/marked.min.js'), out('vendor/marked.min.js'));
fs.copyFileSync(path.join(root, 'node_modules/dompurify/dist/purify.min.js'), out('vendor/purify.min.js'));
console.log('Built www/ (' + Math.round(html.length / 1024) + ' KB page)');

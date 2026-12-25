const $ = s => document.querySelector(s);
const MENU = ['Home','Explore','Watch','Media','Music','Live','Discover','Communities','Opportunities','Learning','Events','Marketplace','Messages','Notifications','Saved','Wallet','Studio','Profile','Settings','Admin'];
let tab = 'For You', nextId = 100;

const toast = m => { $('#toast').textContent = m; setTimeout(()=>$('#toast').textContent='',2500); };

function postCard(p){
  const media = p.url ? (p.type==='video' ? `<video src="${p.url}" controls playsinline></video>` : p.type==='photo' ? `<img src="${p.url}" alt="">` : '') : '';
  return card(`<b>${esc(p.by)}</b> <small>${p.type}</small><p>${esc(p.text)}</p>${media}
  <div class="row">${btn('like',p.id,(p.liked?'♥ ':'♡ ')+p.likes,'alt')}${btn('save',p.id,p.saved?'Saved':'Save','alt')}${btn('share',p.id,'Share','alt')}${btn('report',p.id,'Report','alt')}
  ${p.type==='music'?btn('play',p.id,'▶ Play'):''}${p.by===DB.me.name?btn('remove',p.id,'Delete','alt'):''}</div>
  ${p.comments.map(c=>`<p><small>${esc(c)}</small></p>`).join('')}
  <form class="row" data-f="comment" data-id="${p.id}"><input name="t" required placeholder="Add a comment"><button>Post</button></form>`);
}
const feed = list => `<div class="grid">${list.map(postCard).join('') || card('Nothing here yet. <a class="btn" href="#create">Create a post</a>')}</div>`;
const people = list => `<div class="grid">${list.filter(u=>!u.suspended).map(u=>card(`<b>${esc(u.name)}</b> ${u.verified?'✔':''}<br><small>${esc(u.role)}</small><div class="row">${btn('follow',u.id,u.follow?'Following':'Follow')}<a class="btn alt" href="#messages/${u.id}">Message</a></div>`)).join('')}</div>`;
const items = (k,verb) => `<div class="grid">${DB.items[k].map(x=>card(`<b>${esc(x)}</b><br><small>Demo listing</small><div class="row">${btn('join',k+':'+x,DB.joined.has(k+':'+x)?'✓ Added (undo)':verb)}</div>`)).join('')}</div>`;

const pages = {
  home: () => `<section class="hero"><h1>NENOWA<br>More Than Social.</h1><p>Create. Connect. Discover. Learn. Earn.</p><a class="btn" href="#explore">Explore now</a></section>
    <div class="row">${['For You','Following','Videos','Music'].map(t=>btn('tab',t,t,t===tab?'':'alt')).join('')}</div>
    ${feed(DB.posts.filter(p=>tab==='Videos'?p.type==='video':tab==='Music'?p.type==='music':tab==='Following'?DB.users.some(u=>u.follow&&u.name===p.by):true))}
    <h2>Creators you may like</h2>${people(DB.users)}`,
  explore: q => { const has = s => s.toLowerCase().includes((q||'').toLowerCase());
    const found = Object.entries(DB.items).flatMap(([k,v])=>v.filter(has).map(x=>card(`<a href="#${k}">${esc(x)} <small>${k}</small></a>`)));
    return `<h1>${q?'Results for '+esc(q):'Explore'}</h1>${people(DB.users.filter(u=>has(u.name)))}${feed(DB.posts.filter(p=>has(p.text+p.by)))}<div class="grid">${found.join('')}</div>`; },
  discover: () => `<h1>Discover</h1>${people(DB.users)}`,
  watch: () => `<h1>Watch</h1>${feed(DB.posts.filter(p=>p.type==='video'))}`,
  media: () => `<h1>Media</h1>${feed(DB.posts.filter(p=>p.type!=='text'))}`,
  music: () => `<h1>Music</h1>${feed(DB.posts.filter(p=>p.type==='music'))}`,
  live: () => `<h1>Live</h1>${card('Live streaming needs a streaming provider. No broadcast is simulated here.')}`,
  communities: () => `<h1>Communities</h1>${items('communities','Join')}`,
  opportunities: () => `<h1>Opportunities</h1>${items('opportunities','Add to shortlist')}`,
  learning: () => `<h1>Learning</h1>${items('learning','Add to my list')}`,
  events: () => `<h1>Events</h1>${items('events','RSVP')}`,
  marketplace: () => `<h1>Marketplace</h1>${items('marketplace','Add to cart')}`,
  saved: () => `<h1>Saved</h1>${feed(DB.posts.filter(p=>p.saved))}`,
  create: () => `<h1>Create</h1><form class="card" data-f="post"><textarea name="t" required placeholder="What's new?"></textarea>
    <div class="row"><select name="type"><option value="text">Text</option><option value="photo">Photo</option><option value="video">Video</option><option value="music">Music</option></select><input type="file" name="file" accept="image/*,video/*,audio/*"></div><small>Upload only work you have the rights to use.</small><br><button>Publish</button></form>`,
  messages: id => { const u = DB.users.find(u=>u.id==id);
    if(!u) return `<h1>Messages</h1>${people(DB.users)}`;
    return `<h1>${esc(u.name)}</h1><small>Demo chat: messages stay on this screen and are not delivered.</small>${(DB.messages[id]||[]).map(m=>card(esc(m))).join('')}<form class="row" data-f="msg" data-id="${u.id}"><input name="t" required placeholder="Message"><button>Send</button></form>`; },
  notifications: () => { DB.unread = 0; return `<h1>Notifications</h1>${DB.notes.map(n=>card(esc(n))).join('')}`; },
  wallet: () => `<h1>Wallet</h1>${card('<span class="stat">UGX 0</span>No transactions. Payments and withdrawals need a verified payment provider.')}`,
  studio: () => { const mine = DB.posts.filter(p=>p.by===DB.me.name);
    return `<h1>Creator Studio</h1><div class="grid">${[['Posts',mine.length],['Likes',mine.reduce((a,p)=>a+p.likes,0)],['Comments',mine.reduce((a,p)=>a+p.comments.length,0)]].map(([k,v])=>card(`<span class="stat">${v}</span>${k}`)).join('')}</div><a class="btn" href="#create">Upload content</a>${feed(mine)}`; },
  profile: () => !DB.me.signedIn ? pages.login() : `<h1>${esc(DB.me.name)}</h1><p>${esc(DB.me.bio)}</p><a class="btn alt" href="#settings">Edit profile</a>${feed(DB.posts.filter(p=>p.by===DB.me.name))}`,
  login: () => `<h1>Join NENOWA</h1><form class="card" data-f="login"><input name="t" required maxlength="30" placeholder="Your display name"><p><small>Demo sign-in. No account or password is created.</small></p><button>Continue</button></form>`,
  settings: () => `<h1>Settings</h1><form class="card" data-f="profile"><input name="n" required maxlength="30" value="${esc(DB.me.name)}"><p><textarea name="b" placeholder="Bio">${esc(DB.me.bio)}</textarea></p><button>Save changes</button> ${btn('logout','','Log out','alt')}</form>`
};

function render(){
  const [name='home', arg] = location.hash.slice(1).split('/');
  const admin = name==='admin';
  document.body.classList.toggle('admin', admin);
  document.body.classList.remove('open');
  const links = admin ? [['home','← Back to site'], ...ADMIN.map(a=>['admin/'+slug(a),a])] : MENU.map(m=>[m.toLowerCase(),m]);
  const here = admin ? 'admin/'+(arg||'overview') : name||'home';
  $('#side').innerHTML = links.map(([h,l])=>`<a href="#${h}" class="${h===here?'on':''}">${l}</a>`).join('');
  $('#view').innerHTML = admin ? adminView(arg) : (pages[name] || pages.home)(arg && decodeURIComponent(arg));
  $('#unread').textContent = DB.unread || '';
}

const post = id => DB.posts.find(p=>p.id==id);
const user = id => DB.users.find(u=>u.id==id);
const log = m => DB.audit.unshift(new Date().toLocaleString()+' — '+m);
const actions = {
  menu: () => document.body.classList.toggle('open'),
  tab: id => tab = id,
  like: id => { const p=post(id); p.liked=!p.liked; p.likes+=p.liked?1:-1; },
  save: id => post(id).saved = !post(id).saved,
  follow: id => user(id).follow = !user(id).follow,
  join: id => DB.joined.has(id) ? DB.joined.delete(id) : DB.joined.add(id),
  report: id => { if(!DB.reports.includes(+id)) DB.reports.push(+id); toast('Reported'); },
  dismiss: id => { DB.reports = DB.reports.filter(r=>r!=id); log('Dismissed report on post '+id); },
  remove: id => { DB.posts = DB.posts.filter(p=>p.id!=id); DB.reports = DB.reports.filter(r=>r!=id); log('Removed post '+id); },
  verify: id => { user(id).verified=!user(id).verified; log('Changed verification: '+user(id).name); },
  suspend: id => { user(id).suspended=!user(id).suspended; log('Changed suspension: '+user(id).name); },
  logout: () => { DB.me={name:'Guest',bio:'',signedIn:false}; location.hash='login'; },
  share: async id => { const text = post(id).text;
    try { if(navigator.share) await navigator.share({text}); else { await navigator.clipboard.writeText(text); toast('Copied'); } } catch { toast('Sharing was cancelled or is unavailable'); } },
  play: id => { const p=post(id); if(!p.url) return toast('This demo track has no audio. Upload one in Create.');
    $('#player').hidden=false; $('#player span').textContent=p.text; const a=$('#player audio'); a.src=p.url; a.play(); }
};
// Re-render only for actions that change what is on screen
document.addEventListener('click', e => {
  const b = e.target.closest('[data-a]'); if(!b) return;
  const {a,id} = b.dataset; actions[a](id);
  if(!['menu','share','play','report'].includes(a)) render();
});

const forms = {
  comment: (d,id) => post(id).comments.push(DB.me.name+': '+d.get('t')),
  msg: (d,id) => (DB.messages[id] ||= []).push(d.get('t')),
  login: d => { DB.me={name:d.get('t').trim()||'Guest',bio:'',signedIn:true}; location.hash='profile'; },
  profile: d => { const old=DB.me.name; DB.me.name=d.get('n').trim()||old; DB.me.bio=d.get('b'); DB.me.signedIn=true; DB.posts.forEach(p=>{if(p.by===old)p.by=DB.me.name}); toast('Saved'); },
  post: d => { const f=d.get('file'), type=d.get('type'), kind={photo:'image/',video:'video/',music:'audio/'}[type];
    if(kind && !f.type.startsWith(kind)) return toast('Choose a matching '+type+' file');
    DB.posts.unshift({id:nextId++,by:DB.me.name,type,text:d.get('t'),url:kind?URL.createObjectURL(f):'',likes:0,liked:false,saved:false,comments:[]});
    location.hash='home'; toast('Published'); }
};
document.addEventListener('submit', e => {
  e.preventDefault(); const f=e.target;
  if(f.id==='search'){ location.hash='explore/'+encodeURIComponent(f.q.value); return; }
  forms[f.dataset.f](new FormData(f), f.dataset.id); render();
});
addEventListener('hashchange', render);
render();

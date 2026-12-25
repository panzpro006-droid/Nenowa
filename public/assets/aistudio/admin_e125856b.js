const ADMIN = ['Overview','Users','Creators','Content Management','Posts','Videos','Music','Live Streams','Communities','Messages Safety','Opportunities','Jobs','Learning','Events','Marketplace','Orders','Payments','Wallet','Withdrawals','Subscriptions','Monetization','Advertisements','Reports','Moderation','Verification','Notifications','Analytics','AI Management','Storage Management','Platform Settings','Security','Roles and Permissions','Audit Logs','System Health'];
const slug = s => s.toLowerCase().replaceAll(' ','-');

function adminView(page='overview'){
  const title = ADMIN.find(a=>slug(a)===page) || 'Overview';
  const table = rows => rows.length ? `<div class="scroll card"><table>${rows.join('')}</table></div>` : card('Nothing here yet.');
  const posts = type => table(DB.posts.filter(p=>!type||p.type===type).map(p=>`<tr><td>${esc(p.by)}</td><td>${esc(p.text)}</td><td>${btn('remove',p.id,'Remove')}</td></tr>`));
  const users = () => table(DB.users.map(u=>`<tr><td>${esc(u.name)}</td><td>${esc(u.role)}</td><td>${btn('verify',u.id,u.verified?'Unverify':'Verify','alt')} ${btn('suspend',u.id,u.suspended?'Restore':'Suspend')}</td></tr>`));
  const list = k => table(DB.items[k].map(x=>`<tr><td>${esc(x)}</td></tr>`));
  const reports = () => table(DB.reports.map(id=>`<tr><td>${esc(DB.posts.find(p=>p.id===id)?.text)}</td><td>${btn('remove',id,'Remove post')} ${btn('dismiss',id,'Dismiss','alt')}</td></tr>`));
  const overview = () => `<div class="grid">${[['Demo users',DB.users.length],['Posts',DB.posts.length],['Videos',DB.posts.filter(p=>p.type==='video').length],['Reports',DB.reports.length],['Communities',DB.items.communities.length]].map(([k,v])=>card(`<span class="stat">${v}</span>${k}`)).join('')}</div>`;
  const views = {overview,analytics:overview,users,creators:users,verification:users,posts,'content-management':posts,videos:()=>posts('video'),music:()=>posts('music'),
    reports,moderation:reports,communities:()=>list('communities'),opportunities:()=>list('opportunities'),jobs:()=>list('opportunities'),learning:()=>list('learning'),events:()=>list('events'),marketplace:()=>list('marketplace'),
    'audit-logs':()=>table(DB.audit.map(a=>`<tr><td>${esc(a)}</td></tr>`))};
  return `<h1>${title}</h1>` + (views[page]?.() ?? card('This section needs the backend before it can show or change anything.'));
}
